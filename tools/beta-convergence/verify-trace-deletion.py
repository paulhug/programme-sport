#!/usr/bin/env python3
"""Exécute les trois méthodes de contrat sur la vraie scène, via adaptateur autonome ; aucun Android/Gradle."""
from pathlib import Path
import argparse,subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[2];out=Path(a.out);out.mkdir(parents=True,exist_ok=True);lib=Path(a.gradle_home)/'lib'
t=(r/'experience-2027/src/test/kotlin/com/programmesport/experience/journal/TraceDeletionReceptionTest.kt').read_text().replace('org.junit.Assert.','portable.Assertions.').replace('org.junit.Test','portable.Test');(out/'Tests.kt').write_text(t)
(out/'Main.kt').write_text('''import com.programmesport.experience.journal.TraceDeletionReceptionTest
fun main() {
 val tests=TraceDeletionReceptionTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}
 check(tests.size==3)
 tests.forEach {it.invoke(TraceDeletionReceptionTest());println("OK "+it.name)}
 println("Trois méthodes réussies sur TraceDeletion réel via adaptateur autonome ; pas JUnit/Gradle/Android.")
}
''')
stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
files=[out/'Tests.kt',out/'Main.kt',r/'tools/health-backfill-v2/Assertions.kt',r/'experience-2027/src/main/kotlin/com/programmesport/experience/journal/TraceDeletion.kt']
with (out/'compile.txt').open('w') as log:subprocess.run([a.java,'-Xmx768m','-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out/'checks.jar')]+list(map(str,files)),stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
