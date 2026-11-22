import pathlib,json,subprocess
p=pathlib.Path('/tmp/cw078-digitalbody');config=json.load(open('/workspace/session-redflag-context-evidence/compile-config.json'));cp=json.load(open('/tmp/cw078-c18-raw/classpath.json'));cp=['/tmp/cw078-c18-raw/before-classes']+cp
out=p/'classes';out.mkdir(exist_ok=True)
cmd=config['prefix']+['-classpath',':'.join(cp),'-d',str(out)]+[str(p/x) for x in ['DigitalBody.kt','ReferenceDigitalBody.kt','BodyEquivalence.kt']]
(p/'compile-command.json').write_text(json.dumps(cmd));r=subprocess.run(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(p/'compile.log').write_bytes(r.stdout);print('compile',r.returncode,r.stdout.decode()[-1800:]);assert r.returncode==0
cmd=[config['prefix'][0],'-Xmx384m','-cp',':'.join([str(out)]+cp),'com.programmesport.experience.body.BodyEquivalence'];(p/'run-command.json').write_text(json.dumps(cmd));r=subprocess.run(cmd,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(p/'run.log').write_bytes(r.stdout);print('run',r.returncode,r.stdout.decode());assert r.returncode==0
