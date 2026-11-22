from pathlib import Path
import hashlib,json,subprocess
ROOT=Path('/workspace/cw076-convergence');BASE='8fc99ce0d273174b479ba6c803334828c0cedc62'
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git','-C',str(ROOT),*args],text=True).strip()
def inputs():
 old=json.loads(Path('/workspace/qualification-baseline-f03/source-before.json').read_text())['inputs'];paths=set(git('ls-files').splitlines())|set(git('ls-files','--others','--exclude-standard').splitlines())|set(old)
 return {n:sha(ROOT/n) for n in sorted(paths) if not n.startswith('docs/') and (ROOT/n).is_file() and ('/src/' in n or n in old or n.endswith('build.gradle.kts') or n.endswith('gradle.lockfile') or n in ['settings.gradle.kts','gradle/verification-metadata.xml'])}
def snapshot():
 assert git('rev-parse','HEAD')==BASE
 data={'head':BASE,'tree':git('rev-parse','HEAD^{tree}'),'gitStatus':git('status','--porcelain','--untracked-files=normal'),'inputs':inputs()};data['fingerprint']=hashlib.sha256(json.dumps(data,sort_keys=True,separators=(',',':')).encode()).hexdigest();return data
def validate(before):
 now=snapshot();assert now==before,'Frozen overlay source/status/input set differs';return now
