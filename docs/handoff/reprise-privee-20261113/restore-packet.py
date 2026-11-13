#!/usr/bin/env python3
"""Restore an exact frozen packet into a NEW directory; never edit an existing worktree."""
from pathlib import Path, PurePosixPath
import argparse,hashlib,json,os,subprocess
HERE=Path(__file__).resolve().parent
REPO=HERE.parents[2]
INDEX=json.loads((HERE/'recovery-index.json').read_text())
def content(entry):
    if 'stored_path' in entry:
        relative=PurePosixPath(entry['stored_path']);assert not relative.is_absolute() and '..' not in relative.parts
        data=(REPO/str(relative)).read_bytes()
    else:
        data=subprocess.check_output(['git','cat-file','blob',entry['git_blob']],cwd=REPO)
    if hashlib.sha256(data).hexdigest()!=entry['sha256']:raise ValueError('Content hash mismatch: '+entry['original_path'])
    return data

def write(target,relative,data,mode):
    rel=PurePosixPath(relative)
    if rel.is_absolute() or '..' in rel.parts:raise ValueError('Unsafe destination')
    dest=target/str(rel);dest.parent.mkdir(parents=True,exist_ok=True)
    if not dest.parent.resolve().is_relative_to(target.resolve()):raise ValueError('Destination escapes its new root')
    temp=dest.with_name(dest.name+'.restore-new')
    with temp.open('xb') as output:output.write(data)
    os.chmod(temp,mode);os.replace(temp,dest)

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--packet',required=True);p.add_argument('--destination',type=Path,required=True);a=p.parse_args()
    entries=INDEX['packets'][a.packet]
    if a.destination.exists():raise ValueError('Destination must not exist; other work is never overwritten')
    # Resolve every blob first; a shallow clone fails before creating a partial restoration.
    payloads=[(e,content(e)) for e in entries]
    a.destination.mkdir(parents=True,exist_ok=False)
    for e,data in payloads:write(a.destination,e['original_path'],data,e['mode'])
    print(json.dumps({'packet':a.packet,'files':len(payloads),'verified':True,'destination':str(a.destination)}))
if __name__=='__main__':main()
