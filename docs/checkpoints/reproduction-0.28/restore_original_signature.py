#!/usr/bin/env python3
"""Restore the preserved public signing block only onto the exact 0.28 APK bytes.
Usage: python3 restore_original_signature.py rebuilt.apk output-new.apk
Never overwrites a file; this is not a signing tool and contains no private key.
"""
import hashlib,json,sys
from pathlib import Path

def restore(source:Path,output:Path):
    root=Path(__file__).resolve().parent
    manifest=json.loads((root/'reproduction-manifest.json').read_text())
    block=(root/'original-signing-block.bin').read_bytes()
    data=source.read_bytes()
    sha=lambda value:hashlib.sha256(value).hexdigest()
    a,b=manifest['block_start'],manifest['block_end']
    if len(data)!=manifest['length'] or sha(data[:a])!=manifest['prefix_sha256'] or sha(data[b:])!=manifest['suffix_sha256']:
        raise ValueError('Refused: rebuilt APK differs outside its signing block.')
    if sha(block)!=manifest['signing_block_sha256'] or len(block)!=b-a:
        raise ValueError('Refused: original signing block is missing or changed.')
    result=data[:a]+block+data[b:]
    if sha(result)!=manifest['apk_sha256']:
        raise ValueError('Refused: output would not match the original APK.')
    with output.open('xb') as stream: stream.write(result)
    return sha(result)

if __name__=='__main__':
    if len(sys.argv)!=3: raise SystemExit(__doc__)
    print(restore(Path(sys.argv[1]),Path(sys.argv[2])))
