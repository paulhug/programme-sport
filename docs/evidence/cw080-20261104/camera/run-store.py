from pathlib import Path
import subprocess,json,hashlib
p=Path('/tmp/cw080-camera');old=json.load(open('/workspace/cw078-c18-evidence/compile-command.json'));cp=old[old.index('-classpath')+1]
# Pin needed build artifacts before execution; never use a JAR being rewritten by a parent build.
deps=p/'dependencies';deps.mkdir(exist_ok=True);parts=[]
import shutil
for f in cp.split(':'):
 path=Path(f)
 if '/reception-guard/' in f and path.is_file():
  dest=deps/path.name;
  if not dest.exists():shutil.copy2(path,dest)
  parts.append(str(dest))
 else:parts.append(f)
cp=':'.join(parts)
plugin='/workspace/sport-build/gradle-home/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/2.4.20/134efaaf03af78908f8d2b3c1cf44f254938d8e6/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar'
files=[p/'after/experience-2027/src/main/kotlin/com/programmesport/experience/outdoor'/s for s in ['OutdoorCameraPose.kt','OutdoorUniverseStore.kt','AtomicOutdoorDocuments.kt']]+list((p/'after/experience-2027/src/test').rglob('*.kt'))
files+=[Path('/workspace/reception-guard/experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/AtomicOutdoorRecoveryTest.kt')]
cmd=old[:old.index('-classpath')]+['-classpath',cp,'-Xplugin='+plugin,'-d',str(p/'store-classes')]+list(map(str,files))
c=subprocess.run(cmd,capture_output=True,text=True);(p/'store-compile.log').write_text(c.stdout+c.stderr);receipt={'compile_command':cmd,'compile_exit':c.returncode};print('compile',c.returncode,flush=True)
if c.returncode:print(c.stdout+c.stderr)
else:
 run=[cmd[0],'-Xmx256m','-cp',str(p/'store-classes')+':'+cp+':/workspace/reception-guard/content/src/main/resources','org.junit.runner.JUnitCore','com.programmesport.experience.outdoor.OutdoorCameraStoreTest','com.programmesport.experience.outdoor.AtomicOutdoorRecoveryTest'];t=subprocess.run(run,capture_output=True,text=True);(p/'store-test.log').write_text(t.stdout+t.stderr);receipt.update(test_command=run,test_exit=t.returncode);print(t.stdout+t.stderr,flush=True)
receipt['dependencies']={str(f):hashlib.sha256(f.read_bytes()).hexdigest() for f in deps.glob('*.jar')};(p/'store-cli-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
