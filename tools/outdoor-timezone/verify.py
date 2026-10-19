#!/usr/bin/env python3
"""Banc limité autonome : modèles extraits sans plugin, aucun build Android revendiqué."""
import argparse,subprocess
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--gradle-home',required=True);p.add_argument('--java',required=True);p.add_argument('--out',required=True);a=p.parse_args()
r=Path(__file__).resolve().parents[2];o=Path(a.out).resolve();o.mkdir(parents=True,exist_ok=True)
lib=Path(a.gradle_home)/'lib'
model=(r/'domain-model/src/main/kotlin/com/programmesport/Model.kt').read_text()
def take(start,end):return model[model.index(start):model.index(end,model.index(start))].replace('@Serializable','')
# SetResult et Step sont des types opaques inutilisés ici, sans simulation métier.
s='package com.programmesport\nclass SetResult(val id: String)\nclass Step\n'
s+=take('enum class Origin','@Serializable\nenum class LoadKind')
s+=model[model.index('data class Activity('):model.index('enum class ReviewState')]+ 'enum class ReviewState { VERIFIED, TO_REVIEW }\n'
s+=model[model.index('data class RawActivityObservation('):model.index('@Serializable\ndata class Observation(')].replace('@Serializable','')
s=s.replace('@Serializable','');(o/'Models.kt').write_text(s)
progress=(r/'experience-2027/src/main/kotlin/com/programmesport/experience/progress/ProgressUniverse.kt').read_text()
(o/'ActivityWhen.kt').write_text('package com.programmesport.experience.progress\nimport com.programmesport.*\nimport java.time.*\nimport java.time.format.*\nimport java.util.Locale\n'+progress[progress.index('object ActivityWhen {'):progress.index('\nobject ProgressUniverse')])
old=subprocess.check_output(['git','show','82461af4a587ba1b3bebe72b944c81dd36d7b124:engine-core/src/main/kotlin/com/programmesport/OutdoorJournal.kt'],cwd=r,text=True)
begin=old.index('    internal fun sourceFingerprint(');end=old.index('\n    /** A validated correction',begin)
method=old[begin:end].replace('meta:OutingMetadata,samples:List<GpsSample>,marks:List<OutingMark>','meta:String,samples:String,marks:String')
for name in ['meta','samples','marks']:method=method.replace('Codec.json.encodeToString('+name+')',name)
(o/'HistoricalFingerprint.kt').write_text('package com.programmesport\nimport java.security.MessageDigest\nobject HistoricalFingerprint {\n'+method+'\n}\n')
files=[o/'Models.kt',o/'ActivityWhen.kt',o/'HistoricalFingerprint.kt']+[r/x for x in ['engine-core/src/main/kotlin/com/programmesport/ActivityCivilTime.kt','engine-core/src/main/kotlin/com/programmesport/OutdoorSourceIdentity.kt','engine-core/src/main/kotlin/com/programmesport/ActivityFormCorrection.kt','engine-core/src/main/kotlin/com/programmesport/ActivityFusion.kt','engine-core/src/main/kotlin/com/programmesport/EncryptedBackup.kt','engine-core/src/main/kotlin/com/programmesport/InputLimits.kt','engine-core/src/test/kotlin/com/programmesport/ActivityCivilTimeChecks.kt','tools/outdoor-timezone/PortableChecks.kt']]
cp=':'.join(str(next(lib.glob(x))) for x in ['kotlin-stdlib-[0-9]*.jar','kotlinx-serialization-core-jvm-*.jar','kotlinx-serialization-json-jvm-*.jar'])
cmd=[a.java,'-cp',str(lib/'*'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',cp,'-d',str(o/'checks.jar')]+list(map(str,files))
with (o/'compile.txt').open('w') as log:subprocess.run(cmd,cwd=r,stdout=log,stderr=subprocess.STDOUT,check=True)
cmd=[a.java,'-cp',str(o/'checks.jar')+':'+cp,'com.programmesport.PortableChecksKt',str(r/'engine-core/src/test/resources/outdoor-timezone/legacy-fingerprint.json')]
result=subprocess.run(cmd,cwd=r,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
(o/'results.txt').write_text(result.stdout);print(result.stdout);result.check_returncode()
