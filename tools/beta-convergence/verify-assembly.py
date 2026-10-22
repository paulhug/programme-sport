#!/usr/bin/env python3
"""Contrôles d'assemblage vérifiables ; ni compilation ni tests fonctionnels Android."""
import hashlib,json,re,subprocess
from pathlib import Path
r=Path(__file__).resolve().parents[2]
def git(*args):return subprocess.check_output(['git',*args],cwd=r,text=True).strip()
base='8eab4968ee14b1dfc4b4ce64618a8166c06fe003'
code=git('rev-parse','HEAD')
changed=git('diff','--name-only',base,code).splitlines()
# Réception explicite #129 : chemins et blobs exacts, aucune ouverture générale du gel.
anatomy_received={'anatomy-v2/src/main/kotlin/com/programmesport/anatomy/ExerciseAnatomy.kt': 'f490595eeb9e665de977a5d9d023dfb911574128', 'anatomy-v2/src/test/kotlin/com/programmesport/anatomy/ExerciseAnatomyTest.kt': 'aba5887b9d8922ebf1041549f5bd26b7c73bbc8c', 'anatomy-v2/src/test/resources/anatomy-entries-except-swim-freestyle.txt': '415c5d218ebf9dc5906f606c8ea3e5c87ba6f083', 'anatomy-v2/src/test/resources/catalogue-discrepancies-v2.txt': 'de8520e31393449a993be95599f4afaaf0a59719'}
for p,blob in anatomy_received.items():
 if p in changed: assert git('hash-object',p)==blob,'Delta anatomique non reçu : '+p
assert not git('ls-files','-u'),'Conflit non résolu'
for p in changed:
 # Le mandat du jalon 28 autorise une qualification CI interne, sans build APK.
 # Aucun autre workflow ni permission du produit n'est ouvert par cette exception.
 assert not p.startswith(('editorial-2027/','content/src/')),p
 if p.startswith('.github/'): assert p in {'.github/workflows/codex-beta-qualification.yml','.github/workflows/codex-beta-native-qualification.yml'},p
 if p.startswith('anatomy-v2/'): assert p in anatomy_received,p
 assert not p.endswith(('gradle.lockfile','build.gradle.kts','verification-metadata.xml','AndroidManifest.xml')),p
for p in ['engine-core/src/main/kotlin/com/programmesport/EncryptedBackup.kt','engine-core/src/main/kotlin/com/programmesport/ActivityFormCorrection.kt','data-local/src/androidTest/kotlin/com/programmesport/NativeSportJournalTest.kt','content/src/main/resources/base-fr.json','content/src/main/resources/base-fr.sha256']:
 assert git('rev-parse',base+':'+p)==git('hash-object',p),'Contrat protégé modifié : '+p
# #122 autorise seulement le blob reçu : unité de libellé corrigée, politique Léger/Cooper identique.
zones='engine-core/src/main/kotlin/com/programmesport/RunTrainingZones.kt'
assert git('hash-object',zones) in {git('rev-parse',base+':'+zones),'9c30337afdad912be627b9f045304ad333f941c9'},'RunTrainingZones hors correction #122 reçue'
pack=r/'content/src/main/resources/base-fr.json';expected=(r/'content/src/main/resources/base-fr.sha256').read_text().strip().split()[0]
assert hashlib.sha256(pack.read_bytes()).hexdigest()==expected,'Empreinte du catalogue'
manifest=json.loads((r/'docs/evidence/codex/beta-convergence-20261019/provenance.json').read_text())
for source in manifest['receptions']:
 for entry in source['fichiers']:
  assert git('hash-object',entry['path'])==entry['blob_recu'],entry['path']
for entry in manifest['premiere_evaluation_preservee']:
 assert git('hash-object',entry['path'])==entry['blob'],entry['path']
 if 'fragment_preserve' in entry:
  f=entry['fragment_preserve'];text=(r/entry['path']).read_text()
  fragment=text.split(f['marker'],1)[0] if f['side']=='prefix' else f['marker']+text.split(f['marker'],1)[1]
  assert hashlib.sha256(fragment.encode()).hexdigest()==f['sha256'],'Prise de repères modifiée : '+entry['path']
 for f in entry.get('fragments_preserves',[]):
  fragment=(r/entry['path']).read_text().split(f['start'],1)[1].split(f['end'],1)[0]
  assert hashlib.sha256(fragment.encode()).hexdigest()==f['sha256'],'Prise de repères modifiée : '+entry['path']
# Gel des assets/admissions et des signatures relues : seul le moteur technique manquant est reçu.
for frozen in ('exercise-visual-2027/src/main/resources', 'exercise-visual-2027/src/test/resources'):
 assert git('rev-parse','fbb0964271eee36d2635c5d10d15c922283e2f64:'+frozen)==git('rev-parse','HEAD:'+frozen),'Gel graphique modifié : '+frozen
registry=json.loads((r/'docs/contracts/CONVERGENCE-BETA-COUVERTURE-20261019.json').read_text())['decisions']
ids=re.findall(r'^#### (CV-[A-Z]+-\d+) ·', (r/'docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md').read_text(),re.M)
assert len(registry)==72 and len(set(ids))==72 and set(ids)=={x['id'] for x in registry}
for x in registry:
 assert not x['pret_recette_physique']
 for f in x['fichiers']+x['tests_de_reception']:assert (r/f).is_file(),f
# Contrôle limité : aucune annotation de désactivation ajoutée dans les tests du delta.
diff=git('diff','--unified=0',base,code,'--','app-ui/src/test','engine-core/src/test','experience-2027/src/test','anatomy-v2/src/test')
assert not any(re.search(r'@(Ignore|Disabled)\b',line) for line in diff.splitlines() if line.startswith('+') and not line.startswith('+++'))
print('Assemblage : conflits absents ; catalogue et empreinte cohérents ; contrats protégés vérifiés (deltas #122/#129 épinglés) ; provenance des réceptions vérifiée ; 72 décisions et références présentes ; aucune annotation de désactivation ajoutée.')
print('Périmètre : contrôles statiques Git/fichiers ; aucun build Gradle ni test Android/JUnit exécuté par ce script.')
