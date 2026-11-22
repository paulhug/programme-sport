#!/usr/bin/env python3
"""Reproduce the exact 090 D47 overlay from durable verified patches. No Gradle/network."""
from pathlib import Path
import argparse,hashlib,json,os,subprocess
p=Path(__file__).resolve().parent
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--output',required=True,type=Path)
parser.add_argument('--repository',type=Path,default=Path('/workspace/reception-guard'))
args=parser.parse_args();base='792d4d0fced927445af0071383cedd4016de0faa';out=args.output.absolute()
assert not os.path.lexists(out),'Never overwrite existing worktrees'
assert subprocess.check_output(['git','-C',str(args.repository),'rev-parse',base+'^{commit}']).decode().strip()==base
rows=json.loads((p/'patch-inputs.json').read_text())
for r in rows:assert hashlib.sha256(Path(r['path']).read_bytes()).hexdigest()==r['sha256'],r['origin']
subprocess.run(['git','-C',str(args.repository),'worktree','add','--detach',str(out),base],check=True)
for index,r in enumerate(rows,1):
 if index==17:
  subprocess.run(['python3',str(p/'lock-state.py'),'snapshot','--repo',str(out),'--out',str(p/'locks-before.json')],check=True)
 subprocess.run(['git','-C',str(out),'apply','--check','--whitespace=error-all',r['path']],check=True)
 subprocess.run(['git','-C',str(out),'apply','--whitespace=error-all',r['path']],check=True)
subprocess.run(['python3',str(p/'lock-state.py'),'verify','--repo',str(out),'--out',str(p/'locks-verified.json'),'--before',str(p/'locks-before.json')],check=True)
subprocess.run(['git','-C',str(out),'diff','--check'],check=True)
subprocess.run(['python3',str(p/'verify.py'),str(out)],check=True)
