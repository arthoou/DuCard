#!/usr/bin/env bash
set -euo pipefail
script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
task_work="${DUCARD_WORK_DIR:-$script_dir/../work}"
task_venv="$task_work/dutts-runner-env"
mkdir -p "$task_work"
if [[ ! -x "$task_venv/bin/python" ]]; then
    python3 -m venv "$task_venv"
fi
if ! "$task_venv/bin/python" -c 'import playwright' 2>/dev/null; then
    "$task_venv/bin/python" -m pip install --disable-pip-version-check 'playwright==1.65.2'
fi
exec "$task_venv/bin/python" "$script_dir/gerar_audios.py" "$@"
