#!/usr/bin/env python3
"""Rehydrate the pinned official package locally; no network and no npm install scripts."""
import pathlib,json,hashlib,base64,tarfile
root=pathlib.Path(__file__).resolve().parent
meta=json.loads((root/'vendor/fontnik-0.7.7.metadata.json').read_text())
data=(root/'vendor/fontnik-0.7.7.tgz').read_bytes()
assert hashlib.sha256(data).hexdigest()=='d93ebf03e611b2dee5ffce3c09457a24c9e163dfd355482716d6b90cc9173d81'
assert 'sha512-'+base64.b64encode(hashlib.sha512(data).digest()).decode()==meta['dist']['integrity']
target=root/'vendor/fontnik-0.7.7'
if not target.exists():
 with tarfile.open(root/'vendor/fontnik-0.7.7.tgz') as t:
  for m in t.getmembers():
   p=pathlib.PurePosixPath(m.name)
   assert not p.is_absolute() and '..' not in p.parts and (m.isfile() or m.isdir())
  t.extractall(target,filter='data')
expected=json.loads((root/'TOOLCHAIN.json').read_text())['nativeSha256']
assert hashlib.sha256((target/'package/prebuilds/linux-x64/fontnik.node').read_bytes()).hexdigest()==expected
print('Official pinned fontnik package ready; no network or install scripts')
