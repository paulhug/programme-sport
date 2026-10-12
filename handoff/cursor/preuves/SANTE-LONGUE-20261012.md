# Preuve — archives Santé longues — 12 octobre 2026

Branche d'assemblage : `cursor/android-convergence-2027`, commit `6fc4c8d1e5406053cd45f1a23249925482794133`. Ce dossier ne contient pas le code.

Test exécuté : `HealthLongArchive2027Test`, 2 méthodes, 0 échec. JDK 17, `--dependency-verification=strict`, Robolectric SDK 34, SQLite du framework. Pas SQLCipher, pas ART, pas Galaxy.

Archive synthétique du 1er janvier 2021 au 31 décembre 2025. Familles : FC fine (deux sources), FC au repos, SpO₂, poids, pas, fenêtre de sommeil, VFC. Le 15 juin 2023 manque pour le repos, les pas et le sommeil.

| Lecture | Temps | Requêtes | Blocs bruts |
| --- | ---: | ---: | ---: |
| Résumé année, ouverture froide | 1 852 ms | 1 784 | 337 |
| FC, cinq ans, années | 2 863 ms | 33 264 | 376 |
| FC, 2024, mois | 525 ms | 6 709 | 78 |
| FC, janvier 2024, jours | 51 ms | 591 | 8 |
| Retour au résumé année | 712 ms | 99 | 0 |
| Filtre « poids » | 982 ms | 99 | 0 |

Les tas mesurés sont des extrémités, pas un pic. Le premier progrès de l'ouverture froide est à 1 161 ms : c'est un progrès d'index.

Le test vérifie les comptes, les unités bpm, kg et count, l'absence du jour manquant, le total de pas vérifié y compris le 26 octobre 2025, une exclusion qui diminue le compte sans effacer l'original, et la réouverture (clé, heure, provenance, instant d'import, nombre du poids). Le JSON du champ peut être la forme canonique du stockage.

`HealthSyncTest` : 4/4. Phrases du moteur sur faits synthétiques. Pas un téléphone.

L-ML-09 `321195f` n'est pas copié. Aucune APK.
