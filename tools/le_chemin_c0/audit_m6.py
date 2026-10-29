"""Reproducible technical observations, deliberately outside the qualification registry."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/evidence/c1-m6-reception-20261029'
CORE='engine-core/src/test/kotlin/com/programmesport/'
CALC=ROOT/'tools/assistant-bench/corpus/chemin-c1/seal_calc.py'
spec=importlib.util.spec_from_file_location('m6_contract_calculator',CALC)
S=importlib.util.module_from_spec(spec);spec.loader.exec_module(S)

# file, exact test name, protocols actually used, observed behavior, evidence limit
PROOFS={
 'legacy.running_programs':[
  ('RunningProgramsTest','EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult',
   ['run_5k','run_10k','run_15k','run_21k','run_30k','run_42k','cooper_720','leger_20m'],
   'Huit protocoles, référence standardisée propre au résultat, plan spécifique valide ; cible future ne change pas la dose ; contexte libre refusé.',
   'Fixture BenchmarkCourse measured=true/flat=true. Pas de comparaison expérimentale de population, terrain réel ou efficacité physiologique.'),
  ('RunningProgramsTest','DistancesHaveDistinctDosesAndLucLegerUsesMeasuredFortyMetreRepeatsWithoutAFalseScore',
   ['run_5k','run_21k','run_42k','leger_20m'],
   'Doses distinctes par distance ; navettes restent une métrique séparée.',
   'Ne démontre pas un transfert entre protocoles ; aucune performance de personne mesurée.'),
 ],
 'legacy.run_on_demand':[
  ('RunSessionsOnDemandTest','tempo and short intervals are genuinely different with a valid reference',
   ['leger_20m'],
   'Tempo et intervalles ont des structures et allures distinctes à partir du Luc Léger standardisé.',
   'Le goal mentionne 5 km mais la référence exécutée est leger_20m, hors protocol_ids du périmètre flat_running_performance.'),
  ('RunSessionsOnDemandTest','intervals without reference are refused with the real calibration path',[],
   'Absence de référence : pas de plan ; voie de calibration explicite.',
   'Un refus ne constitue pas une préparation qualifiée sur distance mesurée.'),
  ('RunSessionsOnDemandTest','typed run session writes nothing and creates no goal nor performance',['leger_20m'],
   'Proposition typée pure ; aucun objectif, réalisé, décision ou séance ajouté à Input.',
   'Preuve de non-écriture, pas de protocole de performance sur course plate.'),
 ],
 'legacy.grip_programs':[
  ('SportConsolidationTest','gripDoseComesFromAValidTestAndRejectsAMismatchedAttempt',['hang_max'],
   'Résultat standardisé 44 s → série 22 s ; tentative discordante refusée ; raccord Coach vérifié.',
   'Prise, barre, population et comparabilité physique ne sont pas variées.'),
  ('M6ExistingSolversEvidenceTest','gripUsesLatestEligibleProtocolAndRefusesStaleOrWrongProtocolWithoutChangingInput',['hang_max'],
   'Référence récente 44 s retenue plutôt que l’ancienne 88 s et qu’une référence plus récente au mauvais protocole ; poids du corps sans kg ; limite 28 jours refusée ; Input intact.',
   'Une seule configuration synthétique de prise/barre et de population ; nouveau fichier non déclaré dans qualification_test_paths.'),
 ],
 'legacy.hyrox_programs':[
  ('HyroxProgramsTest','seance hybride valide - alternance course et stations, allures explicites, blocs completes',[],
   'Plan non nul, valide, blocs complets ; course et stations alternées, allures explicites et RIR facile.',
   'Référence = Activity synthétique ; aucun protocole de transition qualifié ni format de compétition officiel.'),
  ('HyroxProgramsTest','red flag ou restriction de course - blocage, aucune seance dangereuse',[],
   'Signal d’alerte et no_run bloquent la séance.',
   'Garde déterministe, pas une preuve de progression ou d’efficacité des transitions.'),
 ],
 'legacy.brick_programs':[
  ('SportReceptionLoopTest','etape10 - triathlon phases et transitions coherentes avec le journal',[],
   'Les exercices et allures sont contrôlés uniquement si tri.plan existe.',
   'INSUFFISANTE seule : if (tri.plan != null) rend la preuve vacueuse si le plan est absent.'),
  ('M6ExistingSolversEvidenceTest','triathlonBuildIsNonVacuousOrderedAndDoesNotInventTransitionTimes',[],
   'Plan/session obligatoirement non nuls ; swim→bike→run, transitions adjacentes sans temps inventé ; métriques disciplinaires conservées.',
   'Préparation personnelle synthétique seulement ; aucun protocole ni population qualifiés ; nouveau fichier non déclaré dans qualification_test_paths.'),
  ('M6ExistingSolversEvidenceTest','swimrunKeepsRepeatedPhasesDistinctAndUnknownCompositionIsRefused',[],
   'Swimrun non nul avec quatre phases distinctes, trois transitions ; discipline inconnue refusée.',
   'Ne démontre ni performance de transition, ni compétition, ni protocole qualifié ; nouveau fichier non déclaré dans qualification_test_paths.'),
 ],
}
CONDITIONS={
 'legacy.running_programs':'Course ; BenchmarkCourse measured=true et flat=true dans le helper ; contexte standardized ; référence récente et version du protocole ; allure facile déclarée.',
 'legacy.run_on_demand':'Course à la demande ; allure facile déclarée ; matériel confirmé ; référence Luc Léger standardisée dans les tests avec référence, absence explicite dans le refus.',
 'legacy.grip_programs':'Suspension au poids du corps ; barre confirmée ; résultat standardisé hang_max 44 s. Les variations effectivement exercées par chaque test sont précisées dans behavior_exercised_fr.',
 'legacy.hyrox_programs':'Enchaînement personnel ; allure facile déclarée ; activité synthétique récente course/station ; signal d’alerte et restriction no_run dans le test de refus.',
 'legacy.brick_programs':'Journal synthétique avec objectif actif et allure facile ; triathlon et swimrun ; matériel confirmé dans les nouveaux tests ; aucune référence de vitesse natation/vélo.',
}

def sha(data):return hashlib.sha256(data).hexdigest()

def test_segment(path,name):
    text=(ROOT/path).read_text();matches=list(S._TEST_FUN.finditer(text))
    pos=next(i for i,m in enumerate(matches) if (m[1] or m[2])==name)
    body=text[matches[pos].start():matches[pos+1].start() if pos+1<len(matches) else len(text)]
    assert sha(body.encode())==S._test_body_digest(str(ROOT),path,name)
    return body

def outputs():
    audit=json.loads((ROOT/'proposals/le-chemin/c0-v1/qualification-audit.proposal.json').read_text())
    registry=json.loads((ROOT/'proposals/le-chemin/c0-v1/solver-registry.proposal.json').read_text())
    scopes={s['id']:s for s in json.loads((ROOT/'proposals/le-chemin/c0-v1/scopes.proposal.json').read_text())['scopes']}
    assert not audit['technical_qualifications']
    rows=[];bodies=['# M6 — segments nommés inspectés','',
      'Empreinte body_sha256 selon le contrat C0/C1 existant : segment depuis @Test jusqu’au @Test suivant (ou fin du fichier). Il peut inclure des helpers ; file_sha256 fixe aussi le contexte. Aucun segment ne devient une admission dans technical_qualifications.','']
    for down in audit['downgrades']:
        solver=next(s for s in registry['solvers'] if s['id']==down['solver_id'])
        scope=scopes[down['scope_id']];proofs=[]
        for cls,name,protocols,behavior,limit in PROOFS[solver['id']]:
            path=CORE+cls+'.kt';body=test_segment(path,name)
            proof={'class_name':'com.programmesport.'+cls,'name':name,'path':path,
                'file_sha256':sha((ROOT/path).read_bytes()),'body_sha256':sha(body.encode()),
                'protocol_ids_exercised':protocols,'protocol_ids_in_proposed_scope':sorted(set(protocols)&set(scope['protocol_ids'])),
                'declared_in_solver_test_paths':path in solver['qualification_test_paths'],
                'conditions_covered_fr':CONDITIONS[solver['id']],
                'behavior_exercised_fr':behavior,'conditions_not_covered_fr':limit,
                'technical_verdict':'INSUFFISANTE' if limit.startswith('INSUFFISANTE') else 'TECHNIQUEMENT_RECEVABLE_POUR_COMPORTEMENT_DE_CODE'}
            proofs.append(proof)
            bodies += ['## '+cls+'.'+name,'',f'`{path}` · SHA-256 `{proof["body_sha256"]}`','', '```kotlin',body.rstrip(),'```','']
        row={**{k:down[k] for k in ('solver_id','capacity_id','facets','scope_id')},
            'scope_definition_fr':scope['definition_fr'],'scope_conditions':scope['conditions'],
            'scope_protocol_ids':scope['protocol_ids'],'scope_status':scope['status'],
            'support_status':'PROXY','technical_evidence':proofs,
            'proposed_scope_verdict':'INSUFFISANTE' if solver['id']=='legacy.run_on_demand' else 'PARTIELLE',
            'additional_discriminating_test_fr':{
              'legacy.running_programs':'Étendre les conditions seulement après définition précise de la portée ; les deux tests nommés existants sont déjà discriminants pour les protocoles exécutés.',
              'legacy.run_on_demand':'Réexaminer d’abord le rattachement au périmètre temps sur distance ; ne pas changer les prescriptions pour fabriquer cette preuve.',
              'legacy.grip_programs':'Ajout reçu : limite 28 jours, mauvais protocole et poids du corps. Comparabilité de prise/barre à définir avant une preuve plus large.',
              'legacy.hyrox_programs':'Un futur protocole de transition et ses conditions sont nécessaires ; les tests de plan valide ne le remplacent pas.',
              'legacy.brick_programs':'Deux tests non vacueux ajoutés ; un protocole mesurable reste manquant, sans durée de transition inventée.',
            }[solver['id']],
            'qualification_registry_updated':False,'claude_approval':'NONE',
            'remaining_gap_fr':{
             'legacy.running_programs':'Preuve logicielle concrète sur protocoles identifiés ; portée de population/conditions et approbation M4 restent ouvertes. Les protocoles Cooper/Léger restent hors de ce périmètre.',
             'legacy.run_on_demand':'Référence testée Luc Léger, pas temps sur distance : décider du périmètre adapté avant de chercher un test discriminant supplémentaire sur une distance que ce test ne démontre pas.',
             'legacy.grip_programs':'Comparabilité de prise/barre et population non couvertes ; nouveau test à déclarer si retenu ultérieurement, sans admission implicite.',
             'legacy.hyrox_programs':'Aucun protocole de transition qualifié dans ce périmètre ; les gardes et un plan valide ne mesurent pas une préparation officielle.',
             'legacy.brick_programs':'Ancien test conditionnel insuffisant ; nouveaux tests non vacueux reçus, mais protocole et conditions du périmètre restent à définir/approuver.',
            }[solver['id']]}
        rows.append(row)
    doc={'status':'CANDIDAT NON APPROUVE','kind':'M6-TECHNICAL-OBSERVATIONS-NOT-QUALIFICATION-REGISTRY',
        'baseline_sha':'113079b5ad381051a399ffa9f5827168daf31aef','support_count':len(rows),
        'technical_qualifications_added':0,'support_promotions':0,'scope_approvals':0,'rows':rows}
    md=['# Audit technique M6 — cinq soutiens restent PROXY','',
        'CANDIDAT NON APPROUVÉ. Preuve de code ≠ qualification du périmètre ≠ approbation de Claude. Aucun registre de qualification n’est modifié.','',
        '| Solveur / capacité / facettes | Périmètre / protocoles | Tests nommés et empreintes | Portée et lacunes |', '|---|---|---|---|']
    for r in rows:
        names='<br>'.join(p['class_name'].rsplit('.',1)[-1]+'.'+p['name']+'<br>SHA-256 `'+p['body_sha256']+'`' for p in r['technical_evidence'])
        md.append('| '+r['solver_id']+'<br>'+r['capacity_id']+' '+json.dumps(r['facets'])+' | '+r['scope_id']+'<br>'+(', '.join(r['scope_protocol_ids']) or 'Aucun protocole qualifié')+' | '+names+' | **'+r['proposed_scope_verdict']+'** : '+r['remaining_gap_fr']+' |')
    md += ['', 'Les JSON donnent chemins exacts, comportements, conditions couvertes et non couvertes, protocoles réellement utilisés et verdict par test. Les segments inspectés sont dans M6-TEST-BODIES.md. Les hypothèses de population/terrain/charge inconnues ne deviennent pas des permissions.','']
    return {'M6-AUDIT.json':json.dumps(doc,ensure_ascii=False,indent=2)+'\n','M6-AUDIT.md':'\n'.join(md),'M6-TEST-BODIES.md':'\n'.join(bodies)}

def main():
    p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');p.add_argument('--check',action='store_true');a=p.parse_args()
    for name,text in outputs().items():
        path=OUT/name
        if a.write:path.parent.mkdir(parents=True,exist_ok=True);path.write_text(text)
        if a.check:assert path.read_text()==text,'Stale M6 observations: '+name
    print(json.dumps({'supports':5,'proofs':sum(map(len,PROOFS.values())),'promotions':0,'status':'CANDIDAT NON APPROUVE'}))

if __name__=='__main__':main()
