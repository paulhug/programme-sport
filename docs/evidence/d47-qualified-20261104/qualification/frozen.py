from pathlib import Path
import hashlib,json,subprocess
ROOT=Path('/workspace/d47-overlay-792-ignfixture')
BASE='792d4d0fced927445af0071383cedd4016de0faa'
def sha(path):return hashlib.sha256(Path(path).read_bytes()).hexdigest()
def snapshot():
 names=subprocess.check_output(['git','-C',str(ROOT),'ls-files','-z','--cached','--others','--exclude-standard']).decode().split('\0')
 def selected(n):
  return bool(n) and not n.startswith('docs/') and ('/src/' in n or n.startswith(('src/','buildSrc/','build-logic/','gradle/')) or n.endswith(('.gradle','.gradle.kts','.lockfile')) or n in ['gradle.properties','gradlew','gradlew.bat','settings.gradle.kts','local.properties'])
 paths=set(n for n in names if selected(n) and (ROOT/n).is_file())
 # Machine-local build inputs can be ignored by Git but still affect Gradle.
 if (ROOT/'local.properties').is_file():paths.add('local.properties')
 inputs={n:sha(ROOT/n) for n in sorted(paths)}
 head=subprocess.check_output(['git','-C',str(ROOT),'rev-parse','HEAD'],text=True).strip()
 return {'head':head,'inputs':inputs,'fingerprint':hashlib.sha256(json.dumps({'head':head,'inputs':inputs},sort_keys=True,separators=(',',':')).encode()).hexdigest()}
def validate(before):
 now=snapshot();assert now['head']==before['head']==BASE,'Base changed'
 assert now['inputs']==before['inputs'],'Source/build input changed, removed, or added after freeze'
 assert now['fingerprint']==before['fingerprint'];return now
