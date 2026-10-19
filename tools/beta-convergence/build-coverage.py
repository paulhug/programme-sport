#!/usr/bin/env python3
"""Registre contrôlable : 72 décisions exactes, références locales réelles, aucune qualification implicite."""
import json,re
from pathlib import Path
r=Path(__file__).resolve().parents[2];data=r/'tools/beta-convergence/coverage-input.tsv'
s=(r/'docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md').read_text()
heads=dict((m.group(1),(m.group(2),m.group(3))) for m in re.finditer(r'^#### (CV-[A-Z]+-\d+) · (P\d) · (.+)$',s,re.M))
files=list(r.glob('*/src/**/*.kt'))
def resolve(names):
 result=[]
 for name in names.split():
  found=[p for p in files if p.name==name]
  if len(found)!=1:raise ValueError(f'{name}: {len(found)} références')
  result.append(str(found[0].relative_to(r)))
 return result
records=[]
for line in data.read_text().splitlines():
 short,sources,tests,status,blocker=line.split('|');key='CV-'+short
 pri,title=heads[key];group=short.split('-')[0]
 rec=dict(id=key,priorite=pri,fonctionnalite=title,decision_source_sha='06429c102fd6bdb6b5a6006a5b8e03494275b7ee',
  laboratoire='Décision Experience ; moteurs existants du socle, capacités nouvelles signalées séparément',
  port_android=status,moteur_android='sans objet (présentation/contenu)' if group in ['GUIDES','COMMUN'] else 'socle présent ; capacité CV à qualifier' if status=='raccordé-à-qualifier' else 'socle présent ; raccord CV incomplet',
  parcours_ecran_journal='raccord réel présent, non qualifié sur cet assemblage' if status=='raccordé-à-qualifier' else 'parcours existant partiel ; décision complète non reçue',
  compilation='non vérifiée pour le HEAD commun',tests_jvm='non exécutés via Gradle pour le HEAD commun',tests_robolectric='non exécutés pour le HEAD commun',tests_instrumentes='non exécutés pour le HEAD commun',
  pret_recette_physique=False,blocage_ou_prochaine_action=blocker,fichiers=resolve(sources),tests_de_reception=resolve(tests))
 if short in ['SEANCE-1','SEANCE-2','SEANCE-3','SEANCE-6']:rec['composant_source_sha']='f8e3f1aa61be7fd304900bcd4772c154606a66ed'
 if short.startswith('SANTE-') and int(short.split('-')[1])<=3:rec['contre_epreuves_locales']='34 Kotlin autonomes (sante/), pas JUnit/Android'
 if short=='JOURNAL-3':rec['contre_epreuves_locales']='43 Kotlin autonomes (outdoor/), restauration complète non exécutée'
 if short=='COMMUN-4':rec['contre_epreuves_locales']='2 méthodes Claude via adaptateur autonome + 4 contrôles purs, pas JUnit/Android'
 if group=='TESTS':rec['preuve_donneur']='Oki 7bdf63735a20fc6a406766b03f0d8549d5effe4e, reçu publié 614da4bd ; pas qualification du HEAD commun'
 records.append(rec)
assert len(heads)==72 and len(records)==72
assert set(heads)=={x['id'] for x in records}
out=r/'docs/contracts/CONVERGENCE-BETA-COUVERTURE-20261019.json'
out.write_text(json.dumps(dict(source_decisions='docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md',statut='checkpoint de réception, pas verdict de bêta',base_avant_cycle='57461b2c2de6181fe8929615a37bb8034aafee0d',sha_courant='commit portant ce registre, voir PR #112',decisions=records),ensure_ascii=False,indent=2)+'\n')
lines=['# Couverture de convergence Android — 72 décisions CV','',
'Contrat Claude figé à `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`. Ce registre conserve les **72 décisions**, sans sélectionner une bêta minimale. Le [JSON détaillé](CONVERGENCE-BETA-COUVERTURE-20261019.json) porte pour chaque décision les niveaux laboratoire/moteur/parcours/compilation/JVM/Robolectric/instrumenté/physique, les fichiers et les tests. Le SHA contrôlé est celui du commit portant ce registre, publié dans la PR de convergence.','',
'**Compilation Gradle stricte des jalons 73eb57b611aee1824607df29291fb35912dab9fb et 6a7994da1dc42ec4eac0ba2610212182fd4dee96 réussie en CI. Sur 6a7994da : 29 tests réussis, un défaut de fixture (tombe absente) corrigé ensuite ; aucune exécution Robolectric dans ce run. Les nouveaux HEAD et raccords ne sont pas qualifiés par ce résultat. Aucune fonctionnalité déclarée prête pour recette physique.** Les succès des donneurs Oki restent associés à leurs SHA. « Raccordé à qualifier » signifie un vrai chemin de code existant, jamais une validation acquise. Pour les lignes partielles, les tests référencés sont des contre-épreuves existantes à compléter/exécuter, pas une couverture CV revendiquée. Les résultats autonomes et commandes sont dans `docs/evidence/codex/beta-convergence-20261019/`.','',
'| Décision | Fonctionnalité | Port Android | Point de code réel | Réception / blocage |','|---|---|---|---|---|']
for x in records:
 link='['+Path(x['fichiers'][0]).name+'](../../'+x['fichiers'][0]+')'
 lines.append('| '+x['id']+' | '+x['fonctionnalite'].replace('|','/')+' | '+x['port_android']+' | '+link+' | '+x['blocage_ou_prochaine_action'].replace('|','/')+' |')
lines+=['','Le gel des illustrations est conservé : aucun dessin, retouche, ressource ni admission n’est modifié. Les contrats qui annoncent encore une livraison Claude non terminée ne sont pas interprétés comme du code reçu. Les ports Planning, Grokmistral et Grok sont suivis séparément dans `docs/contracts/CONVERGENCE-BETA-RECEPTIONS-20261019.md`.']
(r/'docs/contracts/CONVERGENCE-BETA-COUVERTURE-20261019.md').write_text('\n'.join(lines)+'\n')
print(f'Couverture : {len(records)}/72 décisions uniques, {sum(len(x["fichiers"])+len(x["tests_de_reception"]) for x in records)} références de fichiers vérifiées, aucun prêt-physique implicite')
