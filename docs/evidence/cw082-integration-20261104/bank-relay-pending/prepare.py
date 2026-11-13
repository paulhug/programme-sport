from pathlib import Path
import json,hashlib
r=Path('/tmp/cw080-map-only-relay'); old=Path('/workspace/reception-guard/docs/evidence/cw080-20261104/bank-relay-83415')
p=json.loads((old/'invocations.json').read_text());p.update(status='PENDING_ROOT_QUALIFICATION_NOT_GO',newSource='PENDING',newTree='PENDING',preparedFromHead='6ba1387b17f7b9b6ee4d760cf10dad8eef8f64c1',physicalGroups=1,instrumentationTargets=2,qualificationState='Pending exact future source/tree, root qualification and explicit GO; fixture correction13aa760 is not a physical performance result')
p['instructions']=p['instructions'][:2]
for row in p['instructions']:
 row['arguments']['nativeSourceSha']='PENDING'
 row['preparedFileSha256']='PENDING_EXACT_QUALIFIED_SOURCE'
p['excluded']+=['chapters-c18 (PASS acquired83415; no replay)'];p['installedBaseline']={'source':'83415aad58f67e2031fcca7975827b9fa2c6917f','appBytes':197303094,'appSha256':'8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c','testBytes':4530001,'testSha256':'7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed','certificate':'dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd','provenance':'https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724'}
(r/'invocations.json').write_text(json.dumps(p,indent=2)+'\n')
s=(old/'collect-two-groups.ps1').read_text();s=s.replace('# Draft helper for the already authorized Test Local bench. Never installs/signs/clears.','# Pending map-only recipe for the Test Local bench. Never installs/signs/clears.');start=s.index("        elseif ($value -like 'UNIQUE_RUN_*");end=s.index("        $arguments +=",start);s=s[:start]+s[end:];s=s.replace('TWO-GROUPS-DRAFT.md','RELAY.md').replace('independent next cases remain collectable','independent reader remains collectable when the baseline is valid');(r/'collect-map-only.ps1').write_text(s)
