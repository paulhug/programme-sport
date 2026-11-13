#!/usr/bin/env python3
from pathlib import Path
import json,subprocess,sys
p=Path(__file__).resolve().parent;j=json.loads((p/'exit.json').read_text());assert isinstance(j['exitCode'],int)
raise SystemExit(subprocess.call([sys.executable,str(p/'collect.py'),'--exit-code',str(j['exitCode']),'--evidence',str(p)]))
