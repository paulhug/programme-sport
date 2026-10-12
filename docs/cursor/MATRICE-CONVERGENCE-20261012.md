# Matrice de convergence — 12 octobre 2026

Branche d'assemblage : `cursor/android-convergence-2027`. Le HEAD de cette note se lit avec `git rev-parse HEAD`. Aucune APK. Aucune Release. Aucune validation Galaxy n'est annoncée.

Sources lues avant d'écrire : HEAD local et distant identiques au départ (`63759c0c`) ; registre `handoff/experience-2027` à `5a68ce6e` ; audit canonique `mistral-audit/registre-2027` à `9e59a79` (cycle 8) ; PR #30, trois fichiers, non fusionnée au moment de la lecture. Les tips non audités `68316e9` (L-ML-08) et `ae7b4e7e` (R21) ne sont pas copiés.

Photographie du cycle 8, conservée. Le sport consolidé est ensuite dans `docs/cursor/PREUVE-SPORT-CONSOLIDE-20261012.md`.

Les mots de la matrice ne se remplacent pas. « Admis » veut dire qu'une phrase d'audit nomme ce SHA. Un descendant n'hérite pas.

## Lots

| Lot | Livré | Audité | Admis | Intégré | Compilé | JVM | Instrumenté | Galaxy |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| L-ML-04 empreinte | `2e6cba8` | cycle 5 | PRÊT À INTÉGRER sous conditions, ce SHA | `86ca4400`, phrase d'aperçu seulement | oui, déjà | Digest 4, fraîcheur 2, explainer 3, moteur 10, ce soir-là | non | non |
| L-ML-05 | `de188529` | cycle 6 | PRÊT À INTÉGRER, MA-08 clos | rien à copier | — | non rejoué ici | non | non |
| L-ML-06 | `1a3c230` | cycle 8, `9e59a79` | PRÊT À INTÉGRER comme banc. Production interdite | non appelé. Le flux reste `Training2027` et `SessionReducer` | le banc n'entre pas dans l'application | audit : 13/13 et 1 428/0. Non rejoué ici | non | non |
| L-ML-07 | `f6b78da` | non | non | non | — | non | non | non |
| L-ML-08 | `68316e9` | non | non | non | — | non | non | non |
| L-ML-09 | `321195f` | non. « qualification indépendante en attente » | non | non. Journal, migrations et sauvegardes non vérifiés pour ce lot | — | auteur : 1 586/0. Non rejoué ici | non | non |
| L-ML-10 | code `525746d`, tip `cc71eb7` | non. « qualification indépendante en attente » | non | non. Contre-tests Android laissés par l'auteur, non commencés | — | auteur : 1 596/0. Non rejoué ici | non | non |
| L-GK-10 / L-CL-07 | `5720ba9` / `2dbbe2a0` | cycle 6 | PRÊT À INTÉGRER | `49fba882` | oui | report déjà vert | 10 tests compilés, non lancés | non. Esthétique Claude sur banc desktop, pas Galaxy |
| L-GK-11 | `715d2cc`, code `e13251b` | cycle 6 | PRÊT À INTÉGRER sous conditions | non. Pas de consommateur. Sonde hors produit | instrumentation lab compilée par l'audit, non lancée | audit 5/5. Non rejoué ici | non lancé | non |
| L-GK-12 | `05a4076`, code `070a9a0` | cycle 8 | PRÊT À INTÉGRER | `OfflineMapGeometry` et `OfflineAntimeridianTest` seulement | `:app-ui:compileDebugKotlin` et `:app-ui:compileDebugAndroidTestKotlin` réussis après le port | `OfflineAntimeridianTest` 10/10, JDK 17. `OfflineMapStoreTest` 11/11, JDK 21 | compilation seulement. Les 10 instrumentés Outdoor ne sont pas lancés | non |
| L-GK-13 | `2e4f60e` | non | non. N'hérite pas de `50c70cfc` | non | — | non | non | non |
| L-CL-09 | `102f8289`, code `9ac41cd5` | cycle 8 | PRÊT À INTÉGRER pour l'Experience de cette branche | non reporté. `MainActivity` de Claude n'est pas celui du produit | audit : compilation de la branche Claude. Cette base compile déjà | voir les tests journal ci-dessous | non | non |
| L-CL-10 | `9bcd1c7e` | revue Claude, pas un verdict d'audit sur CL-13 | esthétique R10–R12 sur `49fba882` | CL-13 non copié | — | — | non | non |
| Gemma / G46-AI-01 | diagnostic `63759c0c` | — | — | copie expurgée du test brut | oui | 70 tests JVM du cycle précédent | non | non. Protocole écrit, non exécuté |
| Santé / Samsung | base Work | — | pas de lot nouveau admis | portes famille vers l'historique déjà monté. Agrégats par plages, mêmes jours | le test ci-dessous compile et passe | `HealthLongArchive2027Test` 2/2. Navigation FC : 33 264 → 717 requêtes. JDK 17, SDK 34, SQLite framework | non | HEALTH-01 ouvert. Pas SQLCipher. Pas Galaxy |

## Incompatibilités encore ouvertes

Sport et le banc. `SportLoop` est admis pour démontrer une boucle. L'application prescrit avec `Coach.build`, `SessionReducer` et `Engine.recommend`. Les deux ne sont pas branchés l'un sur l'autre. L-ML-08 change des plafonds de course : il n'est pas admis, il n'entre pas.

Outdoor et le manifeste. `areas()` rend une emprise par côté de ±180°. `OfflineMapManifest` et `OfflineMapService` gardent une seule emprise. `area()` refuse alors le parcours au lieu de fabriquer une boîte mondiale. Le téléchargement de deux paquets n'existe pas. La position réelle et L-GK-11 restent sans consommateur produit.

Experience et les parcours. Six méthodes Robolectric du 12 octobre au soir cherchent d'anciens libellés. Elles ne sont pas réécrites et ne sont pas rejouées dans ce checkpoint. L-CL-09 ne se reporte pas en bloc. Le tip Claude `ae7b4e7e` est postérieur au SHA admis.

Santé. Aucun lot Santé n'est admis dans le cycle 8. La vue famille reste à trois mois. Le refus de cette vue ouvre l'historique par série déjà monté, sans synthèse partielle. Les agrégats multi-jours réutilisent `current()` et gardent une statistique par jour. Le contrat et les temps avant/après sont `docs/cursor/CONTRAT-SANTE-LONGUE-20261012.md`. Samsung Health sur téléphone reste ouvert. L-ML-09 `321195f` et L-ML-10 `525746d` / `cc71eb7` ne sont pas copiés. L'inventaire de bêta est `docs/cursor/INVENTAIRE-BETA-20261012.md`.

Gemma. Le fichier « installé » n'est pas une génération. Le protocole Galaxy est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. Aucune réponse n'a été produite sur cet hôte.

## Quatre tests du journal

L'audit nomme `EncryptedBackupIntegrationTest` (deux méthodes de comparaison), `SecurityIntegrationTest` (une méthode) et `AuditResetIntegrationTest` (une méthode). Sur cette base, JDK 21, ce soir : `EncryptedBackupIntegrationTest` 6/6, `SecurityIntegrationTest` 5/5, `AuditResetIntegrationTest` 2/2. Les égalités de journal passent. Aucune assertion n'est retirée. Aucun filtre `editorial_shown` n'est ajouté : les deux côtés de la comparaison contiennent déjà les mêmes lignes, et filtrer masquerait une perte de ces lignes.

`DiagnosticsJourneyTest.reportIsOpenedFromProfileCopiedOnlyByChoiceAndNeverIncludesTheJournal` échoue avant la comparaison. Le nœud « Informations de diagnostic » est dans l'arbre non fusionné, pas dans l'arbre fusionné. Les assertions qui interdisent le poids, l'identifiant et le nom de source dans le rapport ne sont pas atteintes et ne sont pas modifiées.

Ce constat est soumis à relecture indépendante. Ce n'est pas un correctif de test.

## Instrumentés

`:app-ui:compileDebugAndroidTestKotlin` : BUILD SUCCESSFUL, JDK 17, vérification stricte, après le port de la géométrie. Dix méthodes : `OutdoorPlanning2027InstrumentedTest` 9, `OutdoorPositionDiagnosticInstrumentedTest` 1. Aucune n'est lancée. L'émulateur de cet hôte ne démarre pas ; il n'est pas relancé. Prochaine exécution : un hôte où `adb` est `device` et `sys.boot_completed` vaut 1, ou les sessions A à J sur Galaxy.
