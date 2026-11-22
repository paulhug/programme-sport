from pathlib import Path
import subprocess,json,hashlib
root=Path('/workspace/vector-map-d47');out=Path('/tmp/vector-d47-proof')
cache=Path('/workspace/sport-build/gradle-home/caches/modules-2/files-2.1')
def jar(group,artifact,version):return next((cache/group/artifact/version).glob('*/*.jar'))
stdlib=jar('org.jetbrains.kotlin','kotlin-stdlib','2.4.20')
common=[stdlib,jar('org.jetbrains.kotlinx','kotlinx-serialization-core-jvm','1.9.0'),jar('org.jetbrains.kotlinx','kotlinx-serialization-json-jvm','1.9.0'),jar('junit','junit','4.13.2'),jar('org.hamcrest','hamcrest-core','1.3')]
compiler=[jar('org.jetbrains.kotlin','kotlin-compiler-embeddable','2.4.20'),stdlib,jar('org.jetbrains.kotlin','kotlin-script-runtime','2.4.20'),jar('org.jetbrains.kotlin','kotlin-reflect','1.6.10'),jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm','1.8.0'),jar('org.jetbrains','annotations','13.0')]
java='/workspace/sport-toolchain/java21/bin/java'
files=[root/'engine-core/src/main/kotlin/com/programmesport/map/VectorBasemapSource.kt',root/'engine-core/src/main/kotlin/com/programmesport/map/VectorBasemapStyle.kt',root/'engine-core/src/test/kotlin/com/programmesport/map/VectorBasemapTest.kt']
export=out/'ExportStyles.kt';export.write_text('''import com.programmesport.map.VectorBasemapStyle
fun main() { for(dark in listOf(false,true)) java.io.File("/tmp/vector-d47-proof/"+if(dark) "dark.json" else "light.json").writeText(VectorBasemapStyle.json(dark)) }
''')
compile=[java,'-cp',':'.join(map(str,compiler)),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-classpath',':'.join(map(str,common)),'-d',str(out/'classes'),*map(str,files),str(export)]
with (out/'compile.log').open('w') as log:r=subprocess.run(compile,stdout=log,stderr=subprocess.STDOUT)
print('compileExit',r.returncode)
if r.returncode:print((out/'compile.log').read_text());raise SystemExit(r.returncode)
cp=str(out/'classes')+':'+':'.join(map(str,common))
with (out/'tests.log').open('w') as log:r=subprocess.run([java,'-cp',cp,'org.junit.runner.JUnitCore','com.programmesport.map.VectorBasemapTest'],stdout=log,stderr=subprocess.STDOUT)
print((out/'tests.log').read_text());print('testExit',r.returncode)
if r.returncode:raise SystemExit(r.returncode)
subprocess.run([java,'-cp',cp,'ExportStylesKt'],check=True)
(out/'runtime.json').write_text(json.dumps({'compilerCommand':compile,'runtimeClasspath':[str(p) for p in common],'runtimeSha256':{str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in common+compiler},'sourcesSha256':{str(p.relative_to(root)):hashlib.sha256(p.read_bytes()).hexdigest() for p in files},'compileExit':0,'testExit':0},indent=2))
