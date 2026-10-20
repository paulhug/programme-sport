# Reprise Codex — Studio et Coach 2027

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers la branche de #112. Socle réellement vérifié : `3011d900face23e233b144ac6d8334563cd377b4`. Vérifier le HEAD de #146 et ses runs avant reprise ; aucun merge. Le mandat N1–N9 adopté est résumé dans PROJECT-LAWS.

Code Studio/voix publié dans `76633f935b1edb7b1426e2589e76bf1dc852ebc7`, qualification ciblée run39447931923 reçue ci-dessous. La recette prépare le gate consolidé (seulement après succès du ciblé Studio/voix dans le même job) et rend la recette native officielle `journal-order` exécutable sur cette branche. Ces recettes ne sont pas des verdicts.

Résultat ciblé `76633f93`, run39447931923 : compilation principale/tests hôtes réussie, 88 tests app-ui exécutés, deux échecs de banc. Le parcours demandait un défilement au champ fixe de recherche globale : désormais défiler seulement si le champ/bouton n’est pas affiché. `fiveMinuteBackgroundDoesNotGenerateTicksOrJournalWrites` lisait le compteur initial avant son incrément (StateFlow publie la séance avant `diagnostics.count`, ActiveSessionRuntime lignes55–58) : attendre ce premier diagnostic avant de prendre la mesure, en gardant toutes les assertions sur écritures/snapshots/ressources. Aucune correction de production déduite de ce compteur.

Code produit suivant : `2c49c900dca741e0a7286ace60f9fc39de0bc97a`. Run hôte39449064485 remplacé explicitement par le correctif de banc, car son helper de champ portait encore le défaut démontré. Run natif39449064535 conservé sur ce SHA produit ; les corrections ultérieures de ces tests JVM ne modifient pas ses sources instrumentées.

## Capacité développée et état de réception

Studio : modèles personnels et brouillon complet dans le journal chiffré existant ; enregistrement transactionnel modèle/brouillon, contrôle de révision, copie indépendante, sauvegarde/restauration, fermeture/reprise, modification et ordre des doses, aperçu puis démarrage dans la séance canonique. Les restrictions, références et équipements sont revérifiés au départ ; seuls les efforts validés rejoignent le bilan. Première tranche renforcement/mobilité ; course guidée accessible séparément. Le crawl et le vélo, classés « cardio » dans le pack réel, sont explicitement exclus par un contrôle commun UI/moteur afin de conserver leurs confirmations guidées spécifiques. L’éditeur multisport N4 complet reste à développer.

Coach vocal : activation volontaire pour la séance, voix française installée et locale, instructions/doses/repos, échéance monotone sans validation automatique, arrêt sur pause/correction/fin et abandon des annonces périmées. Service de séance et écran visible partagent le même observateur. Pas de micro ni de nouvelle permission. Après mort du processus, une nouvelle activation est nécessaire. La voix sur appareil et le comportement Android en veille restent à qualifier.

Revue avant consolidation : la transition désigne le prochain exercice admissible plutôt que l’exercice déjà terminé ; une contre-épreuve couvre aussi la fin de toutes les étapes sans résultat inventé. Le parcours ne demande plus de défilement aux commandes fixes déjà visibles (départ, validation, outils, confirmation de fin).

**Preuve sur `6929b60d9402236dbc1f807fcefa1514af35eb8b` uniquement** : [run 39445741983](https://github.com/paulhug/programme-sport/actions/runs/39445741983), compilation principale et de tous les tests hôtes réussie. Persistance Studio (fermeture/réouverture DB, backup idempotent, conflit de révision, contrôles de sécurité) et parcours existants ciblés réussis. Le nouveau parcours Studio échoue avant ses gestes : accès à Activity depuis `repositoryFixture` sur le thread IO, interdit par Robolectric. Correction : obtenir le ViewModel avant la fixture et réutiliser sa référence ; fermeture par le bouton réel « Fermer ». Aucun parcours complet Studio déclaré acquis sur ce SHA. Les ajouts vocaux et corrections suivants doivent être qualifiés sur leur propre SHA.

Local : Java 17 officiel installé et checksum vérifiée, mais dépendances Gradle épinglées absentes du cache et réseau de résolution indisponible. Aucun verdict Kotlin local. Contrôles chaîne CI, auto-déclenchements, genres du journal et six tests de leur contrôleur réussis.

Sur `05d3c0d8`, run39450810682 : compilation réussie, trois tests de persistance/sécurité réussis ; le parcours atteint la séance et valide un effort, mais la commande de fin reste non affichée après défilement dans la feuille d’outils partiellement ouverte. Correctif : ouverture complète de cette feuille, puis vérification du parcours avec recréation d’Activity et série personnelle à six répétitions jusqu’au bilan. Aucune qualification complète déduite du parcours interrompu. Les tests vocaux sont désormais exécutés indépendamment du résultat du parcours Android dans le ciblé.

## Suite autonome

Recevoir le prochain run #146, corriger toute défaillance démontrée, terminer le parcours créer → enregistrer → fermer/retrouver → modifier → lancer → valider → bilan. Puis gate consolidé sur SHA figé et qualification native ciblée. Poursuivre les blocs N4 multisports, N8/N7 avec les moteurs existants ; N1 batteries et N2 course/fantôme restent autorisées. Ne pas annoncer six nouveautés achevées à partir de cette fondation.

Carte de réutilisation : N1 `AssessmentBattery`/moteurs de tests et liens transactionnels des résultats ; N2 course/chronométrage/`RunningRoute.id` et traces admissibles ; N3 `SessionVoicePolicy` + adaptateur Android ; N4 `Step`/`Plan`/Engine/Repository/ActiveSessionRuntime ; N7/N8 confirmations et doses multisports existantes, sans journal concurrent.

## Réserves conservées

PHANTOM-02 reçue sur `d02e6d0b604280fdaf4d12211d86fc8a6d1bd083`, run39431832673 (3588 tests hôtes). Ne pas refaire ce lot ni réattribuer son verdict au nouveau code. Reçu historique : docs/evidence/codex/beta-convergence-20261019/78-PHANTOM-02-RECEPTION.md.

Native : sur `9a953512a301120833c089cb32a1b076853a1c08`, run39427981217, SQLiteDatabaseLockedException dans `NativeJournalRecoveryTest.sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation` ; cause non démontrée. Diagnostic `e0702d9d939fd9c8e05fb6fb4f0646417741ed4a` conservé dans le socle. Prochaine recette officielle : `.github/workflows/codex-beta-native-qualification.yml`, `python3 tools/native-durability/accelerated.py --campaign journal-order --output build/reports/codex-beta-native`. Pas de campagne native complète acquise, pas de répétitions identiques sans information supplémentaire.

Outdoor #145 : dernier HEAD lu `a13937fa891f9d94061b378480ed904d563dc994`, passation `docs/outdoor-2027/PASSATION-CODEX.md`. Stores expédition/altitude séparés, même `RunningRoute.id`, aucun second journal sportif. Ne pas prendre une note d’expédition pour une géométrie. Les échecs Robolectric consolidés rapportés varient entre runs et touchent aussi le socle ; pas de cause établie ni de réception complète du dernier code. Branche GrokBot inchangée ; aucune fusion.

Aucune APK utilisateur, signature, Release, fusion Samsung/main. Fixtures debug/androidTest isolées autorisées. Samsung officiel, Gemma réelle, GPS/GPU, mode avion, voix et Galaxy restent des preuves séparées. Claude conserve la finition esthétique ; les nouveaux composants restent transformables.
