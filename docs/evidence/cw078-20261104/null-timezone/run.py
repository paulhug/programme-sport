import pathlib,json,subprocess
p=pathlib.Path('/tmp/d49-null-timezone-fix');r=json.load(open('/tmp/d49-guards/guards-cli-receipt.json'))[-1];old=r['compile_command'];cp='/tmp/d49-guards/green-classes:'+old[old.index('-classpath')+1]
receipts=[]
for mode in ['red','green']:
 classes=p/(mode+'-classes');classes.mkdir(exist_ok=True)
 helper=p/('before' if mode=='red' else 'after')/'engine-core/src/main/kotlin/com/programmesport/chemin/c4/D49MarathonAdmission.kt'
 test=p/'after/engine-core/src/test/kotlin/com/programmesport/chemin/c4/D49NullTimezoneTest.kt'
 cmd=old[:old.index('-classpath')]+['-classpath',cp,'-d',str(classes),str(helper),str(test)]
 c=subprocess.run(cmd,capture_output=True,text=True);(p/(mode+'-compile.log')).write_text(c.stdout+c.stderr);receipt={'mode':mode,'compile_command':cmd,'compile_exit':c.returncode};print(mode,'compile',c.returncode,flush=True)
 if c.returncode==0:
  tcmd=[cmd[0],'-Xmx256m','-cp',str(classes)+':'+cp+':/workspace/reception-guard/content/src/main/resources','org.junit.runner.JUnitCore','com.programmesport.chemin.c4.D49NullTimezoneTest']
  t=subprocess.run(tcmd,capture_output=True,text=True);(p/(mode+'-test.log')).write_text(t.stdout+t.stderr);receipt.update(test_command=tcmd,test_exit=t.returncode);print(t.stdout+t.stderr,flush=True)
 else:print(c.stdout+c.stderr)
 receipts.append(receipt);(p/'cli-receipt.json').write_text(json.dumps(receipts,indent=2)+'\n')
