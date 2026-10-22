from pathlib import Path
import subprocess,sys,os
r=Path.cwd();out=Path(sys.argv[1]);out.mkdir(exist_ok=True)
s=(r/'tools/beta-convergence/verify-measured-trace.py').read_text();s=s[:s.index("with (out/'compile.txt')")]
s=s.replace("r=Path(__file__).resolve().parents[2]",'r=Path.cwd()')
sys.argv=['check','--gradle-home',os.environ['PROGRAMME_GRADLE_HOME'],'--java',os.environ.get('PROGRAMME_JAVA','java'),'--out',str(out)]
exec(s)
t=(r/'engine-core/src/test/kotlin/com/programmesport/OutingNotificationTest.kt').read_text().replace('import org.junit.Assert.*','\n'.join('import portable.Assertions.'+x for x in ['assertEquals','assertFalse','assertNotEquals','assertNull','assertTrue'])).replace('org.junit.Test','portable.Test');(out/'NotificationTests.kt').write_text(t)
m=(out/'Main.kt').read_text();pos=m.rfind('}')
m=m[:pos]+'''
 var count=0
 OutingNotificationTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}.forEach {it.invoke(OutingNotificationTest());count++;println("OK notification "+it.name)}
 check(count==7)
 val a=GpsSample(45.0,6.0,0,4.0,null,SampleUse.ACCEPTED)
 val b=a.copy(lat=45.001,timeMs=1000)
 check(!RecordedTraceExport.exportable(listOf(a),emptyList()))
 check(runCatching {RecordedTraceExport.prepare("synthetic",0,listOf(a),emptyList())}.isFailure)
 val exported=RecordedTraceExport.prepare("synthetic",0,listOf(a,b),emptyList())
 check(exported.xml==HistoricalRecordedGpx.write(listOf(a,b),emptyList()))
 check(exported.name.contains("UTC") && exported.zoneId=="UTC")
 check(exported.name==RecordedTraceExport.fileName("synthetic",0))
 check(exported.name!=RecordedTraceExport.fileName("other",0))
 println("OK export : point isolé refusé, XML historique identique, nom UTC stable et identité distincte")
 println("7 méthodes notification + 3 méthodes géométrie + comparaison historique + contrôles export réussis. Pas de stockage/SAF/Android.")
}''';(out/'Main.kt').write_text(m)
files += [out/'NotificationTests.kt', r/'engine-core/src/main/kotlin/com/programmesport/outing/OutingNotification.kt',r/'engine-core/src/main/kotlin/com/programmesport/outing/RecordedTraceExport.kt']
with (out/'compile.txt').open('w') as log:subprocess.run([a.java,'-Xmx768m','-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',cp,'-d',str(out/'checks.jar')]+list(map(str,files)),stdout=log,stderr=subprocess.STDOUT,check=True)
p=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+cp,'MainKt'],text=True,capture_output=True);(out/'results.txt').write_text(p.stdout+p.stderr);print(p.stdout+p.stderr);p.check_returncode()
