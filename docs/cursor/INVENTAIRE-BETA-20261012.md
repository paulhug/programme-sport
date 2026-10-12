# Inventaire pour une prochaine bêta — 12 octobre 2026

Ce n'est pas une campagne de corrections. La liste dit ce qui est déjà admissible et déjà dans l'assemblage `cursor/android-convergence-2027`, et ce qui empêche encore d'appeler cette branche une bêta Galaxy. Aucune APK n'est produite. Aucune Release. Aucune clé nouvelle. Aucune fusion vers `main`.

Le HEAD de cette note se lit avec `git rev-parse HEAD`. Le cycle 9 est dans la PR #36, fiches sur `handoff/experience-2027` à `fbe9f8e3`. Un SHA postérieur n'hérite pas d'un verdict.

## Déjà admissible et déjà dans l'assemblage

| Pièce | Admission | Où elle est | Utile à une bêta | Limite qui reste |
| --- | --- | --- | --- | --- |
| Empreinte sportive, phrase d'aperçu | L-ML-04 `2e6cba8`, PRÊT À INTÉGRER sous conditions | `86ca4400` | L'aperçu dit si la décision est antérieure aux dernières données | Le tampon est en mémoire de processus. Il n'est pas dans le journal ni dans une sauvegarde |
| Écrans Outdoor R10–R12 | L-GK-10 `5720ba9` et L-CL-07 `2dbbe2a0`, PRÊT À INTÉGRER | `49fba882` | Parcours, lieux, zones hors ligne, ligne de séance | 10 tests instrumentés compilés, non lancés. Esthétique Claude sur banc desktop, pas Galaxy. Un parcours à cheval sur ±180° est refusé |
| Géométrie hors ligne | L-GK-12 `070a9a0`, verdict `05a4076`, PRÊT À INTÉGRER | `OfflineMapGeometry` seulement | L'emprise coupée à ±180° ne devient pas une boîte mondiale | Le manifeste et le téléchargement restent une seule emprise. Pas de second paquet |
| Portes Santé vers l'historique | travail Cursor, puis écran L-CL-12 `6284765` après le cycle 15 | `HealthHistory`, `HealthHistory2027`, Host inchangé | Année, mois, jour ; période incomplète ; trop dense vers une lecture entière ; archive modifiée et réessai | Pas de Galaxy. L'agrégation 717 requêtes n'est pas rejouée ici. `Health2027.kt` n'est pas celui de Claude |
| Agrégats Santé sur plusieurs années | même lecteur, coût réduit dans ce checkpoint | `readHealthMetricAggregation` | Cinq ans de fréquence cardiaque : 33 264 requêtes ramenées à 717 sur le banc Robolectric | SQLite du framework, pas SQLCipher. L'ouverture froide reste à 1 784 requêtes |
| Diagnostic Gemma expurgé | pas un verdict d'audit | `63759c0` | Le bouton « Copier le diagnostic sans les textes » existe sur cette branche | G46-AI-01 ouvert. Le candidat 0.46.0 `eaa99df1` a la rangée de test brut et n'a pas ce bouton. Aucune génération exécutée |
| ListRow à 200 % | CL-13 `89524b4d`, PRÊT À INTÉGRER | `DesignSystem.kt` et son test seulement | L'icône et le chevron restent à hauteur du titre | Ni Validé Android ni Validé Galaxy. Les écrans Journal et Sources du lab ne sont pas assemblés |
| Recherche de lieu jusqu'à l'étape | L-GK-13 `2e4f60e`, code `e1ab2ac`, PRÊT À INTÉGRER | écran de parcours du produit, géocodeur IGN déjà en place | Choix, confirmation, refus d'un lac, annulation | Le toucher de carte MapLibre n'est pas rejoué sur cet hôte. Pas de second moteur |
| Journal sportif consolidé | L-ML-08/09/10 via `525746d`, et présentation L-CL-13 `b688db1` jugée conforme au cycle 15 | `SessionReducer`, `LocalStore`, `ActivityFacts`, `ActivityOutcome`, historique, accueil Entraînement, Aujourd'hui, Progrès | Sept états visibles. Une partielle n'est pas comptée terminée. Séries et correction relues depuis Room puis affichées | `SportHistory` et `JournalScenes` ne sont pas dans le produit. L-ML-11 `8701049` attend son audit et n'est pas appliqué. SQLCipher et Galaxy restent ouverts |
| Routage marche et trail | L-GK-17 `15d8b15`, cycle 13, PRÊT À INTÉGRER | `RouteMath.routeUrl`, écran de parcours | `prefer importance=6` part vers IGN pour la marche et le trail. Route, course facile et vélo restent distincts | Préférence, pas une garantie de sentier ni de sécurité. Le service peut renvoyer la même géométrie. Pas de GPS réel |
| Indication de première fois | L-CL-11 `ae7b4e7`, sous conditions | Aujourd'hui, préférences `first-use-2027` | Une ligne fermable, retenue hors journal, absente en séance | Visible seulement si la proposition est une prise de repères et qu'aucune activité n'est terminée. Pas de parcours Galaxy |

## Admis, et volontairement pas dans l'application

| Lot | SHA | Verdict | Pourquoi il n'est pas recopié |
| --- | --- | --- | --- |
| L-ML-05 | `de188529` | PRÊT À INTÉGRER, rien à copier | Aucun fichier à porter |
| L-ML-06 | `1a3c230` | PRÊT À INTÉGRER comme banc | `SportLoop.run` n'est pas appelé. La séance reste `Training2027` et `SessionReducer` |
| L-GK-11 | `715d2cc` | PRÊT À INTÉGRER sous conditions | Le contrôleur GPS du produit couvre déjà session, révocation, absence, péremption, approximation et 50 m. Rien à recopier. La sonde reste hors produit |
| L-ML-07 | `f6b78da` | PRÊT À INTÉGRER | Couvert par l'adoption de `525746d`, frontière 21 km comprise. Le commit `f6b78da` n'est pas recopié seul |
| L-CL-09 | `102f8289` | PRÊT À INTÉGRER pour l'Experience de sa branche | `MainActivity` de Claude n'est pas celui du produit. Les fichiers ne sont pas reportés |

## En attente d'audit — ne pas appliquer

| Lot | Tip lu | État |
| --- | --- | --- |
| L-ML-11 | `870104923ea0dd592419d0613a537cbcd957c19a` | Correctif laboratoire de `SportHistory`, `JournalScenes`, `AssistantSportBridges`. Ces classes ne sont pas dans le produit. Comparaison prête : `docs/cursor/COMPARAISON-L-ML-11-8701049.md`. Pas de copie avant le verdict |

L-CL-12 et L-CL-13 ne sont plus dans cette liste. Le cycle 15 lève la réserve de raccord de L-CL-12 et juge la présentation L-CL-13 conforme. Seuls les fichiers utiles sont repris. `Health2027.kt`, la recherche du catalogue et `ActivityJournal2027` ne le sont pas.

## Ce qui manque avant d'appeler ça une bêta

- L-ML-11 qualifié, puis le seul différentiel, si ces classes entrent un jour dans le produit. Les compteurs déjà affichés par l'application ne passent pas par `SportHistory`.
- Sessions Galaxy A à J : préparées dans `docs/RECETTE-GALAXY-EXPERIENCE-2027.md`, non exécutées. P46-01 partiellement confirmé. P46-02 à P46-10 ouverts. La prochaine sortie groupée est `docs/cursor/RECETTE-PHYSIQUE-CONSOLIDEE-20261012.md`. Elle ne construit pas d'APK.
- G46-AI-01 ouvert. Le protocole physique est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. Il n'est pas recommencé ici. Le modèle déjà installé reste en place.
- SQLCipher, archive réelle, Health Connect sur téléphone : non mesurés sur cet hôte. La liste courte est `docs/cursor/RECETTE-GALAXY-PRIVEE-20261012.md`.
- Dix tests instrumentés Outdoor : compilés, non lancés. L'émulateur n'est pas relancé.
- `SportJournalJourneyTest` 6/6 et `JournalScreenLocalStoreTest` 1/1 sont rejoués sur SQLite de framework. Ce n'est pas SQLCipher.
- SEC-O2, HEALTH-01, G46-MAP-01/02/05 restent ouverts.

Une bêta large, au sens d'une Release ou d'une APK distribuée, n'est pas prête. Le matériau déjà admissible ci-dessus peut servir à une recette ciblée le jour où le propriétaire autorise une APK Preview signée avec la clé historique.
