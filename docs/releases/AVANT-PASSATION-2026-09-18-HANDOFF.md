# Passation — cycle cumulatif 0.29.0

17 septembre 2026. Ne pas repartir de zéro. Version0.29.0 / code 38, Room 16, pack 1.6.0, identité essai 2. La0.28 / code 37 est figée séparément ; sa recette utilisateur est différée pour cause de synchronisation PC/mobile. Ne pas demander de tester les incréments internes. La prochaine livraison réunit les dix lots de `docs/CYCLE-0.29.md`.

## Lire en premier

`docs/BILAN.md`, `docs/AUDIT-SECURITE-0.29.0.md`, `docs/CYCLE-0.29.md`, `docs/RECETTE-BETA-0.29.md`, `docs/COUVERTURE.md`, puis les directives intégrales dans `docs/specification`. Le complément Coach s’ajoute au cahier des charges et aux annexes ; il ne les remplace pas. Seule l’intégration Google/Samsung Calendar est reportée explicitement.

## Checkpoint 0.28 immuable

Archive `Programme-Sport-0.28.0-code37-checkpoint-fige.zip`, SHA-256 `c2747ff4247bfd229f767887527e4d1720a0859d6e2e9db1087d3f4ddc558e84`, enregistrée séparément avant modification du code. Elle contient APK/source originaux, changelog, tests réellement exécutés et limites. Ne jamais l’écraser, la remplacer ni la supprimer.

APK original : `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc`. Sources compilées : `11e941bfce101e1c02c024170cc4ebb5aee70e5caa0f3ce8d3d8fb05f264424c`.

Reconstruction indépendante effectuée : tous les octets extérieurs au bloc de signature identiques. Complément séparé `Programme-Sport-0.28.0-complement-reproduction-exacte.zip`, également repris dans `docs/checkpoints/reproduction-0.28`. Après réutilisation du bloc public original sous contrôle strict des empreintes, résultat exactement identique et signature Android valide. Refus des divergences et de l’écrasement testés. La clé privée reste conservée séparément, jamais dans une archive source. Aucune garantie de déclassement Android/base future n’est implicite.

## Intégré dans ce cycle

Choix de série d’analyse, dossier/historique d’objectif, besoins par qualité et contributions multisports, diagnostic des données, assistant local de phrases avec confirmation atomique, préférence de prochaine séance/qualité, budget de séances entières, recherche/filtrage/tri d’objectifs, explications des changements de données et traitements volumineux hors interface. Les références de l’horloge se renouvellent à chaque changement du journal ; un résultat asynchrone obsolète ne s’affiche pas à la place du nouveau.

Les nouveaux réglages restent des champs JSON facultatifs. Aucun schéma SQL, permission, dépendance, clé ou format chiffré ajouté. AppModel.start revalide toujours une prescription et sa révision avant démarrage. Les propositions futures, objectifs et simulations de tests ne créent pas de réalisé.

## Vérification

Validation complète réussie en 404,39 s, avec vérification stricte des dépendances : **696 tests** (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Les cinq tâches requises ont réussi, dont assemblage Preview et lint. **14 tests Python** réussis (9 barrières de sécurité, 5 restauration de l’outillage). L’APK exact passe **22 contrôles de sécurité**, la vérification de signature et les contrôles de ses 8 bibliothèques natives et de leur alignement 16 Ko. Lint : zéro erreur, 3 avertissements (EmptySuperCall et UseKtx × 2). Audit des 124 coordonnées de dépendances d’exécution : aucun avis retourné. Sept coordonnées d’outillage restent signalées. Aucun nouveau test physique, natif SQLCipher ou Play Protect n’est revendiqué.

Les premiers échecs de parcours sont conservés dans `docs/evidence/coach-0.29.0/first-targeted-run`. Le deuxième passage ciblé est dans `second-targeted-run`. Les résultats finaux doivent être lus dans `final-summary.json` et `docs/evidence/verification.json`, pas déduits d’un journal intermédiaire. Une attente de notification/résultat a été ajoutée aux tests Android ; leurs assertions de navigation, de conservation et de prescription restent présentes.

## Point de reprise

Après cette livraison, conserver cette 0.29 comme base cumulative et attendre le retour utilisateur quand disponible, sans conditionner toute progression à un test immédiat. Construire le prochain ensemble cohérent : mise à jour coordonnée de l’outillage signalé ; poursuite de la couverture normative et périodisation ; fatigue musculaire/asymétries ; intégrations encore ouvertes/KnowledgePack signé ; accessibilité et limites de mémoire avec histoires plus grandes. Maintenir des checkpoints distincts et des validations complètes, puis une seule bêta substantielle.

Points sensibles à relire avant modification : `Coach.kt`, `CoachPreferences.kt`, `GoalProgress.kt`, `GoalDrafts.kt`, `CoachInsights.kt`, `Journal.kt`, `LocalStore.kt`, `AppModel.kt`, `CoachScreen.kt` et `CoachCyclePanels.kt`. Tests dédiés : `CoachCycle029Test`, `CoachCycleIntegrationTest`, `CoachCycleJourneyTest`, `CoachCalculationTest`, en plus des suites historiques. La limite de100 révisions concerne l’affichage, pas la conservation du journal ; l’assistant a une grammaire restreinte, sans modèle génératif obligatoire ; les analyses restent descriptives/conditionnelles.

La fabrication utilise JDK 17 / JDK 21, Gradle 9.6.0, SDK/build-tools36.0.0 restaurés par l’outil épinglé. `tools/build_isolated.py` produit une copie indépendante et rapporte son empreinte compilée. `tools/package_delivery.py` exige les cinq tâches complètes sans filtre ni réécriture des verrous, les mêmes sources, le contrôle APK/signature et un relevé OSV correspondant au graphe. Garder `release_go=false` tant que V1 et recettes de production ne sont pas satisfaites.

Aucun nouveau test physique0.28/0.29, ni Play Protect0.29, ni fournisseur Health Connect réel n’est déclaré. Les 11tests natifs SQLCipher/Keystore de 0.21 restent historiques. Les sept coordonnées d’outillage signalées sont ouvertes. Les neuf sources critiques de chiffrement/manifestes/authentification sont identiques à celles auditées en0.28.
