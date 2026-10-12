# Gate final Run52 — refonte produit 0.45.0 / 55

## Résultat

Un seul dispatch `build-preview.yml`, sans Release ni tag, source
`05d18d33dc2baf83b0e67009f6b9211836bd8191`, arbre
`0d4057fe2e7be6cf32d7a5ee60dc38820f41fa73`.
[Run52 / 37238080713](https://github.com/paulhug/programme-sport/actions/runs/37238080713)
réussi en **28 min 19 s**, tentative 1, job `111541110578`, terminé le 4 octobre 2026
à **22:24:44 UTC**. Aucun défaut CI à corriger, aucun rejeu, aucune reconstruction documentaire.

La source finalisée comprend les cinq espaces, les visualisations partagées, la lecture Santé
historique avec provenance, les parcours Entraînement/Progrès, le trek par tronçons et le contexte
Assistant choisi explicitement. Les corrections et critiques Run51/0.43 restent conservées.

## Preuves de tests

Le gate CI a exécuté toutes les suites sur checkout propre, avec dépendances vérifiées strictement
et cache de build désactivé. Aucun test échoué, en erreur ou ignoré.

| Module | Tests |
|---|---:|
| domain-model | 83 |
| engine-core | 894 |
| content | 3 |
| connectors | 118 |
| data-local | 30 |
| app-ui | 644 |
| **Total** | **1772** |

Les 12 contrôles statiques et 11 tests Python ont réussi. Le gate Gradle complet a duré
17 min 3 s ; lint Preview, assemblage et inventaire 10 min 22 s. Les avertissements conservés
n’ont pas été masqués ni utilisés comme prétexte à un chantier supplémentaire. Les annotations
CI de dépréciation des actions et de future image Ubuntu ne sont pas des échecs de ce run.

Le résultat local antérieur était composé d’un passage complet et de corrections ciblées ;
il ne remplace pas cette preuve CI propre. Rapport de toutes les suites :
`../evidence/samsung-run52/final-ci-tests.json`.

## Octets effectivement livrés

Fichier **Programme-Sport-0.45.0-Run52.apk**, **94 728 717 octets**, SHA-256
`d7136a9a4e3593ba1c4b8d2ea0d5c245fb223e5a5a27588aefb7eb0e5a877238`.
Il est identique au fichier canonique CI `Programme-Sport-0.45.0-Samsung-recette.apk` ; seul le nom change.

Artefact privé `11317011539`, ZIP **39 489 573 octets**, digest GitHub et digest du téléchargement
identiques : `9490f59d3a935a0ba8fffe119abd22d6405b9478fbf1dd1174c9ae55ee02945c`.
Expiration de l’artefact GitHub le 7 octobre 2026 à 22:24:34 UTC. Un seul APK dans le ZIP.

Revérifiés sur les octets téléchargés : SHA256SUMS, intégrité ZIP/CRC, version **0.45.0 / 55**,
package `com.programmesport.adaptive.preview`, minSdk 34 / targetSdk 37, source-sha et source
embarquée dans `classes3.dex`, signature v3, signataire unique, alignement ZIP 16 KiB,
audit **22/22**, **45 définitions de classes DEX** réelles (SDK/transport/archives et produit Run52).
Certificat historique : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

Rapports : `../evidence/samsung-run52/delivered-apk.json`, `delivered-apk-security.json`,
`delivered-components.json`, `downloaded-signature.txt`, `ci-run.json`.

## Cycle de vie du SDK et de la clé

SDK Samsung officiel 1.1.0, **501608 octets**, SHA-256
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`, vérifié par le runner
à 21:56:35 UTC avant compilation. Seul le pointeur privé existant a été réapprovisionné,
puis neutralisé après cette lecture à `DISABLED_AFTER_SDK_VERIFIED_RUN_37238080713`.
La confirmation GitHub « Secret updated » a été constatée. Clé et AAR éphémères nettoyés
par le runner. Secrets Preview et RELEASE_TOKEN inchangés. Aucune suppression serveur du blob promise.

## Limite et prochaine action

**Codé, compilé, testé en CI, signé et vérifié ; pas encore recetté sur Galaxy.** Les preuves
synthétiques ne valident pas l’archive privée, l’IPC Samsung/HC, le Keystore matériel, l’arrêt
réel du processus, les cartes en mode avion ou la praticabilité du trek. Le probe public de
cinq tronçons prouve la géométrie retournée, sans inventer d’altitude ou de garantie de terrain.

Installer en mise à jour, sans désinstaller ni effacer les données, puis suivre la
[recette complète Run52](RECETTE-RUN52.md). Attendre le retour du propriétaire avant un nouveau cycle.
