from pathlib import Path
import json,subprocess,hashlib
p=Path('/tmp/d49-full-assertions');prior=json.load(open('/tmp/d49-guards/guards-cli-receipt.json'))[-1]['compile_command'];cp='/tmp/d49-null-timezone-fix/green-classes:/tmp/d49-guards/green-classes:'+prior[prior.index('-classpath')+1]
records=[]
# The fresh immutable full-suite receipt already supplies the red; only corrected tests run here.
classes=p/'classes';cmd=prior[:prior.index('-classpath')]+['-classpath',cp,'-d',str(classes)]+[str(f) for f in (p/'after').rglob('*.kt')]
c=subprocess.run(cmd,capture_output=True,text=True);(p/'compile.log').write_text(c.stdout+c.stderr);rec={'compile_command':cmd,'compile_exit':c.returncode};print('compile',c.returncode,flush=True)
if c.returncode:print(c.stdout+c.stderr)
else:
 tcmd=[cmd[0],'-Xmx256m','-cp',str(classes)+':'+cp+':/workspace/reception-guard/content/src/main/resources:/workspace/reception-guard/engine-core/src/test/resources','org.junit.runner.JUnitCore','com.programmesport.chemin.c4.CheminProjectorJourneyTest','com.programmesport.chemin.c4.D42OfficialRoadEvidenceTest']
 t=subprocess.run(tcmd,capture_output=True,text=True);(p/'test.log').write_text(t.stdout+t.stderr);rec.update(test_command=tcmd,test_exit=t.returncode);print(t.stdout+t.stderr,flush=True)
(p/'cli-receipt.json').write_text(json.dumps(rec,indent=2)+'\n')
