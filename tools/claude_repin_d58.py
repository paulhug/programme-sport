# Claude helper: refresh the D58 overlay pins in tools/verify_private_final_review.py for a given source commit.
# Usage: python3 tools/claude_repin_d58.py <repo-root> <source-sha>
import sys, re, subprocess, hashlib, pprint, importlib.util
root = sys.argv[1]; src = sys.argv[2]
p = root + '/tools/verify_private_final_review.py'
spec = importlib.util.spec_from_file_location('v', p); v = importlib.util.module_from_spec(spec); spec.loader.exec_module(v)
delta = subprocess.check_output(['git','-C',root,'diff','--name-only','--no-renames',v.D58_BASE_SOURCE,src],text=True).splitlines()
paths = set(delta) - v.D56_CHAIN_PATHS
files = {}
for path in sorted(paths):
    old = v.D58_FIX['files'].get(path)
    row = subprocess.check_output(['git','-C',root,'ls-tree',src,'--',path])
    if not row:
        files[path] = old if old else {'mode':'deleted','sha256':hashlib.sha256(subprocess.check_output(['git','-C',root,'show',v.D58_BASE_SOURCE+':'+path])).hexdigest()}; continue
    blob = subprocess.check_output(['git','-C',root,'show',src+':'+path])
    files[path] = {'mode':'100644','sha256':hashlib.sha256(blob).hexdigest()}
added = paths - v.D58_PATHS; removed = v.D58_PATHS - paths
print('added', sorted(added)); print('removed', sorted(removed))
text = open(p).read()
i = text.index('D58_PATHS = frozenset(['); j = text.index('])', i) + 2
text = text[:i] + 'D58_PATHS = frozenset(' + pprint.pformat(sorted(paths), width=120) + ')' + text[j:]
i = text.index('D58_FIX = {'); j = text.index("'source': '", i); j = text.index('}', j) + 1
text = text[:i] + 'D58_FIX = ' + pprint.pformat({'files': files, 'source': src}, width=120) + text[j:]
open(p,'w').write(text)
