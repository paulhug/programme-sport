# PHANTOM-02 — réception du lot produit sur hôte, réserve native

**Code consolidé testé : `d02e6d0b604280fdaf4d12211d86fc8a6d1bd083`. Run [39431832673](https://github.com/paulhug/programme-sport/actions/runs/39431832673), job118658546742 : succès terminal. 3 588 tests / 572 classes, zéro échec, erreur ou ignoré, dont 1 391 app-ui.** Compilation stricte principale, tests hôtes et sources instrumentées réussie. Ce checkpoint final est documentaire ; le dernier changement de code produit reste6fa5ab4b.

## Parcours effectivement raccordés

- Aujourd’hui ou Assistant → SessionSwitch canonique → proposition/explications → aperçu → départ revalidé → séance active → bilan/journal. Titres adaptés au type d’effort conservés dans le même plan ; anciennes séances neutres lorsque la précision manque. Une VMA n’hérite plus du nom générique « Course facile » dans la séance et le bilan.
- Allures : origine typée et date conservées avec la fenêtre prescrite, revalidation au départ si la référence change ; objectif HYROX nommé selon le choix du moteur et revérifié. Charge, convention, poids du corps et repos restent issus des prescriptions, y compris au bilan. Aucune mesure reconstruite.
- Refus/actions, bloc « À savoir » et confirmations ponctuelles : raccord canonique existant relu et contre-éprouvé, sans second moteur ni consentement réutilisé depuis le profil. Les capacités déjà acquises n’ont pas été recopiées.
- Quatre consignes matériel Claude corrigent kettlebell, haltères, arraché unilatéral et fente ; dessins/admissions inchangés.
- Outdoor → carte hors ligne : tracé prévu distinct du réalisé, disponibilité conditionnée aux pages vérifiées, couverture partielle et limites sans réseau lisibles, retour volontaire au tracé conservé après modification, annulation de suppression préservant le parcours. Aucune géométrie ni section inventée.

Fichiers/deltas détaillés dans les checkpoints67–69 ; scénarios de réception dans71/73/76. Les six décisions CV-SEANCE-1/2/3/4, CV-GUIDES-1, CV-OUTDOOR-15 sont actualisées au registre des72 décisions. Cette réception ne déclare pas les72 décisions achevées physiquement.

## Preuves exécutées, sans addition des campagnes répétées

Le reçu `78-RECU-GATE-CONSOLIDE.json` conserve les572 classes et les comptes du résumé XML terminal. L’artefact12273322720, SHA256 `5ff49b54117e9a2e3f98015e8a8d4e3ad5ac92b123ad165b402af31c1fc67099`, a été téléchargé et vérifié. Ses XML couvrent3517 cas/559 classes ; les71 cas/13 classes exercise-visual supplémentaires sont relevés dans le résumé XML du journal, le workflow n’incluant pas leur répertoire dans l’artefact. Cette différence a été détectée et documentée, pas remplacée par un comptage supposé.

Commandes réellement exécutées : workflow `.github/workflows/codex-beta-qualification.yml` au SHA d02e6d0b, mode `complete` : compilation hôte, contre-épreuve du moteur historique, ciblés moteurs/Experience et parcours Robolectric, transport/admissions, `:domain-model:test :content:test :engine-core:test :experience-2027:test :data-local:testDebugUnitTest`, puis `:app-ui:testDebugUnitTest`, enfin `:app-ui:compileDebugAndroidTestKotlin :data-local:compileDebugAndroidTestKotlin`. Vérification des dépendances stricte conservée. La contre-épreuve rouge sur le moteur historique a son verdict attendu ; elle n’est pas un échec du HEAD reçu.

Ciblés précédents :127/127 sur9a953512, puis130/130 sur261ae6d avec les trois golden. Ils ne s’ajoutent pas aux3588 du gate. Le golden conserve ses snapshots et toutes les différences métier ; aucune assertion métier ou annotation d’activation affaiblie.

En local :81 tests Python du banc exécutés au checkpoint77, contrôles assemblage/provenance/CI et diff verts. Pas de Gradle ou ART local : SDK/AVD/KVM absents et réseau shell restreint ; aucune nouvelle tentative d’installation bloquée.

## Natif : progrès réel, qualification complète refusée

SHA `9a953512a301120833c089cb32a1b076853a1c08`, run39427981217 : compilation stricte des fixtures et functional2/2 ; campagne beta bibliothèque32/33, plateforme10/10 plus lecteur après arrêt de processus1/1, functional2/2, Outdoor15 exécutions/14 méthodes réussies. Le lecteur bibliothèque après arrêt de processus n’a pas été exécuté après l’échec. Reçu `77-RECU-NATIF-74.json`. Les deux passages fonctionnels ne deviennent pas quatre méthodes différentes.

Échec restant : `NativeJournalRecoveryTest.sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation`, `SQLiteDatabaseLockedException`, opération encore inconnue. Le scénario, ActiveSessionRuntime et LocalStore sont identiques entre le socle2e9f824f et9a953512 (blobs respectifs d521e5f000b7d5fdbdd673977abb4886242c6d33,7419c1d71637d9deaaed105223ac1672bd07e101,4c4537d8a92147a72e18b20777351da801a655e0). Cela circonscrit l’enquête ; cela ne démontre ni une cause de banc ni l’absence d’un problème produit. Annulation sans attente avant réouverture : hypothèse à vérifier, pas deadlock déclaré.

Diagnostic publié séparément : **`e0702d9d939fd9c8e05fb6fb4f0646417741ed4a`**, checkpoint77. Phases et références de code filtrées, sans message/SQL/donnée ; assertions et délais inchangés ; cas seul puis classes précédentes. Aucun changement de production. **Ce nouveau Kotlin instrumenté n’est pas compilé/exécuté** : GitHub renvoie zéro run, check-suite et check-run pour ce SHA au relevé `78-DIAGNOSTIC-SANS-RUN.json`. Commit/parent/fichiers distants vérifiés. Cause du non-déclenchement inconnue, aucune annotation de facturation reçue, aucun commit factice ou ancien run relancé.

La recherche/recréation réussit aux deux passages natifs74 ; l’échec intermittent72 n’a toutefois pas de cause démontrée. Aucun résultat hôte n’est transféré à ART, Samsung officiel, poids IA réels ou Galaxy.

## Reprise courte et limites de livraison

1. Recevoir le diagnostic e0702d9d dans un environnement officiel KVM : commandes de `.github/workflows/codex-beta-native-qualification.yml`, compilation stricte des trois fixtures puis `python3 tools/native-durability/accelerated.py --campaign journal-order --output build/reports/codex-beta-native`. Oki peut qualifier ce SHA indépendamment via GitHub. Ne pas relancer toute la campagne beta ni traiter un passage isolé comme preuve de cause corrigée.
2. Lire les phases/piles filtrées ; corriger l’opération démontrée, puis contre-épreuve ciblée. Si non reproduit, conserver la réserve au lieu de multiplier les répétitions identiques.
3. Après réception native, poursuivre les écarts approuvés et la recette des parcours matériels quand autorisée. Mode avion réel, réseau/fournisseurs, GPS/GPU/SAF, voix, Samsung et Galaxy restent à recevoir. Le présent lot n’autorise ni gel ni APK utilisateur.

[Inventaire actualisé](../../../phantom/INVENTAIRE-ETENDU-20261020.md), [propositions F7–F11](../../../phantom/PROPOSITIONS-PHANTOM-02.md) : choix de séance réutilisables, notes de terrain, bilan Santé choisi, consignes parlées, voyage par journées. Valeur, réutilisation, limites et coût étudiés ; **aucune adoptée ou développée**. Claude reste directeur Experience ; aucun arbitrage nouveau attribué à son absence.

Prêt : lot fonctionnel reçu sur hôte et publié sur #112, sans fusion. À vérifier : diagnostic natif77 puis qualification indépendante/physique. Bloqué à cet instant : exécution Actions du diagnostic sans run associé. Aucune APK utilisateur, signature Preview, clé, Release, permission sensible ou fusion Samsung/main.
