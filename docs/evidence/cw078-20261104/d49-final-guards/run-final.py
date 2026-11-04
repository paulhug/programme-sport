import json,subprocess,pathlib,hashlib
root=pathlib.Path('/tmp/d49-marathon');repo=pathlib.Path('/workspace/reception-guard');origin=json.load(open('/workspace/cloud-paid-continuation-evidence/compile-command.json'))
cp=origin[origin.index('-classpath')+1].split(':');cp=[p for p in cp if '/app-ui/' not in p]
cp=[str(root/'dependencies'/pathlib.Path(p).name) if p.startswith(str(repo)) else p for p in cp];cp=':'.join(cp)
prefix=origin[:origin.index('-classpath')]+['-classpath',cp,'-Xfriend-paths='+str(root/'dependencies/engine-core.jar'),'-module-name','ProgrammeSport_engine_core']
common=[str(repo/'engine-core/src/main/kotlin/com/programmesport/chemin/c4/PathContracts.kt'),str(repo/'engine-core/src/main/kotlin/com/programmesport/chemin/c4/CheminProjector.kt'),str(repo/'engine-core/src/main/kotlin/com/programmesport/chemin/c6/AmbitionProtocols.kt')]
record=[]
for mode in ['red','green']:
 classes=pathlib.Path('/tmp/d49-guards')/(mode+'-classes');classes.mkdir(exist_ok=True)
 prod=root/'after'/'engine-core/src/main/kotlin/com/programmesport/chemin/c4/methods/PathMethods.kt'
 tests=[str(root/'after/engine-core/src/test/kotlin/com/programmesport/chemin/c4/D49MarathonBaseTest.kt')]
 names=['com.programmesport.chemin.c4.D49MarathonBaseTest','com.programmesport.chemin.c4.D49MarathonAdmissionTest']
 if mode=='green':
  tests+=[str(root/'after/engine-core/src/test/kotlin/com/programmesport/chemin/c4/D42CoverageRoutingTest.kt'),str(repo/'engine-core/src/test/kotlin/com/programmesport/chemin/c4/methods/PathMethodsTest.kt')]
  names+=['com.programmesport.chemin.c4.D42CoverageRoutingTest','com.programmesport.chemin.c4.PathMethodsTest']
 extras=[str(p) for p in pathlib.Path('/tmp/d49-guards/after/engine-core/src/main/kotlin').rglob('*.kt')]
 if mode=='red': extras=[p.replace('/d49-guards/after/','/d49-guards/before/') if p.endswith(('PathComposer.kt','PathPrescriptionCritic.kt')) else p for p in extras]
 tests+=[str(pathlib.Path('/tmp/d49-guards/after/engine-core/src/test/kotlin/com/programmesport/chemin/c4/D49MarathonAdmissionTest.kt'))]
 cmd=prefix+['-d',str(classes)]+common+[str(prod)]+extras+tests
 c=subprocess.run(cmd,capture_output=True,text=True);(pathlib.Path('/tmp/d49-guards')/(mode+'-compile.log')).write_text(c.stdout+c.stderr)
 rec={'mode':mode,'compile_command':cmd,'compile_exit':c.returncode}
 print(mode,'compile',c.returncode,flush=True)
 if c.returncode:print(c.stdout+c.stderr)
 else:
  run=[cmd[0],'-Xmx256m','-cp',str(classes)+':'+cp+':'+str(repo/'content/src/main/resources')+':'+str(repo/'engine-core/src/test/resources'),'org.junit.runner.JUnitCore']+names
  t=subprocess.run(run,capture_output=True,text=True);(pathlib.Path('/tmp/d49-guards')/(mode+'-test.log')).write_text(t.stdout+t.stderr);rec.update(test_command=run,test_exit=t.returncode)
  print(t.stdout+t.stderr,flush=True)
 record.append(rec)
 (pathlib.Path('/tmp/d49-guards')/'guards-cli-receipt.json').write_text(json.dumps(record,indent=2)+'\n')
