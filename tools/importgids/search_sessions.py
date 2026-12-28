"""Lees alleen geldige, recente zoekopdrachten. Geef geen hervatsleutels aan de browser."""
import json
import re
import time
from datetime import datetime
from pathlib import Path

ROOT = Path.home() / '.hkh/search-sessions'
JOB = re.compile(r'[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}')
CALL = re.compile(r'call-[a-f0-9]{64}-[0-9]+')
DAY = 24 * 3600


def read(path):
    if path.is_symlink() or not path.is_file() or time.time() - path.stat().st_mtime >= DAY:
        return None
    return json.loads(path.read_bytes())


def recent():
    for path in ROOT.glob('*/request'):
        folder = path.parent
        if folder.is_symlink() or not JOB.fullmatch(folder.name):
            continue
        try:
            request = read(path)
            if not request or request.get('id') != folder.name:
                continue
            stamp = datetime.fromtimestamp(path.stat().st_mtime).strftime('%Y-%m-%d %H:%M:%S')
            kind = ('Chat' if request.get('chat') else 'Wijziging' if request.get('adjustment')
                    else 'Verdieping' if request.get('continuation') else 'Vraag')
            yield stamp, folder, kind, request
        except (FileNotFoundError, ValueError):
            continue


def calls(folder):
    for path in sorted(folder.glob('call-*'), key=lambda p: p.stat().st_mtime):
        if CALL.fullmatch(path.name):
            reply = read(path)
            if reply:
                yield reply.get('cost'), reply['parts']
