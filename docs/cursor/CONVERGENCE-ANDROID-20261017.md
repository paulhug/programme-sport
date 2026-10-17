# Convergence Android — 17 octobre 2026

Candidate d'intégration. Ce n'est pas une bêta prête : une séance ordinaire avec le matériel réellement choisi n'est pas encore raccordée.

## Base vérifiée

| Référence | SHA | État au 17 octobre 2026 |
|---|---|---|
| Samsung `chatgpt/samsung-health-android-043` | `4ea29a54d0c8e1d97bb1565d6cbb7b9a6e5c328f` | HEAD distant revérifié, inchangé |
| Branche | `cursor/android-convergence-bf5f` | créée depuis ce HEAD |

Identifiant Android inchangé : `com.programmesport.adaptive`. Version du module : `0.47.0`, code `57`. Suffixe preview `.preview`, debug `.debug`. Aucune clé, aucun secret, aucune Release, `main` non modifié.

## SHA intégrés

Les deux livraisons Cursor sont entrées par fusion `--no-ff`, donc réversibles par retrait du commit de fusion. Aucun fichier en commun : les deux parents sont Samsung `4ea29a54`.

| Livraison | SHA d'origine | Commit de fusion |
|---|---|---|
| Cursor #84, séance libre, annulation, suppression, choix d'objectif, captures privées | `8225d4e9195f3064028627f1408835dedcc930c0` | `105ced023ed19212e6a45104c4abcbc7f7194b6c` |
| Cursor #87, historique Santé multi-années | `cffebf6a859476a933fb467cec27a17a8799fa22` | `30840a074ba1049810b25f351595ece3081ae679` |

Le plafond de lecture de 50 millions est traité dans `a36ff114cf28ed7cafbab7694c34d07da0d8d341`, au-dessus de `30840a07`.

## Point de raccord Work #86 — non admis

HEAD distant revérifié : `785c03c1cc1df45063b786e186fba5ec21576135` (`feat: connect engine session conversation to existing Android session flow`), au-dessus du checkpoint A/B `4651f7d77c8678f6ac97bb5e6908da6de0ec3b99`.

La PR #86 reste un brouillon. Son texte décrit encore le lot C comme non publié. `docs/evidence/work/SPORT-LAB46-INTEGRATION.md` dit : statut intermédiaire, ne pas fusionner, le document n'est pas une validation de livraison. Ancêtre commun avec cette candidate : `8225d4e9` (Cursor #84). Aucun fichier modifié des deux côtés depuis cet ancêtre au moment de la comparaison : le raccord futur ne réécrit pas l'historique Santé. Les sources métier Work ne sont pas modifiées ici.

Admission ultérieure : un SHA qualifié et un HANDOFF final qui remplace ce statut intermédiaire. Lots visés : matériel de la séance, charge inconnue puis saisie réelle, première évaluation de tractions, puis le raccord conversationnel. Les règles moteur (`engine-core`, `domain-model`) restent celles de Work et Mistral.

## Experience, Mistral, Grok — non portés

| Source | SHA observé | Décision |
|---|---|---|
| Claude `claude/youthful-faraday-jfif52` | `2481ac7318956d918c61e607fe8b0a909980f774` | Checkpoint L-CL-22, section Tests encore `RÉSULTATS_TESTS`. Ancêtre commun avec Samsung : `21cc30189c2d5b3bde61c097b43baed904ec0224`, pas `4ea29a54`. Non porté. |
| Mistral lab, checkpoint 46 | `9e458f99d60a68ca062bcb9371cf703e536c808f` | Présent sur `mistral/sport-2027` du laboratoire, absent du produit. |
| Mistral lab, checkpoint 47 | `e938d5dc6e1641b32bfa335c75bf426cfe0dd349` | Idem. Le correctif matériel 47B n'a pas de commit. |
| Grok `grok/outdoor-finalisation-2027` | `172f14a5ea7d20d26b1b5d4942496df26c785f73` | Non audité, non admis. Le moteur géographique reste celui déjà dans le produit. |

Les illustrations, postures et verdicts du registre ne sont pas redessinés. Une image retirée n'est pas réintroduite. L'Outdoor « carte d'abord » attend un HANDOFF définitif, puis se raccorde à la carte MapLibre réelle sans seconde rangée de commandes.

## Plafond de 50 millions d'enregistrements

`streamingProjectionStamp` ne tient plus le verrou de l'archive pendant tout le parcours. Le reçu est calculé par pages de 1 024 identifiants. Le verrou est relâché entre les pages. L'annulation est examinée à chaque page et tous les 512 identifiants. L'historique affiche le nombre d'enregistrements déjà parcourus pendant ce reçu.

Mémoire du reçu : un condensé SHA-256 et une page d'identifiants. Les pages brutes ne sont pas retenues. Au-delà du plafond, ou si `total_changes()` bouge pendant le parcours, le reçu entier est retenu : aucun condensé partiel n'est publié. Un plafond demandé au-dessus de 50 000 000 est refusé. Un plafond plus bas, utilisé par le test, ne peut que refuser plus tôt.

`readHealthSummary` continue de rendre une lecture limitée vide si le décompte dépasse 50 000 000. Un reçu absent devient `HistoryRead.Refused` pour l'historique, pas une colonne partielle présentée comme complète.

Limite conservée : un parcours qui atteint réellement ce plafond peut durer longtemps. Le verrou n'est plus tenu d'un bloc, et l'annulation peut couper entre les pages. Ce n'est pas une mesure Galaxy.

## Incompatibilités résolues

- Fusions #84 et #87 sans conflit, historique des deux SHA conservé.
- Le lambda final de `streamingProjectionStamp` reste le contrôle d'annulation. Le compteur de progression est un argument précédent, avec valeur par défaut.
- Fermeture de la feuille « Changer ma séance » : le test attendait l'annulation via `waitUntil` pendant que la consultation était encore suspendue, et la recomposition de fermeture ne partait pas. La fermeture est appliquée sur le fil d'interface. Le chemin produit (`DisposableEffect` qui annule la tâche) n'est pas modifié.

## Qualification exécutée

JDK 17, Gradle 9.6.0, `--offline`. Robolectric SDK 34 pour l'archive Santé (SDK 36 pour la feuille de séance), SQLite du framework. Ce n'est pas SQLCipher, pas une instrumentation Android, pas un essai Galaxy, pas le gate CI des neuf modules.

`:app-ui:testDebugUnitTest`, 12 classes, 44 tests, 0 échec :

- `DayChoiceTest` 1
- `HealthDenseHistory2027Test` 3
- `HealthHistoryPlatform2027Test` 8
- `HealthLongArchive2027Test` 2
- `HealthMultiYearDense2027Test` 1
- `HealthStreamingStamp2027Test` 3
- `HealthWindowPrivacyTest` 2
- `SessionChangeGuardSheetTest` 7
- `SessionChangeSheetTest` 2
- `UsabilityControlJourneyTest` 9
- `UsabilityControlSheetTest` 5
- `UsabilityControlUiTest` 1

`:experience-2027:test`, 34 tests, 0 échec : `HealthSyncTest` 15, `HealthHistoryTest` 9, `TrainingEngineTest` 10.

Contrôles statiques locaux du preflight, sans SDK Samsung ni secret : imports Compose, `when` scellés, workflows, destinations, modales, scripts Gradle, exposition interne, types dupliqués, genres de journal, activation cloud, claviers, `tools/v2/quality/gate.py --strict` (0 erreur, 0 avertissement, 119 fichiers d'interface), `test_gate.py` 28 tests. Lint Preview, audit APK et `check_repository.py --history` non exécutés : ils appartiennent au gate signé, et aucune APK n'est produite ici.

## Parcours utilisables sur cette candidate

- Séance libre, durée demandée, annulation avant toute série, arrêt partiel qui ne garde que la série confirmée.
- Suppression ciblée d'un essai ou d'un objectif sans performance inventée. Une séance abandonnée reste abandonnée.
- Choix de l'objectif demandé, y compris les tractions lorsqu'un autre objectif existe déjà. Le Full Body de 45 minutes reste un raccourci, pas une obligation.
- Capture d'écran privée seulement si la personne l'autorise, et jamais sur une build release (`PRIVATE_RECIPE` faux hors debug/preview).
- Historique Santé sur plusieurs années, deux sources distinctes, jour dense non redécoupé en 24 fenêtres, absence laissée vide.
- Synchronisation : un trou d'une vingtaine de jours est redemandé depuis le dernier jour archivé ; une tentative échouée n'est pas une lecture confirmée. Le plafond automatique au-delà de 28 jours reste celui de Samsung.
- Réouverture : les faits confirmés relus par les tests ci-dessus sont encore là.

## Parcours encore bloqués

| Parcours | Responsable |
|---|---|
| Matériel réellement sélectionné pour la séance, charge inconnue puis saisie physique, première évaluation de tractions | Work, PR #86, HANDOFF final encore absent |
| Types de séance et matériel du correctif 47B, sans seconde prescription Android | Mistral, commit 47B absent |
| Fiches d'exercices selon le registre définitif, sans illustration retirée | Claude, L-CL-22 à confirmer (tests encore vides) |
| Outdoor lisible, carte MapLibre réelle, sans commandes superposées | Claude pour l'interface, après HANDOFF définitif ; Grok pour tout calcul non audité |
| Essai sur Galaxy, SQLCipher matériel, instrumentation | Propriétaire de la recette appareil, après les P0 ci-dessus |

## Marche vers la prochaine APK Preview

1. Admettre Work #86 sur cette branche quand le SHA qualifié et le HANDOFF final sont publiés. Rejouer la qualification séance + Santé, sans fusionner les laboratoires en bloc.
2. Raccorder le 47B de Mistral au mécanisme de séance déjà intégré, sans dupliquer la prescription.
3. Porter L-CL-22 seulement après un HANDOFF dont les tests ne sont plus un marqueur vide, en respectant les verdicts du registre.
4. Documenter les défauts encore ouverts. Ne pas déclarer la bêta prête tant qu'une séance ordinaire n'est pas faisable.
5. Une seule APK Preview, même identifiant, clé Preview historique, pas de nouvelle clé, pas de Release, pas de modification de `main`. Lint Preview et audit de sécurité de l'APK à ce moment-là, pas avant.
