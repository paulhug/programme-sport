from pathlib import Path
import json,subprocess,hashlib
p=Path('/workspace/cw076-core-evidence');repo=Path('/workspace/cw076-core-style');previous=json.loads((p/'compiler-runtime-provenance.json').read_text());args=previous['compilerCommand'];prefix=args[:args.index('-d')];cp=prefix.index('-classpath')+1
old=Path('/workspace/d47-overlay-792-ignfixture');jars=[old/'engine-core/build/libs/engine-core.jar',old/'domain-model/build/libs/domain-model.jar'];assert all(f.is_file() for f in jars)
prefix[cp]+=':'+':'.join(map(str,jars));prefix.insert(1,'-Xmx384m');sources=[str(repo/'engine-core/src/main/kotlin/com/programmesport'/f) for f in ['map/VectorBasemapSource.kt','map/VectorBasemapStyle.kt','regional/RegionalMapStyle.kt','regional/RegionalLabels.kt','regional/VectorTile.kt']];tests=[str(repo/'engine-core/src/test/kotlin/com/programmesport'/f) for f in ['map/VectorBasemapTest.kt','map/Cw076VectorStyleTest.kt','regional/RegionalOfflineStyleTest.kt','regional/RegionalOpenMapTilesTest.kt','regional/Cw076RegionalLabelsTest.kt','regional/OpenMapTilesMvtFixture.kt']];command=prefix+['-module-name','ProgrammeSport_engine_core','-Xfriend-paths='+str(jars[0]),'-d',str(p/'classes'),*sources,*tests,str(p/'ExportStyles.kt')];(p/'cli-command.json').write_text(json.dumps(command,indent=2)+'\n')
with (p/'compile-cli.log').open('w') as log:r=subprocess.run(command,stdout=log,stderr=subprocess.STDOUT)
(p/'compile-cli-exit.json').write_text(json.dumps({'exitCode':r.returncode,'gradleRun':False},indent=2)+'\n');print('Compiler exit',r.returncode)
if r.returncode:print((p/'compile-cli.log').read_text());raise SystemExit(r.returncode)
classpath=str(p/'classes')+':'+':'.join(previous['runtimeClasspath']+list(map(str,jars)));(p/'runtime-classpath.txt').write_text(classpath)
commands=[['/workspace/sport-toolchain/java21/bin/java','-Xmx256m','-cp',classpath,'org.junit.runner.JUnitCore',*['com.programmesport.'+s for s in ['map.VectorBasemapTest','map.Cw076VectorStyleTest','regional.RegionalOfflineStyleTest','regional.RegionalOpenMapTilesTest','regional.Cw076RegionalLabelsTest']]],['/workspace/sport-toolchain/java21/bin/java','-Xmx128m','-cp',classpath,'ExportStylesKt',str(p/'styles')]]
for i,c in enumerate(commands):
 with (p/('tests-cli.log' if i==0 else 'export-cli.log')).open('w') as log:r=subprocess.run(c,stdout=log,stderr=subprocess.STDOUT)
 print(('Tests' if i==0 else 'Export'),'exit',r.returncode)
 if r.returncode:print((p/('tests-cli.log' if i==0 else 'export-cli.log')).read_text());raise SystemExit(r.returncode)
