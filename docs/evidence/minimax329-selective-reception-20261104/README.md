# PR329 — réception sélective déjà présente, contrôle du4novembre2026UTC

[PR329](https://github.com/paulhug/programme-sport/pull/329) réellement lue ouverte au HEAD `27532d28ccf515b360604a9e42a5ac46b46ae92f` ; dix fichiers changés. Cible examinée : `2c96ba73af31b3941ed3b3ffa0ba97180d1a8bb6`. Mandat [6644397394](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6644397394). **Aucun code fonctionnel manquant établi ; ne pas fusionner cet ancien HEAD.** Deux fichiers conservent exactement leur blob PR ; huit portent les adaptations reçues depuis, notamment la vraie ouverture d’aperçu et ses gardes d’admission. Aucun brouillon incomplet `core9f979fae` n’est importé.

## Contrat durée et validation

Demande30/45/60min, estimation affichée et durée observée restent distinctes. `PlanDurationPresentation` additionne travail (répétitions/tempo, durée ou distance/allure), côtés déclarés, repos entre séries et installation/transitions ; échauffement et retour au calme restent dans le plan. `Coach.estimateMinutes` reste la durée de composition, pas une mesure. Les secondes par bloc partitionnent exactement le total ; les minutes affichées par bloc sont des approximations indépendantes, dont la somme peut différer du total arrondi.

La durée observée vient uniquement des compteurs monotones `SessionTime`, après clôture valide et sans anomalie ; PAUSED est retiré. FINISH/ABORT accumulent le dernier segment avant clôture, la lecture fermée n’ajoute pas de temps après fin. Une origine absente ou incertaine reste inconnue (`null`), jamais zéro ni une estimation. Les charges servent à comparer les doses ; elles ne déterminent pas le chronomètre.

Les trois phrases PR plus longues ont été remplacées par «environ…en tout», sans retirer les deux nombres demande/estimation ni la cause moteur pertinente. Aucun manque fonctionnel de compréhension P4 établi : lire/changer de durée reste sans écriture ; ouvrir l’aperçu ne démarre rien. Le départ courant garde le Plan complet, l’identité typée `next-sport`, la preuve volatile de revue, la relecture du moteur et le CAS journal ; une preuve absente/périmée ne doit pas retomber sur une autorité de planning. Remplacer les fichiers courants par ceux de l’ancienne PR ferait perdre ces adaptations.

## Pins des dix fichiers

Pour chaque ligne, **le blob cible2c96 est également exactement celui de la source qualifiée E07** `e07da8e4f65636fec6c68123c439e226a371013f`. Identité des fichiers ne signifie pas full frais2c96 ni preuve de toutes ses autres dépendances.

| Fichier | Blob PR329 | Blob cible2c96 = E07 |
|---|---|---|
| `app-ui/src/main/kotlin/com/programmesport/adaptive/NextSportSession2027.kt` | `dfc419d6be45eb70550d5184573e0d45adbd4017` | `da686aefff4c753e3c2576511d4ffbe8ceb49596` |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/Training2027Host.kt` | `7006c5d7e66c3e26508ed6163bbe229b346c36ae` | `d5fcfffd7b3742a4965883217532ffb7dac934f0` |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingPages2027.kt` | `261e018d5a5f5501e2541616b5200f8d996d55d3` | `de914a9468401e544addb0e57ca0a11ae843353a` |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/NextSportSessionJourneyTest.kt` | `d9fc52c81b26c82a4bec4a439a7ac0c6292ab1b3` | `0c7e7059b0a79f23a6a5e541d571d7b12e221710` |
| `engine-core/src/main/kotlin/com/programmesport/NextSportSession.kt` | `14661bfe79686bbc7d86132c7f74beb29305c172` | `785e921ea4f27738359a107ace24af522d4fc9a1` |
| `engine-core/src/test/kotlin/com/programmesport/NextSportSessionTest.kt` | `d4eb085926ce5a0d95c17ebb2a490411bf2970fb` | `62393d9b7a9df178abf559341e458cbda4f1d12b` |
| `experience-2027/src/main/kotlin/com/programmesport/experience/training/NextAfterSession.kt` | `35843cb9e685d051bb35463fdf85fc87900a0773` | `35843cb9e685d051bb35463fdf85fc87900a0773` |
| `experience-2027/src/main/kotlin/com/programmesport/experience/training/NextAfterSessionBinding.kt` | `d7e019436ada0da49bb742fc42136d7904baaf90` | `d7e019436ada0da49bb742fc42136d7904baaf90` |
| `experience-2027/src/main/kotlin/com/programmesport/experience/training/NextSportSessionBinding.kt` | `9b06b6a73b4728b6cd72ca66cf8fe462827bf023` | `26184eeae6777b33bb5a1a557a489dfc8cffa55c` |
| `experience-2027/src/test/kotlin/com/programmesport/experience/training/NextSportSessionBindingTest.kt` | `bd9cb4fd6041abacf91484926bb0fba5c281c408` | `043a3a48b3873009df1592b4e7e4a1b9bdf8c1f3` |

## Preuves reçues et contrôle distinct

[Full E07](../final-e07-full-20261104/README.md), archive `e07-full-6692-evidence.tar.gz` SHA256 `c062bba5c8929ac1e6be7ed62fac066e211a6382db7c1638b48e79c363ab1de2`. XML originaux relus dans cette archive : `NextSportSessionTest`15/15, `NextSportSessionBindingTest`13/13 et `NextSportSessionJourneyTest`7/7, chacun0échec/erreur/ignoré. Ce sont35cas du même full6692, pas35nouveaux cas à additionner. Aucun rejeu Gradle pour ce reçu.

Contrôleur indépendant : agent D/Journeys, revue sources durée/P4 favorable bornée, reçue dans `/workspace/finishing-peer-reviews-20261105/review.json` ; aucun nouveau test revendiqué par le contrôleur. La sonde exploratoire imposant l’égalité des minutes arrondies a été écartée comme oracle incorrect, sans modification produit : le contrat exact porte sur les secondes.

Aucune exécution native/appareil du parcours PR329, mesure physique de durée, APK, autostart ou nouveau visa acquis ici. Aucun merge de la PR, modification de politique sportive ou de vision Claude. Les résultats physiques carte et les travaux D51 restent des réceptions séparées.
