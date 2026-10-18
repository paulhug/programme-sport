#!/usr/bin/env python3
"""Contre-épreuves Kotlin autonomes ; aucun changement des dépendances du produit, aucun test Android.
Utilise seulement le compilateur livré avec Gradle ; les adaptateurs d'assertion ne sont pas JUnit.
"""
import argparse
from pathlib import Path
import subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);args=p.parse_args()
root=Path(__file__).resolve().parents[2];out=Path(args.out).resolve();out.mkdir(parents=True,exist_ok=True)
lib=Path(args.gradle_home)/'lib';stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
base='82461af4a587ba1b3bebe72b944c81dd36d7b124'
health='experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt'
old=subprocess.check_output(['git','show',base+':'+health],cwd=root).decode()
core=old[old.index('    fun encodeBackfill('):old.index('    private val BACKFILL_DAY')]
catch=old[old.index('    fun catchUpFrom('):old.index('    /**\n     * Le filtre de changements',old.index('    fun catchUpFrom('))]
prefix='package com.programmesport.experience.health\nimport java.time.*\nimport java.time.format.DateTimeFormatter\nimport java.time.temporal.ChronoUnit\nimport java.util.Locale\nobject HealthSync {\nprivate val BACKFILL_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)\n'
(out/'Before.kt').write_text(prefix+catch+core+'}\n'+old[old.index('enum class BackfillChannel'):])
def run(name,paths,main):
    jar=out/(name+'.jar')
    cmd=[args.java,'-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(jar)]+list(map(str,paths))
    with (out/(name+'-compile.txt')).open('w') as log:subprocess.run(cmd,cwd=root,stdout=log,stderr=subprocess.STDOUT,check=True)
    result=subprocess.run([args.java,'-cp',str(jar)+':'+str(stdlib),main],cwd=root,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    (out/(name+'-results.txt')).write_text(result.stdout);print(result.stdout,end='');result.check_returncode()
run('before',[out/'Before.kt',Path(__file__).with_name('BeforeChecks.kt')],'com.programmesport.experience.health.BeforeChecksKt')
s=(root/'domain-model/src/main/kotlin/com/programmesport/HealthAutoModel.kt').read_text();a=s.index('enum class HealthAutoStatus');b=s.index('\n}',a)+2
(out/'HealthAutoStatus.kt').write_text('package com.programmesport\n'+s[a:b]+'\n')
s=(root/'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthHome.kt').read_text();a=s.index('enum class SourceReadKind');b=s.index('\n',s.index('data class SourceRead(',a))
(out/'SourceRead.kt').write_text('package com.programmesport.experience.health\n'+s[a:b]+'\n')
s=(root/'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncTest.kt').read_text().replace('org.junit.Assert.','portable.Assertions.').replace('org.junit.Test','portable.Test')
(out/'PortableHealthSyncTest.kt').write_text(s)
(out/'Main.kt').write_text('''import com.programmesport.experience.health.HealthSyncTest
fun main() {
 var passed=0;var failed=0
 HealthSyncTest::class.java.declaredMethods.filter { it.isAnnotationPresent(portable.Test::class.java) }.sortedBy {it.name}.forEach {
  try { it.invoke(HealthSyncTest());passed++;println("OK ${it.name}") }
  catch(t:java.lang.reflect.InvocationTargetException) {failed++;println("ECHEC ${it.name}: ${t.cause}")}
 }
 println("HealthSync : $passed réussis, $failed échecs (runner autonome, pas JUnit/Gradle)")
 check(failed==0)
 com.programmesport.experience.health.main()
}
''')
run('after',[out/'HealthAutoStatus.kt',out/'SourceRead.kt',root/health,root/'experience-2027/src/main/kotlin/com/programmesport/experience/health/BackfillLedger.kt',root/'experience-2027/src/test/kotlin/com/programmesport/experience/health/BackfillLedgerChecks.kt',out/'PortableHealthSyncTest.kt',Path(__file__).with_name('Assertions.kt'),Path(__file__).with_name('AfterChecks.kt'),out/'Main.kt'],'MainKt')
