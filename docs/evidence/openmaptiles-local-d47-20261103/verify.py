from pathlib import Path
import subprocess,json,hashlib
root=Path('/workspace/d47-openmaptiles-local');out=Path('/tmp/d47-openmaptiles-proof')
cache=Path('/workspace/sport-build/gradle-home/caches/modules-2/files-2.1')
def jar(group,artifact,version):return next((cache/group/artifact/version).glob('*/*.jar'))
stdlib=jar('org.jetbrains.kotlin','kotlin-stdlib','2.4.20')
common=[stdlib,jar('org.jetbrains.kotlinx','kotlinx-serialization-core-jvm','1.9.0'),jar('org.jetbrains.kotlinx','kotlinx-serialization-json-jvm','1.9.0'),jar('junit','junit','4.13.2'),jar('org.hamcrest','hamcrest-core','1.3')]
compiler=[jar('org.jetbrains.kotlin','kotlin-compiler-embeddable','2.4.20'),stdlib,jar('org.jetbrains.kotlin','kotlin-script-runtime','2.4.20'),jar('org.jetbrains.kotlin','kotlin-reflect','1.6.10'),jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm','1.8.0'),jar('org.jetbrains','annotations','13.0')]
java='/workspace/sport-toolchain/java21/bin/java'
core=Path('/workspace/experience-source19/engine-core/build/classes/kotlin/main')
domain=Path('/workspace/experience-source19/domain-model/build/classes/kotlin/main')
common += [core,domain,jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm','1.11.0')]
plugin=jar('org.jetbrains.kotlin','kotlin-serialization-compiler-plugin-embeddable','2.4.20')
files=list((root/'engine-core/src/main/kotlin/com/programmesport/regional').glob('*.kt'))+[root/'engine-core/src/main/kotlin/com/programmesport/map/VectorBasemapSource.kt',root/'engine-core/src/main/kotlin/com/programmesport/map/VectorBasemapStyle.kt',root/'engine-core/src/test/kotlin/com/programmesport/regional/RegionalOfflineStyleTest.kt',root/'engine-core/src/test/kotlin/com/programmesport/regional/RegionalMapTest.kt',root/'engine-core/src/test/kotlin/com/programmesport/map/VectorBasemapTest.kt',root/'engine-core/src/test/kotlin/com/programmesport/regional/RegionalMapCrashMain.kt']
export=out/'ExportStyles.kt';export.write_text('import com.programmesport.regional.*\nimport kotlinx.serialization.json.*\nfun main() {\n val card=RegionalAtlas.Card("omt-style","Style synthétique",0.0,-85.0,180.0,0.0,"ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","unknown","Fixture")\n val metadata=RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES)\n for(dark in listOf(false,true)) {\n  val f=RegionalMapStyle.fragments("/tmp/valid/omt.pmtiles",metadata,card.attribution,dark)\n  val style=buildJsonObject {put("version",8);put("sources",f.sources);put("layers",f.layers)}\n  java.io.File("/tmp/d47-openmaptiles-proof/"+if(dark) "dark.json" else "light.json").writeText(style.toString())\n }\n}\n')
focused=out/'FocusedCrashCase.kt';focused.write_text('import org.junit.runner.JUnitCore\nimport org.junit.runner.Request\nfun main() {\n val r=JUnitCore().run(Request.method(com.programmesport.regional.RegionalOpenMapTilesTest::class.java,"unrelatedPoiNamesCannotConsumeTheLocalPlaceLabelBudget"))\n println("run="+r.runCount+" failures="+r.failureCount+" ignored="+r.ignoreCount);r.failures.forEach { println(it.trace) };check(r.wasSuccessful())\n}\n')
files += [focused,root/'engine-core/src/test/kotlin/com/programmesport/regional/RegionalOpenMapTilesTest.kt',root/'engine-core/src/test/kotlin/com/programmesport/regional/OpenMapTilesMvtFixture.kt']
compile=[java,'-Xmx768m','-cp',':'.join(map(str,compiler)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-Xplugin='+str(plugin),'-Xfriend-paths='+str(core),'-classpath',':'.join(map(str,common)),'-d',str(out/'classes'),*map(str,files),str(export)]
with (out/'compile.log').open('w') as log:r=subprocess.run(compile,stdout=log,stderr=subprocess.STDOUT)
print('compileExit',r.returncode)
if r.returncode:print((out/'compile.log').read_text());raise SystemExit(r.returncode)
cp=str(out/'classes')+':'+':'.join(map(str,common))+':'+str(root/'engine-core/src/test/resources')
with (out/'tests.log').open('w') as log:r=subprocess.run([java,'-cp',cp,'org.junit.runner.JUnitCore','com.programmesport.regional.RegionalOpenMapTilesTest','com.programmesport.regional.RegionalOfflineStyleTest','com.programmesport.regional.RegionalMapTest'],stdout=log,stderr=subprocess.STDOUT)
print((out/'tests.log').read_text());print('testExit',r.returncode)
if r.returncode:raise SystemExit(r.returncode)
subprocess.run([java,'-cp',cp,'ExportStylesKt'],check=True)
(out/'runtime.json').write_text(json.dumps({'compilerCommand':compile,'runtimeClasspath':[str(p) for p in common],'runtimeSha256':{str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in common+compiler+[plugin] if p.is_file()},'sourcesSha256':{str(p.relative_to(root)) if p.is_relative_to(root) else str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in files},'compileExit':0,'testExit':0},indent=2))
