#!/usr/bin/env python3
"""Generate DuCard's offline voices through TTS Tool's normal browser export.

No Codex/API token, player data, undocumented synthesis endpoint, or API key is used.
Requires Python 3, Playwright, Google Chrome, ffmpeg and ffprobe.
Run gerar_audios.sh to install the Python dependency in an isolated environment.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import unicodedata
from datetime import datetime, timezone

LANGUAGES = {'en_us': 'English'}

def run(*args: str) -> bytes:
    result = subprocess.run(args, capture_output=True, timeout=90)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors='replace')[-1500:])
    return result.stdout

def probe(file: Path) -> dict:
    return json.loads(run('ffprobe', '-v', 'error', '-show_entries',
                          'format=duration:stream=codec_name,sample_rate,channels', '-of', 'json', str(file)))

def fingerprint(text: str, voice: dict) -> str:
    return hashlib.sha256(json.dumps({'text': text, 'voice': voice}, ensure_ascii=False, sort_keys=True).encode()).hexdigest()

def normalize(name: str) -> str:
    return ''.join(c for c in unicodedata.normalize('NFKD', name) if not unicodedata.combining(c)).casefold().strip()

def atomic_json(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + '.tmp')
    tmp.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n')
    tmp.replace(path)

def main() -> int:
    here = Path(__file__).resolve().parent
    default_catalog = here / 'DuCard-falas-5-idiomas.json'
    if not default_catalog.is_file():
        default_catalog = here.parent / 'narration/dialogue.json'
    parser = argparse.ArgumentParser(description='Gera as falas do DuCard em lote, com retomada automática.')
    parser.add_argument('--catalog', type=Path, default=default_catalog)
    parser.add_argument('--output', type=Path, default=Path('/home/arthu/Downloads/audios'))
    parser.add_argument('--source', type=Path, default=here.parent / 'work/dutts-source')
    parser.add_argument('--language', choices=list(LANGUAGES), action='append', help='A narração do DuCard usa somente inglês.')
    parser.add_argument('--show-browser', action='store_true')
    parser.add_argument('--delay', type=float, default=2.0, help='Intervalo mínimo entre exportações, em segundos.')
    args = parser.parse_args()
    if args.delay < 1:
        parser.error('--delay deve ser no mínimo 1 segundo')
    for program in ('ffmpeg', 'ffprobe'):
        if not shutil.which(program):
            raise RuntimeError(f'{program} não está instalado')
    from playwright.sync_api import sync_playwright

    catalog = json.loads(args.catalog.read_text())
    selected = args.language or list(LANGUAGES)
    assert catalog['voices']['en_us']['voiceId'] == 'Salli', 'O inglês precisa usar Salli.'
    assert len({line['id'] for line in catalog['lines']}) == len(catalog['lines'])
    assert all(0 < len(line['text'][lang]) <= 1000 for line in catalog['lines'] for lang in selected)
    args.output.mkdir(parents=True, exist_ok=True)
    args.source.mkdir(parents=True, exist_ok=True)

    # Prevent two runs writing the same destinations concurrently.
    import fcntl
    lock = (args.source / '.generation.lock').open('a')
    try:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        raise RuntimeError('Já existe uma geração em execução nesta pasta.')

    entries: dict[str, dict] = {}
    old_manifest = args.output / 'manifest.json'
    if old_manifest.exists():
        old = json.loads(old_manifest.read_text())
        for entry in old.get('entries', []):
            lang = entry['language']
            if lang not in catalog['voices']:
                continue
            definition = next((line for line in catalog['lines'] if line['id'] == entry['id']), None)
            if definition and entry.get('voice') == catalog['voices'][lang] and entry.get('text') == definition['text'][lang]:
                file = args.output / entry['file']
                if file.is_file() and hashlib.sha256(file.read_bytes()).hexdigest() == entry.get('sha256'):
                    entries[f"{lang}/{entry['id']}"] = entry
    expected = len(catalog['lines']) * len(catalog['voices'])

    def save_manifest():
        manifest = {'schemaVersion': 1, 'status': 'complete' if len(entries) == expected else 'in_progress',
                    'expected': expected, 'generated': len(entries), 'fallback': 'en_us',
                    'initialNarration': catalog['initialNarration'],
                    'entries': sorted(entries.values(), key=lambda item: (item['language'], item['id']))}
        atomic_json(args.output / 'manifest.json', manifest)

    save_manifest()
    print(f"Retomando: {len(entries)}/{expected} áudios válidos. Destino: {args.output}", flush=True)
    browser = None
    page = None
    last_export = 0.0
    with sync_playwright() as playwright:
        try:
            for lang in selected:
                voice = catalog['voices'][lang]
                assert voice['pitch'] == 'medium' and voice['rate'] == 'medium'
                pending = [line for line in catalog['lines'] if f"{lang}/{line['id']}" not in entries]
                if not pending:
                    continue
                ready = False
                print(f"\n{lang}: {voice['duttsVoiceName']}; pitch normal; {len(pending)} falas pendentes.", flush=True)
                for line in pending:
                    key = line['id']
                    text = line['text'][lang]
                    raw = args.source / lang / (key + '.mp3')
                    metadata_file = raw.with_suffix('.json')
                    raw.parent.mkdir(parents=True, exist_ok=True)
                    reusable = False
                    if raw.is_file() and metadata_file.is_file():
                        metadata = json.loads(metadata_file.read_text())
                        reusable = metadata.get('text') == text and metadata.get('voice') == voice
                        if reusable and metadata.get('sha256'):
                            reusable = hashlib.sha256(raw.read_bytes()).hexdigest() == metadata['sha256']
                    if not reusable:
                        if browser is None:
                            browser = playwright.chromium.launch(channel='chrome', headless=not args.show_browser)
                            page = browser.new_page(accept_downloads=True)
                            page.set_default_timeout(20000)
                        if not ready:
                            page.goto('https://ttstool.com/', wait_until='domcontentloaded')
                            page.locator('#provider').select_option(label='Amazon')
                            page.locator('#language').select_option(label=LANGUAGES[lang])
                            selector = page.get_by_role('combobox').nth(0)
                            options = selector.locator('option').all()
                            matches = [option for option in options if normalize(option.inner_text().split(' (')[0]) == normalize(voice['voiceId'])]
                            if len(matches) != 1:
                                raise RuntimeError(f"A voz configurada {voice['voiceId']} não está disponível. Nenhuma substituição foi feita.")
                            selector.select_option(value=matches[0].get_attribute('value'))
                            page.get_by_role('combobox').nth(1).select_option(label='default')
                            page.get_by_role('combobox').nth(2).select_option(label='medium')
                            page.get_by_role('combobox').nth(3).select_option(label='medium')
                            ready = True
                        else:
                            page.get_by_role('button', name='edit', exact=True).click()
                        textbox = page.get_by_role('textbox')
                        textbox.fill(text[:-1])
                        # TTS Tool binds narration changes to keyboard events.
                        textbox.press_sequentially(text[-1:])
                        page.get_by_role('button', name='check Done', exact=True).click()
                        page.get_by_text(text, exact=True).wait_for(state='visible')
                        remaining = args.delay - (time.monotonic() - last_export)
                        if remaining > 0:
                            time.sleep(remaining)
                        tmp = raw.with_suffix('.download.mp3')
                        with page.expect_download(timeout=60000) as download_info:
                            page.get_by_role('button', name='file_download MP3', exact=True).click()
                        download_info.value.save_as(tmp)
                        last_export = time.monotonic()
                        if float(probe(tmp)['format']['duration']) < 0.2:
                            raise RuntimeError(f'Áudio vazio: {lang}/{key}')
                        tmp.replace(raw)
                        metadata = {'text': text, 'voice': voice, 'method': 'TTS Tool browser MP3 export',
                                    'fingerprint': fingerprint(text, voice),
                                    'generatedAt': datetime.now(timezone.utc).isoformat(),
                                    'sha256': hashlib.sha256(raw.read_bytes()).hexdigest()}
                        atomic_json(metadata_file, metadata)
                    else:
                        metadata = json.loads(metadata_file.read_text())
                    out = args.output / lang / (key + '.ogg')
                    out.parent.mkdir(parents=True, exist_ok=True)
                    temp = out.with_suffix('.tmp.ogg')
                    run('ffmpeg', '-v', 'error', '-nostdin', '-y', '-i', str(raw), '-map_metadata', '-1',
                        '-vn', '-ac', '1', '-ar', '24000', '-c:a', 'libvorbis', '-q:a', '3', str(temp))
                    info = probe(temp)
                    stream = info['streams'][0]
                    assert stream['codec_name'] == 'vorbis' and stream['channels'] == 1 and stream['sample_rate'] == '24000'
                    run('ffmpeg', '-v', 'error', '-nostdin', '-i', str(temp), '-f', 'null', '-')
                    temp.replace(out)
                    entries[f'{lang}/{key}'] = {'id': key, 'language': lang, 'text': text,
                        'file': f'{lang}/{key}.ogg', 'durationSeconds': round(float(info['format']['duration']), 6),
                        'voice': voice, 'sha256': hashlib.sha256(out.read_bytes()).hexdigest(),
                        'sourceSha256': hashlib.sha256(raw.read_bytes()).hexdigest(), 'generationMethod': metadata['method'],
                        'bytes': out.stat().st_size, 'codec': 'vorbis', 'channels': 1, 'sampleRate': 24000,
                        'quality': 3, 'initialEnglishOnly': line['initialEnglishOnly']}
                    save_manifest()
                    print(f"[{len(entries):03d}/{expected}] {lang}/{key}.ogg — {info['format']['duration']} s", flush=True)
            print(f"\nConcluído: {len(entries)}/{expected} áudios em {args.output}", flush=True)
            return 0
        except Exception:
            save_manifest()
            if page is not None:
                try:
                    page.screenshot(path=str(args.source / 'last-error.png'), full_page=True)
                except Exception:
                    pass
            raise
        finally:
            if browser is not None:
                browser.close()

if __name__ == '__main__':
    try:
        sys.exit(main())
    except KeyboardInterrupt:
        print('\nInterrompido. Execute novamente para retomar sem repetir as falas prontas.', file=sys.stderr)
        sys.exit(130)
    except Exception as error:
        print(f'\nErro: {error}\nOs arquivos prontos foram preservados. Execute novamente para retomar.', file=sys.stderr)
        sys.exit(1)
