# Work — lot court pendant la pause Claude

Base Work local/distant **fb03495434c157d0f56c2571478774af042c65dc**, workspace propre à la
reprise. Fetch natif tenté d'abord, authentification absente ; refs réelles relues par la
connexion GitHub autorisée, aucun reset ni perte locale. Claude observé au début et pendant
le diagnostic et juste avant checkpoint (22:21:19 UTC) : **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé depuis le lot 3.
Les quatre sources Today du snapshot exact restent dans un overlay externe, jamais fusionnées.

## Verdict Claude et diagnostic

[Workflow 37846584822](https://github.com/paulhug/programme-sport/actions/runs/37846584822),
tentative 1, job `113548865487` : **completed / failure**, final observé le 8 octobre 2026.
SHA réellement checkouté : `125f1e0`. Démarrage 21:24:46 UTC, verdict mis à jour 22:01:27 UTC.
Preuves uploadées par son workflow : artifact `11581563403`, non téléchargé dans ce lot.

* `app-ui:testDebugUnitTest` : 619 exécutions, 73 échecs, tous `ComposeTimeoutException`.
  Les sites d'échec des neuf suites attendent l'ancienne copie « VOS 7 DERNIERS JOURS » ;
  le journal sémantique montre déjà `today-2027`, ses jours, sa phrase et sa séance.
  C'est une frontière de test périmée ; ces échecs initiaux ne démontrent pas 73 défauts métier.
* Compilation Kotlin main/tests passée, ainsi que les tâches `content:test`, `engine-core:test`
  et `connectors:test`. Ni verdict final `app-ui:lintDebug`, ni `assembleDebug` atteint :
  ne pas déclarer le gate vert, ni inventer un défaut de compilation/Lint.
* Douze contrôles source/configuration sont verts. L'audit `--history` échoue ensuite sur
  `docs/design-v2/samsung-health-reference-originals.zip`, règle `unreadable-archive`,
  4 544 paires chemin/blob parcourues. Les tests d'outillage/advisories suivants ne sont pas exécutés.
  Blob Work déjà présent **2e9bd540312c2b9fcf2af884f186275debcec298** ; signature initiale ZIP,
  mais ouverture du répertoire central localement refusée : `BadZipFile: File is not a zip file`.
  Aucune suppression, exemption d'audit, reconstruction fictive ni réécriture d'historique.

[Résumé observé](evidence/platform-2027-pause/claude-workflow-37846584822.json).
Le workflow n'a été ni annulé, ni relancé. Aucune nouvelle CI complète.

## Correctif plateforme limité aux tests

`ProductNavigation.todaySurfaceNodes()` identifie l'écran via le marqueur existant Claude
`today-2027` ou le titre de l'écran Work actuel. La barre de navigation seule n'est pas une
preuve de destination. Les neuf suites utilisent ce repère à leurs attentes initiales ;
conditions `loaded`, journal vide, ordonnance disponible et assertions métier conservées.
Les deux assertions de sortie de Today vérifient aussi l'absence du **nouvel** écran ; elles
ne deviennent pas vraies simplement parce que l'ancienne copie a disparu.
Le test de retour Today quitte d'abord cet écran pour Entraînement, confirme la destination
et l'absence de Today, puis actionne l'onglet : il ne passe plus sur un simple clic sans changement.

Reproduction locale avant correction : un test Navigation non modifié échoue au même site,
SDK36 LEGACY, après 20 s, contre l'overlay exact. [Preuve](evidence/platform-2027-pause/local-before.json).
La sélection après correction couvre retour Today, sortie vers import, conversation générale
sans FLAG_SECURE, verrou/background avec brouillon conservé et ordonnance périmée refusée.
Neuf cas ciblés verts sur SDK34/35/36, contre l'overlay exact ; chaque autre source Kotlin main
de l'overlay vérifiée identique au Work actuel. Même sélection, neuf cas verts sur Work actuel,
sans dépendance Claude. Le retour renforcé est recontrôlé séparément après son dernier changement,
sans additionner sa répétition aux neuf cas distincts de chaque frontière.
[Résultats](evidence/platform-2027-pause/local-after.json).
Les 73 cas ne sont pas tous réexécutés ; aucune promesse de suite Claude complète verte.
Compilation de toutes les classes de tests ≠ exécution de toutes leurs méthodes.

## Frontières prêtes et contrats encore requis

| Frontière | Prêt, preuve conservée | À régler avant intégration produit |
| --- | --- | --- |
| Today 2027 / APIs | Quatre sources Claude exactes compilées contre Work ; helper des parcours compatible avec les deux écrans, aucun nouveau type produit | Cycle Claude incomplet ; conserver ses sources/interaction. Revoir conflits des tests lors de l'intégration sélective, pas de merge général |
| Editorial durable | Repository transactionnel historique/favoris/sélection, export chiffré, tombstones, pagination et round-trips du lot 3 ; aucun schéma nouveau | `TodayEditorial.store` concret → frontière abstraite ; appels `favorites`, `setFavorite`, `QuoteSheet.of` hors main, retour de sélection engagée, référence corpus absente explicite |
| Editorial intérimaire | Preferences contient IDs/dates, corpus séparé ; aucun intérim utilisé dans le produit Work | Si données réelles existent : importer les deux listes validées, conflits explicites, commit puis vérification avant suppression. `apply`, plafond 4 200 et corruption lue vide ne prouvent pas la durabilité |
| Today / SavedState | Pager `rememberPagerState`, refus/sans matériel saveables ; les requêtes Santé Work quittent déjà le main via `readTodayHealthSignals` | `TodayUi`, feuille, menu restent `remember` ; contrat de retour/recréation à préciser par Claude. Si restauration, clé jour/programme/plan et sélection valide, sans effet rejoué ni favori dupliqué |
| Explorateur Compose | Reducer/frise/scènes et rejet d'événements non finis ; cinq guides, tests module et budget Android déjà acquis | Aucun écran Compose complet livré dans ce snapshot. Adapter SavedState versionné et clé exercice/guide/tempo ; reprise pausée, scrubbing interrompu, sélection validée ; horloge réinitialisée à reprise, pause au STOP, aucune durée background injectée comme Tick |
| Reduced motion / effets | Today utilise `rememberSportMotion`, haptique opt-in ; explorateur refuse Play en reduced motion | Valeur système actuelle autoritaire après restauration ; dispatcher des annonces/haptiques sans replay de vieux effets. Politique des interactions reste Claude |
| Accessibilité | Textes/annonces Claude et description carte ; replay géométrique indépendant | Frises Canvas : lier actions sémantiques aux événements existants, sans imposer une nouvelle UI. Labels de scène distincts des DrawOps ; TalkBack, clavier, grande police et cibles à prouver dans le vrai raccord |
| Anatomy / Exercise Android | NativeDrawOps exact et budget 134 scènes du lot 3, thèmes/phases/couches/zoom ; compilation hors main déjà présente dans Today | Garder Paths/Paints compilés ; bounds/dimensions/offsets finis et nombre de couches à valider, restore Canvas garanti en erreur, mapping inverse des gestes. Ne pas substituer la frise pédagogique au chronomètre de séance ; coût Compose/ART/GPU/Galaxy encore ouvert |

Les mesures acquises [lot 3](PLATFORM-2027-LOT3-VALIDATION.md), le
[contrat Editorial](contracts/WORK-EDITORIAL-PERSISTENCE-2027.md) et la
[matrice persistance](PLATFORM-2027-PERSISTENCE-MATRIX.md) ne sont pas relancés.
Aucun choix de corpus, Today, pédagogie, visuel, motion ou parcours produit pris à la place de Claude.
Aucune modification production, migration SQLCipher, APK, Release ou candidate.
Robolectric / overlay de sources ≠ branche Claude entière, véritable process death ou Galaxy.
