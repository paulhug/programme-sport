#!/usr/bin/env python3
"""Contre-épreuve rouge/vert : même nouveau test, fichier moteur historique épinglé, restauration garantie."""
from pathlib import Path
import subprocess,xml.etree.ElementTree as ET,shutil
r=Path(__file__).resolve().parents[2]
p=r/'engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt'
baseline='fbb0964271eee36d2635c5d10d15c922283e2f64'
actual=p.read_bytes()
try:
    p.write_bytes(subprocess.check_output(['git','show',baseline+':'+str(p.relative_to(r))],cwd=r))
    print('Contre-épreuve : SessionOnDemand historique '+baseline+', nouveau test mobilité uniquement ; pas qualification du SHA historique entier.',flush=True)
    result=subprocess.run([str(r/'gradlew'),':engine-core:test','--tests','com.programmesport.MobilityAdmissibleBudgetTest.mobilityRefusalOffersABudgetThatTheSameEngineActuallyAccepts','--dependency-verification=strict','--no-daemon','--console=plain'],cwd=r)
    xml=r/'engine-core/build/test-results/test/TEST-com.programmesport.MobilityAdmissibleBudgetTest.xml'
    assert result.returncode != 0 and xml.exists(),'Le rouge historique attendu doit être une assertion réellement exécutée'
    suite=ET.parse(xml).getroot()
    assert suite.get('tests')=='1' and suite.get('failures')=='1' and suite.get('errors')=='0'
    fail=suite.find('.//failure');assert fail is not None and 'durée réellement annoncée' in fail.get('message','')
    out=r/'build/reports/codex-beta/mobilite-avant.xml';out.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(xml,out)
    print('Rouge historique démontré : la durée annoncée est encore refusée ; assertion intacte. Le test après correctif doit maintenant passer.',flush=True)
finally:
    p.write_bytes(actual)
    assert p.read_bytes()==actual
