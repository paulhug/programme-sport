#!/usr/bin/env bash
set -euo pipefail
manifest_path=${1:?Usage: qualify-d47-regional-targets.sh frozen-source-before.json [overlay] [received-manifest]}
d47_checkout=${2:-/workspace/d47-overlay-090-final}
python3 - "$manifest_path" "$d47_checkout" <<'PY'
from pathlib import Path
import hashlib,json,re,subprocess,sys
m=json.loads(Path(sys.argv[1]).read_text());r=Path(sys.argv[2]).resolve();inputs=m.get('inputs',m.get('files'));assert isinstance(inputs,dict) and inputs,'Frozen complete source inputs required'
head=m.get('head',m.get('sha',m.get('source')));assert isinstance(head,str) and re.fullmatch('[0-9a-f]{40}',head),'Exact base HEAD required'
assert subprocess.check_output(['git','-C',str(r),'rev-parse','HEAD'],text=True).strip()==head,'Overlay base differs'
for name,expected in inputs.items():
 p=Path(name);assert not p.is_absolute() and '..' not in p.parts,name
 assert hashlib.sha256((r/p).read_bytes()).hexdigest()==expected,'Input changed after freeze: '+name
# This validates an explicitly frozen overlay; it does not claim a clean published source SHA.
print('D47_INPUTS_VERIFIED',len(inputs),'base',head)
PY
receipt_path=${3:-/workspace/d47-ready-090/received-manifest.json}
app_targets=$(python3 - "$receipt_path" "$d47_checkout" <<'PY_TARGETS'
from pathlib import Path
import json,sys
j=json.loads(Path(sys.argv[1]).read_text());assert Path(j['worktree']).resolve()==Path(sys.argv[2]).resolve()
classes=['com.programmesport.adaptive.MapBackgroundPolicyTest']
for c in classes:
 assert (Path(sys.argv[2])/'app-ui/src/test/kotlin'/Path(c.replace('.','/')+'.kt')).is_file(),c
print('\n'.join(classes))
PY_TARGETS
)
mapfile -t app_classes <<< "$app_targets"
printf 'D47_APP_CLASSES %s\n' "${app_classes[@]}"
cd "$d47_checkout"
gradle_args=(-I /workspace/qualification-d47-792-ignfixture/test-home.init.gradle --continue --dependency-verification=strict --no-build-cache
 :app-ui:testDebugUnitTest)
for class_name in "${app_classes[@]}"; do gradle_args+=(--tests "$class_name"); done
gradle_args+=(:app-ui:lintDebug)
exec /workspace/qualification-d47-792-ignfixture/record-gradle-argv.py "${gradle_args[@]}"
