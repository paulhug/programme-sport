# Checkpoint61 — jalon fonctionnel publié, qualification finale bloquée avant runner

Branche exclusive `codex/beta-convergence-20261019`, PR112. **Code à qualifier :3a9860ad36bb3cd3c13cee079b6c5b665a0cb58f** (checkpoint60). Ce checkpoint61 publie seulement le reçu d'environnement et la passation ; aucune nouvelle fonctionnalité, source Kotlin, CI, permission, dépendance ou signature modifiée. Le SHA du commit documentaire portant ce checkpoint est indiqué dans la PR.

## Capacités réellement produites dans ce cycle

- **Santé CV-SANTE-5** : source/producteur/familles des lectures confirmées, périodes non relues et inconnues, bons canaux de rattrapage sans démarrage implicite, réception durable après retour. Fichiers/tests aux checkpoints41 et registre72.
- **Outdoor CV-OUTDOOR-1/2/5/6/14** : départ volontaire depuis carte/panneau réduit, type déclaré, suivi distinct de l'enregistrement, page et commandes fixes, bilan conservé ; faits géographiques et durées inconnues honnêtes ; étapes Claude branchées au roadbook existant, ajout en pause sur position fraîche et annulation conditionnelle. Checkpoints42/44/46.
- **Journal/navigation CV-JOURNAL-5 et P2** : fiche canonique reliée à Main, trace et retours, sources/révisions/tombstones, correction séparée relisant la dernière tête, retrait confirmé ; consulter une ancienne sortie ne remplace pas la sortie ouverte. Checkpoints44/49/50.
- **Prescriptions/Assistant** : conventions des charges sans montant, poids du corps et inconnues conservés ; matériel inconnu et provenance d'allure absente explicites ; SessionSwitch et moteur canoniques réutilisés. Checkpoint45. Aucun nouveau moteur, GPS, journal ou dessin.

Ces parcours sont dans les écrans Android existants, pas uniquement des classes laboratoire. Le registre `docs/contracts/CONVERGENCE-BETA-COUVERTURE-20261019.json` conserve les72décisions, leurs chemins et classes nommées de réception. Les associations de tests parCV ne sont pas additives et ne constituent pas une recette physique. Les autres décisions partielles ne sont pas silencieusement déclarées closes.

## Preuves réellement obtenues

| Arbre exécuté | Résultat et preuve durable |
|---|---|
| a2d7c3f78a8c61669f3cefd92be4200eea9500f9 | Hôte3564cas/565classes verts, zéroignoré, run39343883416, `53-RESULTAT-HOTE.json`. |
| bcc5fcc1f2a2f7635be5a2567fcc7994802e52ad | Nouveau gate hôte complet **3564cas/565classes verts**,1375app-ui, aucune erreur/ignoré ; compilation publique stricte et sources instrumentées app-ui/data-local vertes. Run39351668259, `57-RESULTAT-HOTE.json`. Le BUILD FAILED historique mobilité est volontairement attendu avant restauration, pas un échec du gate. |
| 85ca8d20d51d155646e1a5dc8f75352eba0eb765 | Native **62exécutions terminales,61réussies/1méthode en échec**, zéroignoré. Bibliothèque33+lecteur, plateforme10+lecteur, Outdoor15 et recherche native passent. Séance échoue àActivityScenario.recreate. Run39355837464, `59-RESULTAT-NATIF.json`. Les deux événements d'échec JUnit corps/nettoyage de la même méthode ne sont pas deux méthodes distinctes. Writers interrompus distingués des tests terminaux. |
| 3a9860ad36bb3cd3c13cee079b6c5b665a0cb58f | **Aucune compilation ni test exécuté en CI : refus avant runner**, jobsdécrits ci-dessous. Correctif du banc à qualifier.78tests Python et contrôles statiques exécutés localement avant publication, pas78Android. |

L'émulateur est API34officiel, KVM et GPUlogiciel ; aucune validation Galaxy/TEE/GPUphysique/GPSréel ou inférence avec poids Gemma. Aucune équivalence automatique entre SHA. Les identités statiques des sources sont dans `59-EMPREINTES-DU-CODE.json` ; elles ne déplacent pas les résultats d'un run.

## Deux défauts de banc traités, sans faux correctif produit

1. **Précision de géométrie interrogée** : SDKMapLibre sur grille8192 ; ancien seuil1e-7peut rejeter un marqueur rendu à4,4cm de l'original. **Observation native85 :hit=true/exact=false/25cm=true** ; contre-épreuve rejetant33cm passe. Le test conserve pixel, caméra et contrôleur exacts, cycle de vie et bornes, tolérance limitée à la géométrie tuilée de cette fixture. Source produit GPS/caméra inchangée. Preuves57/59.
2. **Recréation après notification** : ActivityScenario filtre sur l'Intent initial, devenu incompatible après le vraiMainActivity.setIntent(OPEN_SESSION). Correction60 de l'observateur du banc, sans réécrire l'Intent réel ni modifierMainActivity ; vérifications avant livraison, après livraison et deux recréations ; pause/reprise,9répétitions et journal unique conservés. Analyse source démontrée, **exécution du correctif encore bloquée**, pas de deadlock de production affirmé.

L'omission de construction de l'APK bibliothèque dans le retour àbeta a été corrigée59 et vérifiée en85 : les troisAPK ont été construits, contrôlés et les33tests ont réellement passé. Le garde-fou d'entrée empêche de reproduire cette recette incomplète. Ce défaut d'orchestration n'est pas présenté comme un bugSQLite/chiffrement. L'ancien run58 annulé avant ART est consigné dans `58-RESULTAT-INTERRUPTION.json`.

## Blocage extérieur précis et arrêt des répétitions

Au code3a9860ad, les deux jobs se terminent en échec en deuxsecondes, **runner_id=0, runner_name vide, steps=[]** :

- Hôte : run39360990280 /job118426878711.
- Natif : run39360990342 /job118426878787.

Reçu `60-RESULTAT-REFUS-RUNNER.json`. Les deux lectures des journaux terminaux retournent404BlobNotFound ; aucune commande Gradle, Python ou instrumentation n'a pu démarrer. Le fait démontré est l'absence de runner ; **quota, état de compte ou service ne sont pas confirmés**. Les annotations détaillées ne sont pas exposées par les endpoints autorisés du connecteur ; consulter les pages des jobs dans GitHub pour la cause administrative exacte. Aucune erreur Kotlin déduite de ces refus, aucune relance répétée.

Après redémarrage, l'environnement local conserve les fichiers mais reste sansSDK/adb/KVM, avecJava seul et politique réseau effectivement limitée àcorretto.aws. Aucune nouvelle tentative d'installation, contournement du proxy, version ou checksum modifié. Le skill cloud-environment-runtime a servi uniquement à constater ces capacités.

## Passation concrète à Oki1 / environnement Android disponible

Ne pas répéter les anciennes campagnes pour les attribuer au nouveau code. **Prendre le SHA3a9860ad36bb3cd3c13cee079b6c5b665a0cb58f**, ou le futur HEAD documentaire dont l'identité de code est vérifiée, et conserver ce SHA dans le reçu. Contrôler l'annotation de refus GitHub puis rétablir un environnement d'exécution disponible ; aucune modification de facturation/secret faite par Codex.

Commandes du banc existant, sans APK utilisateur :

```sh
./gradlew :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --max-workers=2 --dependency-verification=strict --no-daemon --no-build-cache --console=plain
python3 tools/native-durability/verify_fixtures.py --output build/reports/codex-beta-native/fixtures.json
python3 tools/native-durability/accelerated.py --campaign functional --output build/reports/codex-beta-native/functional-targeted
# Seulement si les deux ciblés passent :
python3 tools/native-durability/accelerated.py --campaign beta --output build/reports/codex-beta-native
```

Le lanceur accéléré exigeKVM et un AVDofficiel jetable ; ne pas introduire un repliTCG pour prétendre la même qualification. Si l'environnement indépendant ne fournit qu'une autre capacité, nommer précisément compilation/ART réellement obtenus et leurs limites. Le workflow60 fait ces deuxétapes sur le même SHA ; les deux ciblés et les62exécutions larges ne sont pas64tests uniques. Aucun timeout interne augmenté ni assertion métier supprimée. Le défaut de recréation étant dans la fixture, commencer par ces deux ciblés ; traiter un nouveau rouge selon son origine avant une large inutile.

## État intégrable, dépendances et jalon final

**Prêt à examiner/intégrer techniquement** : raccords produit41–50 avec gatehôte complet et backendnatif85 ; code et preuves publiés sur la seule branche Codex. **Vérification restante avant clôture** : compilation et réception du correctif60 du banc, puis bilan large au SHA exact. La PR reste en brouillon, pas de fusion automatique ni bêta déclarée prête.

**Dépendances externes hiérarchisées** : disponibilité des runners/qualificationOki ; AARSamsung officiel1.1.0 et compilation des vrais sources/tests samsung (actuellement chemin explicitement indisponible, aucun stub) ; poidsGemma pour inférence réelle ; recette physique Galaxy/GPU/GPS/écran éteint/Doze/notifications/voix/haptique/TalkBack/police200%. Claude peut reprendre la finition Experience des scènes Santé/Outdoor/fiche et prescriptions déjà raccordées ; aucune nouvelle admission graphique.

Plan final conservé et précisé : qualifier le correctif public et la campagne consolidée ; recevoir l'AARofficiel viaSAMSUNG_SDK_AAR et les contrôles existants, tester la compilation/permissions/canaux réels ; présenter le jalon au propriétaire ; **seulement après autorisation**, utiliser la chaînePreview et sa clé existantes, contrôler certificat/paquet/migration/restauration puis recetteGalaxy réelle. Aucun paquet utilisateur, Preview, Release, clé, version, permission nouvelle ou fusion généré par cette livraison.
