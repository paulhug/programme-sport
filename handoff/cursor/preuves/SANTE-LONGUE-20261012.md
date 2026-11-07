# Preuve — archives Santé longues — 12 octobre 2026

Branche d'assemblage : `cursor/android-convergence-2027`, commit `c987cbbcab430ac501ebab7d93d8c067bf797948`. Le commit précédent de cette preuve est `6fc4c8d1e5406053cd45f1a23249925482794133`. Ce dossier ne contient pas le code.

Test exécuté : `HealthLongArchive2027Test`, 2 méthodes, 0 échec. JDK 17, `--dependency-verification=strict`, Robolectric SDK 34, SQLite du framework. Pas SQLCipher, pas ART, pas Galaxy.

Archive synthétique du 1er janvier 2021 au 31 décembre 2025. Familles : FC fine (deux sources), FC au repos, SpO₂, poids, pas, fenêtre de sommeil, VFC. Le 15 juin 2023 manque pour le repos, les pas et le sommeil.

| Lecture | Avant (`6fc4c8d1`) | Après (`c987cbbc`) |
| --- | --- | --- |
| Résumé année, ouverture froide | 1 852 ms, 1 784 requêtes, 337 blocs | 1 598 ms, 1 784 requêtes, 337 blocs |
| FC, cinq ans, années | 2 863 ms, 33 264 requêtes, 376 blocs | 542 ms, 717 requêtes, 338 blocs |
| FC, 2024, mois | 525 ms, 6 709 requêtes, 78 blocs | 157 ms, 123 requêtes, 39 blocs |
| FC, janvier 2024, jours | 51 ms, 591 requêtes, 8 blocs | 17 ms, 35 requêtes, 4 blocs |
| Retour au résumé année | 712 ms, 99 requêtes, 0 bloc | 691 ms, 99 requêtes, 0 bloc |
| Filtre « poids » | 982 ms, 99 requêtes, 0 bloc | 1 001 ms, 99 requêtes, 0 bloc |

L'ouverture froide, le retour et le filtre ont le même nombre de requêtes. La navigation annuelle est le chemin qui change. Il reste 338 lectures de blocs. Les tas mesurés sont des extrémités, pas un pic.

Le test vérifie les comptes, les unités bpm, kg et count, l'absence du jour manquant, le total de pas vérifié y compris le 26 octobre 2025, une exclusion qui diminue le compte sans effacer l'original, et la réouverture (clé, heure, provenance, instant d'import, nombre du poids). Le JSON du champ peut être la forme canonique du stockage.

`HealthHistoryPlatform2027Test` 7/7 : deux sources, jour absent, correction pendant l'agrégation, annulation. `HealthDenseHistory2027Test` 3/3. `HealthPlatformPerformanceTest` 5/5. `HealthFineSessionPerformanceTest` 3/3. JDK 17, vérification stricte, hors ligne.

SQLCipher Android 4.19.0 n'est pas exécuté. L'AAR ne contient que des bibliothèques JNI Android. Aucun temps Galaxy.

`HealthSyncTest` : 4/4 au commit précédent. Phrases du moteur sur faits synthétiques. Pas un téléphone. Non rejoué dans ce commit.

L-ML-09 `321195f` n'est pas copié. L-ML-10, code `525746d`, tip `cc71eb7`, non plus. Aucune APK.
