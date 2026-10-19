#!/usr/bin/env python3
"""Exécute les deux tests Claude et les raccords purs extraits ; aucun Android/JUnit revendiqué."""
from pathlib import Path
import argparse,subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[2];out=Path(a.out);out.mkdir(parents=True,exist_ok=True);lib=Path(a.gradle_home)/'lib'
source=r/'experience-2027/src/main/kotlin/com/programmesport/experience/journal/SportNames.kt'
test=(r/'experience-2027/src/test/kotlin/com/programmesport/experience/journal/SportNamesTest.kt').read_text().replace('org.junit.Assert.','portable.Assertions.').replace('org.junit.Test','portable.Test')
(out/'SportNamesTest.kt').write_text(test)
s=(r/'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt').read_text();s=s[s.index('internal fun sportName('):s.index('val stamp:')]
(out/'AndroidNames.kt').write_text('package com.programmesport.adaptive\n'+s)
(out/'Main.kt').write_text('''import com.programmesport.experience.journal.SportNamesTest
import com.programmesport.adaptive.*
fun main() {
 val tests=SportNamesTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}
 tests.forEach {it.invoke(SportNamesTest())}
 check(tests.size==2)
 check(sports["hike"]=="Randonnée" && sports["ruck"]=="Marche chargée")
 check(sportName("unknown-id")=="Activité sportive")
 check(sports.keys.first()=="strength")
 println("SportNames : 2 méthodes Claude exécutées via adaptateur autonome, 4 contrôles des raccords purs réussis ; pas JUnit/Android")
}
''')
stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
cmd=[a.java,'-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out/'checks.jar'),str(source),str(out/'SportNamesTest.kt'),str(out/'AndroidNames.kt'),str(out/'Main.kt'),str(r/'tools/health-backfill-v2/Assertions.kt')]
with (out/'compile.txt').open('w') as log:subprocess.run(cmd,stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
