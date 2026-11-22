from pathlib import Path
import json,subprocess,hashlib
p=Path('/tmp/cw081-footway-order');config=json.load(open('/workspace/session-redflag-context-evidence/compile-config.json'));cp=json.load(open('/tmp/cw078-c18-raw/classpath.json'));result={}
for phase in ['6ba','f840','after']:
 out=p/(phase+'-classes');out.mkdir(exist_ok=True)
 cmd=config['prefix']+['-classpath',':'.join(cp),'-d',str(out),str(p/(phase+'-VectorBasemapStyle.kt')),str(p/'FootwayLayerOrderTest.kt')];(p/(phase+'-compile-command.json')).write_text(json.dumps(cmd,indent=2));r=subprocess.run(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(p/(phase+'-compile.log')).write_bytes(r.stdout);assert r.returncode==0,(phase,r.stdout.decode())
 cmd=[config['prefix'][0],'-Xmx256m','-cp',':'.join([str(out)]+cp),'org.junit.runner.JUnitCore','com.programmesport.map.FootwayLayerOrderTest'];(p/(phase+'-test-command.json')).write_text(json.dumps(cmd,indent=2));r=subprocess.run(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(p/(phase+'-test.log')).write_bytes(r.stdout);result[phase]={'compile_returncode':0,'test_returncode':r.returncode};print(phase,r.returncode,r.stdout.decode()[-1300:])
(p/'exits.json').write_text(json.dumps(result,indent=2));assert result['6ba']['test_returncode']==1 and result['f840']['test_returncode']==1 and result['after']['test_returncode']==0
