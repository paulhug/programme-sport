#!/usr/bin/env python3
"""Banc autonome : vraies sources LongGpx/GpxImport et fonctions géométriques extraites ; pas Android/Gradle/sérialiseurs."""
from pathlib import Path
import argparse,subprocess
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);p.add_argument('--safety-only',action='store_true');p.add_argument('--long-source');a=p.parse_args()
r=Path(__file__).resolve().parents[2];out=Path(a.out);out.mkdir(parents=True,exist_ok=True);lib=Path(a.gradle_home)/'lib'
routes=(r/'domain-model/src/main/kotlin/com/programmesport/Routes.kt').read_text().replace('import kotlinx.serialization.Serializable','').replace('@Serializable','');(out/'Routes.kt').write_text(routes)
m=(r/'engine-core/src/main/kotlin/com/programmesport/RouteMath.kt').read_text()
# Copie textuelle des fonctions réelles seulement : aucun remplacement de calcul ou validation.
s='package com.programmesport\nimport kotlin.math.*\nimport java.math.BigDecimal\nobject RouteMath {\n'
s+=m[m.index('    const val EARTH_M'):m.index('    fun target(')]
s+=m[m.index('    fun valid('):m.index('    fun sampled(')]
s+=m[m.index('    fun ascent('):]
(out/'RouteMath.kt').write_text(s)
adapter='''package portable
@Target(AnnotationTarget.FUNCTION) @Retention(AnnotationRetention.RUNTIME) annotation class Test
object Assertions {
 fun assertTrue(v:Boolean) {check(v)}
 fun assertTrue(m:String,v:Boolean) {check(v){m}}
 fun assertFalse(v:Boolean) {check(!v)}
 fun assertFalse(m:String,v:Boolean) {check(!v){m}}
 fun assertNull(v:Any?) {check(v==null)}
 fun assertNotEquals(a:Any?,b:Any?) {check(a!=b)}
 fun assertEquals(a:Any?,b:Any?) {check(if(a is Number && b is Number) a.toDouble()==b.toDouble() else a==b){"Valeurs différentes"}}
 fun assertEquals(a:Double,b:Double,d:Double) {check(kotlin.math.abs(a-b)<=d)}
}
''';(out/'Assertions.kt').write_text(adapter)
names=['LongGpxReceptionSafetyTest'] if a.safety_only else ['LongGpxTest','LongGpxReceptionSafetyTest']
for name in names:
 t=(r/f'engine-core/src/test/kotlin/com/programmesport/{name}.kt').read_text().replace('org.junit.Assert','portable.Assertions').replace('org.junit.Test','portable.Test');(out/f'{name}.kt').write_text(t)
main='import com.programmesport.*\nfun main() { var failures=0; var count=0\n'
for name in names:main+=f'''{name}::class.java.declaredMethods.filter {{it.isAnnotationPresent(portable.Test::class.java)}}.forEach {{m -> count++; try {{m.invoke({name}());println("OK "+m.name)}} catch(t:Throwable) {{failures++;println("ECHEC "+m.name+" : "+(t.cause ?: t))}} }}\n'''
main+='println("Méthodes autonomes : $count ; échecs : $failures. Pas JUnit/Gradle/Android.");check(failures==0)\n}\n';(out/'Main.kt').write_text(main)
files=[out/'Routes.kt',out/'RouteMath.kt',out/'Assertions.kt',out/'Main.kt']+[out/f'{n}.kt' for n in names]+[Path(a.long_source) if n=='LongGpx' and a.long_source else r/f'engine-core/src/main/kotlin/com/programmesport/{n}.kt' for n in ['LongGpx','GpxImport']]
stdlib=next(lib.glob('kotlin-stdlib-[0-9]*.jar'))
with (out/'compile.txt').open('w') as log:subprocess.run([a.java,'-Xmx768m','-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',str(stdlib),'-d',str(out/'checks.jar')]+list(map(str,files)),stdout=log,stderr=subprocess.STDOUT,check=True)
result=subprocess.run([a.java,'-Xmx768m','-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True);(out/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
