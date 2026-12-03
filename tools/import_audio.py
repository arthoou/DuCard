#!/usr/bin/env python3
"""Import already-generated OGG voices without any network or synthesis calls.

Produces sounds.json and offline mouth/caption timelines. Word-group timings are
energy-proportional estimates, not forced-alignment or ASR timestamps.
"""
from pathlib import Path
import argparse,array,hashlib,json,math,re,shutil,subprocess,sys

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/ducard'

def run(*args):
    return subprocess.run(args,check=True,capture_output=True).stdout

def sentences(text):
    return re.split(r'(?<=[.!?])\s+',text.strip())

def timeline(file,texts,spoken):
    data=array.array('f',run('ffmpeg','-v','error','-nostdin','-i',str(file),'-ac','1','-ar','24000','-f','f32le','-'))
    if sys.byteorder!='little':data.byteswap()
    duration=len(data)/24000
    windows=[]
    for i in range(0,len(data),960):
        samples=data[i:i+960]
        rms=math.sqrt(sum(x*x for x in samples)/max(1,len(samples)))
        windows.append((i/24000,min(duration,(i+960)/24000),rms))
    ordered=sorted(w[2] for w in windows)
    threshold=max(.006,ordered[int(len(ordered)*.9)]*.13)
    mouth=[]
    for start,end,rms in windows:
        opened=rms>=threshold
        if mouth and mouth[-1]['open']==opened:mouth[-1]['end']=round(end,6)
        else:mouth.append({'start':round(start,6),'end':round(end,6),'open':opened})
    voiced=[w for w in windows if w[2]>=threshold]
    def at(fraction):
        if fraction<=0:return 0
        if fraction>=1:return duration
        if not voiced:return duration*fraction
        position=fraction*len(voiced);index=min(len(voiced)-1,int(position));start,end,_=voiced[index]
        return start+(end-start)*(position-index)
    source=sentences(texts[spoken])
    weights=[max(1,len(part.split())) for part in source]
    total=sum(weights)
    captions={}
    for lang,text in texts.items():
        parts=sentences(text)
        if len(parts)!=len(source):parts=[text];local_weights=[total]
        else:local_weights=weights
        cues=[];offset=0
        for part,weight in zip(parts,local_weights):
            words=part.split();n=max(1,len(words))
            for i in range(0,n,4):
                cues.append({'start':round(at((offset+weight*i/n)/total),6),'end':round(at((offset+weight*min(i+4,n)/n)/total),6),'text':' '.join(words[i:i+4])})
            offset+=weight
        captions[lang]=cues
    return {'durationSeconds':round(duration,6),'mouthAnalysis':'RMS, 40 ms windows','captionTiming':'voiced-energy-proportional estimate; aligned by equivalent sentence where available','mouth':mouth,'captions':captions}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',type=Path,default=Path('/home/arthu/Downloads/audios'))
    parser.add_argument('--language',choices=['en_us'],action='append')
    args=parser.parse_args()
    catalog=json.loads((ROOT/'narration/dialogue.json').read_text())
    manifest=json.loads((args.source/'manifest.json').read_text())
    entries={(entry['language'],entry['id']):entry for entry in manifest['entries']}
    chosen=args.language or ['en_us']
    plan=[]
    for lang in chosen:
        if lang not in catalog['voices']:raise ValueError('Unknown language: '+lang)
        for line in catalog['lines']:
            entry=entries.get((lang,line['id']))
            if entry is None:raise ValueError(f"Missing voice: {lang}/{line['id']}; finish generation first.")
            if entry['voice']!=catalog['voices'][lang] or entry['text']!=line['text'][lang]:raise ValueError('Stale voice or dialogue: '+entry['file'])
            source=args.source/lang/(line['id']+'.ogg')
            if hashlib.sha256(source.read_bytes()).hexdigest()!=entry['sha256']:raise ValueError('Hash mismatch: '+str(source))
            plan.append((lang,line,entry,source))
    sounds_file=ASSETS/'sounds.json'
    sounds=json.loads(sounds_file.read_text()) if sounds_file.exists() else {}
    for lang,line,entry,source in plan:
        identifier=line['id'];out=ASSETS/'sounds/dutts'/lang/(identifier+'.ogg');out.parent.mkdir(parents=True,exist_ok=True)
        shutil.copy2(source,out)
        sync=timeline(out,line['text'],lang)
        meta=ASSETS/'subtitles'/lang/(identifier+'.json');meta.parent.mkdir(parents=True,exist_ok=True);meta.write_text(json.dumps(sync,ensure_ascii=False,indent=2)+'\n')
        sounds[f'dutts.{lang}.{identifier}']={'sounds':[{'name':f'ducard:dutts/{lang}/{identifier}','stream':True}]}
        print(f'Imported {lang}/{identifier}.ogg',flush=True)
    sounds_file.write_text(json.dumps(sounds,ensure_ascii=False,indent=2)+'\n')
    (ASSETS/'audio-manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
    print(f'Imported {len(plan)} clips. Run ./gradlew build to package them.')

if __name__=='__main__':main()
