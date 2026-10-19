#!/usr/bin/env python3
"""Mots Claude : tests originaux via adaptateur autonome, aucun moteur ou runtime simulé."""
from pathlib import Path
import argparse,subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[2];out=Path(a.out);out.mkdir(parents=True,exist_ok=True);lib=Path(a.gradle_home)/'lib'
m=(r/'domain-model/src/main/kotlin/com/programmesport/Model.kt').read_text()
block=m[m.index('enum class Block {'):m.index('\n}',m.index('enum class Block {'))+2]
step=m[m.index('data class Step('):m.index(') {',m.index('data class Step('))]+')\n'
load=m[m.index('enum class LoadKind {'):m.index('\n}',m.index('enum class LoadKind {'))+2]
number=m[m.index('fun number(n: Double)'):m.index('\nfun pace(',m.index('fun number(n: Double)'))]
# Déclarations réelles extraites, sans sérialiseurs ; types opaques non exercés par les tests de mots.
(out/'Types.kt').write_text('package com.programmesport\nimport java.util.Locale\n'+block+'\n'+load+'\ndata class Load(val kind: LoadKind)\nclass PrescriptionAdjustment\nclass SuggestionTrace\n'+step+'\n'+number)
test=(r/'experience-2027/src/test/kotlin/com/programmesport/experience/training/OnDemandWordsTest.kt').read_text().replace('org.junit.Assert.','portable.Assertions.').replace('org.junit.Test','portable.Test');(out/'OnDemandWordsTest.kt').write_text(test)
main='''import com.programmesport.experience.training.OnDemandWordsTest
fun main() {
 val tests=OnDemandWordsTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}
 tests.forEach {it.invoke(OnDemandWordsTest());println("OK "+it.name)}
 check(tests.size==9)
 println("OnDemandWords : 9 méthodes Claude réussies via adaptateur autonome ; pas JUnit/Android, pas de moteur/reducteur exécuté")
}
''';(out/'Main.kt').write_text(main)
paths=[out/'Types.kt',out/'OnDemandWordsTest.kt',out/'Main.kt',r/'tools/health-backfill-v2/Assertions.kt']+[r/x for x in ['experience-2027/src/main/kotlin/com/programmesport/experience/training/OnDemandWords.kt','experience-2027/src/main/kotlin/com/programmesport/experience/journal/ActivityDurations.kt','experience-2027/src/main/kotlin/com/programmesport/experience/journal/SportNames.kt']]
stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'));cmd=[a.java,'-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out/'checks.jar')]+list(map(str,paths))
with (out/'compile.txt').open('w') as log:subprocess.run(cmd,stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
