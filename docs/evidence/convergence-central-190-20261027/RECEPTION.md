# Réception intégrée #209 — 27 octobre 2026

Production qualifiée : `102086e062d84835a7b33e2c65b7c4b26a95ac24`, sur la branche `codex/integration-experience-190-20261027`, base centrale `b940c1b9286a8ce3b9667a289b9efb0685ab4c86`. Les corrections du harnais de tests sont publiées avec ce reçu. Aucun changement de produit dans ce commit de scellement.

## Résultats

`qualification-102086e0-consolidated.json` conserve les métadonnées JUnit des passes ciblées : **573 tests, zéro échec, zéro erreur, zéro ignoré**. Répartition : moteur 29, Experience 440, données locales Santé 8, Android 96. Cette consolidation remplace les suites réexécutées après correction ; elle ne double pas leurs résultats et ne représente pas la suite complète de l'application.

Gradle 9.6.0, JDK 17/21 fournis, SDK34/36 selon les tests, `--dependency-verification strict --offline`. Compilation `:app-ui:compileDebugSources` réussie. Aucun assemblage, signature ou APK utilisateur.

Les premières passes rouges sont conservées dans les reçus précédents. Corrections : types de catalogue fournis aux fixtures comme dans la production ; sélection de la puce de phase sans ambiguïté avec la légende ; attentes sur scènes réellement calculées ; navigation explicite vers Aujourd'hui et défilement tactile lent à 200 %. Les assertions de visibilité, de rôle, d'actions et de persistance sont conservées. Le test de couverture lit le registre canonique des sept guides admis : 195 fiches essentielles distinctes, sept guides complets et une entrée au niveau catalogue couvrent exactement 203 exercices.

## Fonctions raccordées

| Parcours | Sources et garanties |
|---|---|
| Jour → Corps → région → séance → retour | Scènes P7 de Claude ; séries et charges déclarées, dates, douleurs et restrictions du journal ; rôles TalkBack corrigés |
| Chapitres → moment → bilan → retour | P10 et aperçu #208, Galerie et Coup d'œil ; ouvertures liées aux objets réels |
| Objectif / Copilote → carte P4 → validation → reçu → annulation | Quatre opérations existantes, permis et transaction du dépôt ; fenêtre d'annulation canonique, aucun compte à rebours indépendant |
| Planning → P6 → Fil | Moteur v3, bras calculés, horizons longs ; propositions non datées et inconnus préservés ; aucune adoption |
| Santé → historique → Assistant → source | Consentement existant, sources séparées, corrections tardives, trous, retour au même curseur |
| Explorer → intention → recherche → choix / refus → ruban | Atlas #196 ; trace liée par routeId et identité canonique ; Follow/Ghost depuis le journal chiffré ; deux passages enregistrés vérifiés ; aucune écriture ni sélection de séance par la lecture |
| P8 → constat → sources → suppression → retrait | Première tranche sportive SelfModel → surface #207 ; révisions sources ; retrait pendant le recalcul ; aucune proposition exécutée |
| Guide → même séance / séries | Lectures stables des guides admis et assertions de conservation ; candidats non admis |

Les mesures Santé ne sont pas ajoutées à cette première tranche P8 sportive. La contestation reste préparée et non exécutable tant que la capacité de correction n'est pas intégrée.

## Captures et performances

Douze captures issues des tests natifs sont dans `captures/`, en clair, sombre et police 200 %. `captures.json` donne leurs SHA-256. Toutes utilisent des fixtures synthétiques ; les captures P8 portent leur bannière. Elles ne sont pas des données du propriétaire ni des captures Galaxy. Chapitres, Région et P8 grand texte ont été inspectés.

`health-before.json` et `health-after-historical-same-host.json` : campagne historique sur un même hôte, même fixture cinq ans / 1826 jours / 14608 mesures cardiaques principales : froid 3845,0 → 2964,2 ms ; retour 1809,1 → 161,2 ms. La correspondance des sources Santé est documentée séparément.

`health-after-102086e0.json` : nouvelle campagne hôte restauré, froid 2327,6 ms, retour 121,4 ms ; 1161 et 26 requêtes. Les résultats entre hôtes ne forment pas une comparaison contrôlée. La cible froide de 300 ms n'est pas atteinte. Les valeurs de tas sont des points de lecture, pas un pic. Aucun chiffre hôte ne vaut mesure SQLCipher/ART/Galaxy.

Optimisations : indexation par transactions bornées, un décodage brut à la fois ; une synthèse conservée parmi trois lectures compactes RAM ; mémo de reçus digest, invalidation par total_changes/data_version et vérification du reçu au retour. Aucun nouveau schéma, format de sauvegarde ou cache persistant.

## Blocages réels et collaboration

`TRAINING_TOUR=1` sur `e3d49ea0` : deux échecs en clair et sombre, la séance reste en pause après Reprendre et n'atteint pas le bilan. Reproduction transmise à [#201](https://github.com/paulhug/programme-sport/issues/201#issuecomment-6451347142). Ces deux échecs ne sont pas masqués dans le total ciblé ci-dessus : ils appartiennent à une campagne distincte, documentée dans `capture-pass-before-reconciliation.json`. Aucun correctif concurrent du runtime ; fichiers de sauvegarde #199 préservés.

## Réception des spécialistes

#210 `8cf6f707` : six fichiers au-dessus de #196, examinés mais non reçus. Port : `AtlasJourneyBinding`, `OutdoorRecordingRuntime.atlasTraces`, publication du `RouteController` et `RoutePlanner`. Le futur `AtlasRibbonFeed.reading` pourra remplacer le mappage manuel sans modifier le ruban Claude. Qualification Android et du delta corrigé nécessaire.

#211 `77c807eb` : onze propositions de réception, aucune admission. Le registre canonique des sept guides, leurs empreintes et les refus restent inchangés. Examiner uniquement les corrections utiles après livraison corrigée ; ne pas importer de nouveau leurs ancêtres.

#212 `5d09d5fe` : au-dessus de P8-B déjà reçu. Réserve à vérifier sur les dépendances complètes du cache : séances décrites par identifiants, pack surtout par identité/version/comptages ; scénario réel avec horloge mobile. Aucune réception implicite du cache. Port : `SelfKnowledgeBinding` → `SelfWorld.knowledge` → surface #207.

## Recette Galaxy ultérieure

Après autorisation spécifique de campagne et disponibilité du correctif #201 : rejouer les parcours du tableau, la rotation/recréation, les retours et les refus de consentement. Mesurer séparément lancement, navigation, première présentation déterministe, fluidité, mémoire et batterie ; inclure archive longue froide puis retour, et recherche Atlas annulée/incomplète/hors réseau. Tester TalkBack réel, police 200 %, mouvement réduit, séance guidée complète et récupération de journal. Consigner appareil, OS, SHA, état thermique, backend SQLCipher et tailles de jeux.

C-15 à C-17 : Glance et l'aperçu de chapitre sont reçus ; widget, notification additionnelle et export effectif d'image restent à qualifier avec exclusion stricte des informations sensibles. Aucun APK utilisateur, nouvelle permission, clé, signature, installation ou fusion générale n'est autorisé par ce reçu. La réception globale demeure ouverte.
