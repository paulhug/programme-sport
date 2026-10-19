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
change=(r/'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionChange.kt').read_text()
constant=change[change.index('internal const val SESSION_CHANGE_UNSUPPORTED'):change.index('/** Libellé de repli')]
catalog=change[change.index('internal data class SessionChangeSport('):change.index('internal data class SessionChangeView(')]
(out/'Catalog.kt').write_text('package com.programmesport.adaptive\nimport com.programmesport.SessionKind\n'+constant+catalog)
engine=(r/'engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt').read_text();kind=engine[engine.index('enum class SessionKind('):engine.index('\n}',engine.index('enum class SessionKind('))+2]
(out/'SessionKind.kt').write_text('package com.programmesport\n'+kind)
(out/'Main.kt').write_text('''import com.programmesport.experience.journal.SportNamesTest
import com.programmesport.adaptive.*
fun main() {
 val tests=SportNamesTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}
 tests.forEach {it.invoke(SportNamesTest())}
 check(tests.size==2)
 check(sports["hike"]=="Randonnée" && sports["ruck"]=="Marche chargée")
 check(sportName("unknown-id")=="Activité sportive")
 check(sports.keys.first()=="strength")
 val catalog=sessionChangeSports()
 check(catalog.filter {it.enabled}.map {it.id}==listOf("strength","run","hyrox","swim","bike","climb","walk","ruck","mobility"))
 check(catalog.filterNot {it.enabled}.map {it.id}.toSet()==setOf("other","trail","hike","mtb","row"))
 check(catalog.first().kinds==listOf(com.programmesport.SessionKind.STRENGTH,com.programmesport.SessionKind.CALISTHENICS))
 println("Catalogue réel : 3 contrôles purs réussis ; ancien test limité à 3 sports périmé depuis Sport49")
 println("SportNames : 2 méthodes Claude exécutées via adaptateur autonome, 4 contrôles des raccords purs réussis ; pas JUnit/Android")
}
''')
stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
cmd=[a.java,'-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out/'checks.jar'),str(source),str(out/'SportNamesTest.kt'),str(out/'AndroidNames.kt'),str(out/'Catalog.kt'),str(out/'SessionKind.kt'),str(out/'Main.kt'),str(r/'tools/health-backfill-v2/Assertions.kt')]
with (out/'compile.txt').open('w') as log:subprocess.run(cmd,stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
