# Inventaire pour une prochaine bêta — 12 octobre 2026

Ce n'est pas une campagne de corrections. La liste dit ce qui est déjà admissible et déjà dans l'assemblage `cursor/android-convergence-2027`, et ce qui empêche encore d'appeler cette branche une bêta Galaxy. Aucune APK n'est produite. Aucune Release. Aucune clé nouvelle. Aucune fusion vers `main`.

Le HEAD de cette note se lit avec `git rev-parse HEAD`. Le cycle 9 est dans la PR #36, fiches sur `handoff/experience-2027` à `fbe9f8e3`. Un SHA postérieur n'hérite pas d'un verdict.

## Déjà admissible et déjà dans l'assemblage

| Pièce | Admission | Où elle est | Utile à une bêta | Limite qui reste |
| --- | --- | --- | --- | --- |
| Empreinte sportive, phrase d'aperçu | L-ML-04 `2e6cba8`, PRÊT À INTÉGRER sous conditions | `86ca4400` | L'aperçu dit si la décision est antérieure aux dernières données | Le tampon est en mémoire de processus. Il n'est pas dans le journal ni dans une sauvegarde |
| Écrans Outdoor R10–R12 | L-GK-10 `5720ba9` et L-CL-07 `2dbbe2a0`, PRÊT À INTÉGRER | `49fba882` | Parcours, lieux, zones hors ligne, ligne de séance | 10 tests instrumentés compilés, non lancés. Esthétique Claude sur banc desktop, pas Galaxy. Un parcours à cheval sur ±180° est refusé |
| Géométrie hors ligne | L-GK-12 `070a9a0`, verdict `05a4076`, PRÊT À INTÉGRER | `OfflineMapGeometry` seulement | L'emprise coupée à ±180° ne devient pas une boîte mondiale | Le manifeste et le téléchargement restent une seule emprise. Pas de second paquet |
| Portes Santé vers l'historique | travail Cursor, pas un lot audité | `6fc4c8d1` | Une famille refusée ouvre l'historique déjà monté, source par source | La présentation multi-années de Claude n'est pas intégrée. Pas de puce année |
| Agrégats Santé sur plusieurs années | même lecteur, coût réduit dans ce checkpoint | `readHealthMetricAggregation` | Cinq ans de fréquence cardiaque : 33 264 requêtes ramenées à 717 sur le banc Robolectric | SQLite du framework, pas SQLCipher. L'ouverture froide reste à 1 784 requêtes |
| Diagnostic Gemma expurgé | pas un verdict d'audit | `63759c0` | Le bouton « Copier le diagnostic sans les textes » existe sur cette branche | G46-AI-01 ouvert. Le candidat 0.46.0 `eaa99df1` a la rangée de test brut et n'a pas ce bouton. Aucune génération exécutée |
| ListRow à 200 % | CL-13 `89524b4d`, PRÊT À INTÉGRER | `DesignSystem.kt` et son test seulement | L'icône et le chevron restent à hauteur du titre | Ni Validé Android ni Validé Galaxy. Les écrans Journal et Sources du lab ne sont pas assemblés |
| Recherche de lieu jusqu'à l'étape | L-GK-13 `2e4f60e`, code `e1ab2ac`, PRÊT À INTÉGRER | écran de parcours du produit, géocodeur IGN déjà en place | Choix, confirmation, refus d'un lac, annulation | Le toucher de carte MapLibre n'est pas rejoué sur cet hôte. Pas de second moteur |
| Journal sportif consolidé | L-ML-08/09/10 via `525746d`, PRÊT À INTÉGRER | `SessionReducer`, `LocalStore`, `Coach.build`, `ActivityFacts` | Sept états, séries gardées, sortie 21–42 km, grip sur test valide, import tardif, ancienne activité | JVM 7/7 et Robolectric 6/6 sur SQLite de framework. SQLCipher et Galaxy non exécutés. `easyPlan` ignore l'état si on l'appelle directement |

## Admis, et volontairement pas dans l'application

| Lot | SHA | Verdict | Pourquoi il n'est pas recopié |
| --- | --- | --- | --- |
| L-ML-05 | `de188529` | PRÊT À INTÉGRER, rien à copier | Aucun fichier à porter |
| L-ML-06 | `1a3c230` | PRÊT À INTÉGRER comme banc | `SportLoop.run` n'est pas appelé. La séance reste `Training2027` et `SessionReducer` |
| L-GK-11 | `715d2cc` | PRÊT À INTÉGRER sous conditions | Le contrôleur GPS du produit couvre déjà session, révocation, absence, péremption, approximation et 50 m. Rien à recopier. La sonde reste hors produit |
| L-ML-07 | `f6b78da` | PRÊT À INTÉGRER | Couvert par l'adoption de `525746d`, frontière 21 km comprise. Le commit `f6b78da` n'est pas recopié seul |
| L-CL-09 | `102f8289` | PRÊT À INTÉGRER pour l'Experience de sa branche | `MainActivity` de Claude n'est pas celui du produit. Les fichiers ne sont pas reportés |
| L-CL-11 | `ae7b4e7` | PRÊT À INTÉGRER sous conditions (cycle 11) | Mémoire des indications fermées non branchée. `PreferencesFirstUseMemory` reste un candidat |
| L-GK-14/15/16 | `1adc3c2` | PRÊT À INTÉGRER (cycle 12) | Reportés : L-GK-17 (`73820a5`, PR #40) est non audité et change encore le routage |

## Pas admissible — ne pas intégrer

| Lot | Tip lu | État |
| --- | --- | --- |
| L-CL-12 | code `6284765`, fiche `d13e573` | CORRECTION DEMANDÉE. Le Host distingue `TooDense` et `Refused`. L'écran Claude n'entre pas avant relecture de ce diff. L'agrégation 717 requêtes / 542 ms n'est pas retouchée |
| L-GK-17 | fiche `73820a5`, PR #40 `8c79cb88` | non audité. Préférence `importance=6`. Ne pas l'adopter avec L-GK-14 |

## Ce qui manque avant d'appeler ça une bêta

- Sessions Galaxy A à J : préparées dans `docs/RECETTE-GALAXY-EXPERIENCE-2027.md`, non exécutées. P46-01 partiellement confirmé. P46-02 à P46-10 ouverts. La prochaine sortie groupée est `docs/cursor/RECETTE-PHYSIQUE-CONSOLIDEE-20261012.md`. Elle ne construit pas d'APK.
- G46-AI-01 ouvert. Le protocole physique est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. Il n'est pas recommencé ici. Le modèle déjà installé reste en place.
- SQLCipher, archive réelle, Health Connect sur téléphone : non mesurés sur cet hôte.
- Dix tests instrumentés Outdoor : compilés, non lancés. L'émulateur n'est pas relancé.
- Six méthodes Robolectric du parcours sportif cherchent d'anciens libellés. Elles ne sont pas réécrites.
- SEC-O2, HEALTH-01, G46-MAP-01/02/05 restent ouverts.

Une bêta large, au sens d'une Release ou d'une APK distribuée, n'est pas prête. Le matériau déjà admissible ci-dessus peut servir à une recette ciblée le jour où le propriétaire autorise une APK Preview signée avec la clé historique.
