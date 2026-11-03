# Vérifier l'embarquement de KeyInfo v2

Après l'admission complète de la paire privée et avant de demander son observation KeyInfo, exécuter `tools/native-durability/verify-d20-keystore-v2-artifact.py` avec :

- `--manifest` : manifeste des deux APK réellement préservés ;
- `--source` : SHA40 attendu du checkout figé ;
- `--repository` : checkout contenant le harnais D20 reçu ;
- `--output` : nouveau dossier de preuves extérieur au dossier de la paire.

Le contrôle relit empreintes, certificat historique, manifestes, profils D20/Samsung et estampilles source app/test. Il exige ensuite les définitions DEX uniques du test et de sa politique v2, la méthode JUnit annotée, l'appel exact de la garde D20 et les champs du reçu dont `details`. Des chaînes mentionnant les classes ne sont pas des définitions.

Le reçu `keyinfo_v2_packaged=true` autorise seulement à annoncer que la méthode est embarquée. `physical_observation_acquired=false`, `installation_performed=false` et `device_tests_executed=0` restent explicites. Ce contrôle complète l'admission de paire et de mise à niveau ; il ne la remplace pas.

La paire source16 réelle refuse, car les quatre définitions sont absentes. Ses APK sont inchangés ; reçu conservé dans `docs/evidence/keyinfo-v2-artifact-20261103/source16-refusal.json`. Les vingt cas du parseur sont synthétiques et ne constituent pas un succès d'APK ultérieur. Leur relocalisation dans le dépôt conserve les contrôles et utilise le vrai module d'admission voisin.

Après réussite sur les vrais octets d'une nouvelle paire, transmettre la méthode et les arguments de [l'observation en lecture seule](D20-KEYSTORE-SECURITY-OBSERVATION.md). Un succès JUnit de cette observation ne suffit pas à qualifier toutes les clés comme matérielles ; conserver les niveaux et leurs détails exacts.
