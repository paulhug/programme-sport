#!/usr/bin/env python3
"""Géométrie pure réelle et comparaison GPX historique ; OutingStore opaque/non appelé, aucune qualification stockage/Android."""
from pathlib import Path
import argparse,subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[2];out=Path(a.out);out.mkdir(parents=True,exist_ok=True);lib=Path(a.gradle_home)/'lib'
m=(r/'engine-core/src/main/kotlin/com/programmesport/RouteMath.kt').read_text();s='package com.programmesport\nimport kotlin.math.*\nobject RouteMath {\n'+m[m.index('    const val EARTH_M'):m.index('    fun target(')]+'}\n';(out/'RouteMath.kt').write_text(s)
(out/'Routes.kt').write_text((r/'domain-model/src/main/kotlin/com/programmesport/Routes.kt').read_text().replace('import kotlinx.serialization.Serializable','').replace('@Serializable',''))
gps=(r/'engine-core/src/main/kotlin/com/programmesport/outing/ActivityRecorder.kt').read_text();gps=gps[gps.index('enum class SampleUse'):gps.index('data class RecordingSummary')].replace('@Serializable','')
marks=(r/'engine-core/src/main/kotlin/com/programmesport/outing/OutingStore.kt').read_text();marks=marks[marks.index('@Serializable enum class OutingMarkKind'):marks.index('@Serializable data class OutingMetadata')].replace('@Serializable','')
# Types réels sans sérialiseurs. La dépendance de read n'est jamais exercée par ce banc de géométrie.
opaque='''class OutingStore {
 fun readJournal(id:String):List<GpsSample> = error("Hors banc : stockage non exécuté")
 fun readMarks(id:String):List<OutingMark> = error("Hors banc : stockage non exécuté")
 fun metadata(id:String):String? = error("Hors banc : stockage non exécuté")
}
''';(out/'Types.kt').write_text('package com.programmesport.outing\n'+gps+marks+opaque)
old=subprocess.check_output(['git','show','9071f2d469e4098ae42613a4323a40af0494759a:engine-core/src/main/kotlin/com/programmesport/outing/RecordedGpx.kt'],cwd=r,text=True).replace('object RecordedGpx','object HistoricalRecordedGpx');(out/'HistoricalRecordedGpx.kt').write_text(old)
t=(r/'engine-core/src/test/kotlin/com/programmesport/MeasuredTraceGeometryTest.kt').read_text().replace('org.junit.Assert.','portable.Assertions.').replace('org.junit.Test','portable.Test');(out/'Tests.kt').write_text(t)
(out/'Main.kt').write_text('''import com.programmesport.*
import com.programmesport.outing.*
fun main() {
 val tests=MeasuredTraceGeometryTest::class.java.declaredMethods.filter {it.isAnnotationPresent(portable.Test::class.java)}
 check(tests.size==3);tests.forEach {it.invoke(MeasuredTraceGeometryTest());println("OK "+it.name)}
 val samples=listOf(GpsSample(45.0,6.0,0,4.0,1000.0,SampleUse.ACCEPTED),GpsSample(45.001,6.0,1000,4.0,1001.0,SampleUse.STILL),GpsSample(46.0,6.0,2000,4.0,null,SampleUse.GAP),GpsSample(46.001,6.0,3000,4.0,null,SampleUse.ACCEPTED))
 val marks=listOf(OutingMark(OutingMarkKind.PAUSE,1500,2))
 check(HistoricalRecordedGpx.write(samples,marks)==RecordedGpx.write(samples,marks));println("OK export GPX identique octet pour octet à 9071f2d4 sur la contre-épreuve")
 println("3 méthodes + 1 comparaison historique réussies ; pas JUnit/Gradle/stockage/Android.")
}
''')
cp=':'.join(str(next(lib.glob(x))) for x in ['kotlin-stdlib-[0-9]*.jar','kotlinx-serialization-core-jvm-*.jar','kotlinx-serialization-json-jvm-*.jar'])
files=[out/f for f in ['RouteMath.kt','Routes.kt','Types.kt','HistoricalRecordedGpx.kt','Tests.kt','Main.kt']]+[r/'tools/health-backfill-v2/Assertions.kt']+[r/f'engine-core/src/main/kotlin/com/programmesport/outing/{n}.kt' for n in ['MeasuredTrace','RecordedGpx']]
with (out/'compile.txt').open('w') as log:subprocess.run([a.java,'-Xmx768m','-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',cp,'-d',str(out/'checks.jar')]+list(map(str,files)),stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+cp,'MainKt'],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
