# Requalification du checkpoint 42 — composition et volume

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/session-on-demand-bf5f`.
Samsung vérifié, inchangé : `8ea55f035e3aa24d188e99b62f61f68bc4f4de77`.
Sport Lab `mistral/sport-2027` vérifié : `7bc37428073c165ae8539548c6836a835627c7c2`.
Checkpoint Mistral : `docs/evidence/mistral-sport/CHECKPOINT-42-COMPOSITION-ADAPTATIVE.md`.
Lot précédent : `docs/evidence/cursor/SEANCE-A-DEMANDE-41-20261014.md`, publication `d85b477043f99a5c69d7c03680312c1b757912bd`.
Commit de cette requalification : `1de2e34915ed36a6b14c6786c5dc154c91800963`.

Ce lot n'est pas admis sur Samsung. Le chronomètre vise souvent la durée demandée. Le volume produit sans historique n'est pas une séance prudente.

## Mission

Remplacer `SessionOnDemand.kt` et `SessionOnDemandTest.kt` par le checkpoint 42. Conserver le raccord, les trois contre-épreuves et l'absence d'écriture. Compter les tests réellement exécutés. Relever les doses de 20, 45, 90, 120 et 180 minutes, puis les limites entre 10 et 180. Ne pas changer les plafonds.

## Raccord

`estimateMains(mains, capOf)` ne compile pas : le nom nu d'une fonction locale est un appel, pas une référence. Remplacé par `::capOf`. Aucune dose, aucun passage, aucun filtre modifié par ce raccord.

## Tests exécutés

Java Gradle 21, toolchain Java 17.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :engine-core:test \
  --tests com.programmesport.SessionOnDemandTest \
  --tests com.programmesport.SessionOnDemandQualificationTest \
  --tests com.programmesport.SessionOnDemandBridgeTest \
  --tests com.programmesport.SessionOnDemandVolumeTest \
  --tests com.programmesport.EngineTest \
  --tests com.programmesport.CoachCycle029Test
```

BUILD FAILED. 99 tests, 3 échecs.

La source contient 31 méthodes `@Test`. Gradle en a exécuté 31, pas 29.

- `SessionOnDemandTest` : 31 tests, 1 échec. `active pain removes every concerned step including warmup without inventing a variant` échoue à la ligne 415 : `blockers` n'est pas vide.
- `SessionOnDemandQualificationTest` : 3 tests, 0 échec. Les deux retraits trop larges et la durée dite sont corrigés sur ces cas.
- `SessionOnDemandBridgeTest` : 3 tests, 0 échec.
- `EngineTest` : 37 tests, 0 échec.
- `CoachCycle029Test` : 21 tests, 0 échec.
- `SessionOnDemandVolumeTest` : 4 tests, 2 échecs. Le relevé et l'absence de matériel réintroduit passent. Le volume sans historique et le complément d'épaule échouent. Ces deux échecs constatent le moteur ; les plafonds n'ont pas été changés.

## Doses force, sans historique

Durée de séance : `Coach.estimateMinutes` sur le plan entier. Les minutes par bloc sont estimées à part et arrondies chacune vers le haut : leur somme dépasse un peu le total. Charges : poids du corps, RIR du catalogue, aucune exposition. Aucun tirage. Échauffement 6 min et retour au calme 5 min, non gonflés. Le travail principal absorbe le temps.

| demandé | calculé | écart | échauffement | travail | tronc | mobilité | calme | passages | séries max | répétitions wall_pushup / squat / bridge / calf |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 20 | 20 | 0 | 6 | 6 | 3 | 1 | 5 | 1 | 2 | 12 / 16 / 10 / 16 |
| 45 | 45 | 0 | 6 | 28 | 5 | 3 | 5 | 1 | 5 | 30 / 40 / 50 / 80 |
| 90 | 90 | 0 | 6 | 73 | 5 | 3 | 5 | 3 | 14 | 84 / 112 / 130 / 208 |
| 120 | 119 | 1 | 6 | 102 | 5 | 3 | 5 | 4 | 19 | 114 / 152 / 190 / 288 |
| 180 | 127 | 53 | 6 | 110 | 5 | 3 | 5 | 4 | 20 | 120 / 160 / 200 / 320 |

Le catalogue demande 2 séries : pompe au mur 6, squat 8, pont 10, mollets 8 de chaque côté. À 20 minutes, le pont et les mollets sont réduits à 1 série. À 45 minutes, les quatre passent à 5 séries, et `side_plank` puis `thoracic` sont ajoutés. La notice dit « séries portées de 2 vers 5 ». À 90 minutes, trois passages. À 120 et 180, quatre passages, séries poussées jusqu'au plafond catalogue + 3. Les mollets cumulent 320 répétitions en comptant les deux côtés. Six séances récentes de squat ne changent pas cette dose de 180 minutes : 20 séries et 160 répétitions restent prescrites.

Avec une exposition récente de pompes et de tractions, 90 minutes produisent quatre passages : 11 séries de pompes (66 répétitions) et 11 séries de tractions (33), plus quatre passages de squat, pont et mollets. Huit étapes sont difficiles. La charge reprise est le poids du corps de l'exposition, pas un kilo inventé.

Qualités à 45 minutes sans historique : poussée et tronc (`wall_pushup`), jambes et tronc (`squat`, `bridge`), mollets, gainage (`dead_bug`, `side_plank`), mobilité. Pas de tirage. La notice le dit.

## Limites entre 10 et 180

Balayage minute par minute, force, sans historique.

- 10 à 15 minutes : refus. Le message dit qu'il faut au moins 14 minutes. 14 et 15 minutes sont pourtant refusées avec le même message. La première séance produite est 16 minutes.
- Le nombre de passages n'augmente pas avec la durée. 22 minutes a 2 passages, 23 minutes en a 1. 25 minutes en a 3, 26 minutes en a 1. 57 minutes en a 4, 58 minutes en a 2. Le moteur garde le couple passages/séries le plus proche sous le budget, pas une progression stable.
- À partir de 127 minutes demandées, la séance reste à 127 minutes, 4 passages et 20 séries du même exercice. L'écart est nommé. Le volume pour atteindre ce plafond est déjà le maximum.

## Complément ajouté après la douleur

Douleur d'épaule active, force 45 minutes. `filterPain` retire `wall_slide` et `wall_pushup`. `compose` ajoute ensuite `side_plank` (épaule, dos, hanche) et `thoracic` (dos, épaule), sans repasser le filtre. `stepSafetyErrors` répond `Sécurité : Restriction active : Épaule` et la proposition entière tombe. Squat, pont et mollets, compatibles, ne sont pas proposés. Le test de Mistral et la contre-épreuve échouent sur ce point. Le validateur n'a pas été affaibli.

Les compléments actuels n'ont pas de matériel. Une séance sans équipement confirmé ne réintroduit pas d'exercice à matériel. Cette contre-épreuve passe.

## Autres disciplines

- Course : un seul intervalle facile, durée `(budget - 18) minutes`, plancher 5 minutes. 20 minutes est refusée, minimum annoncé 22. 45 → 44 (travail 27 min). 90 → 89 (travail 72 min). 180 → 179 (travail 162 min), même sans course observée. Ce n'est pas une composition par passages : c'est l'allongement d'un seul bloc.
- Mobilité : le template du catalogue, toujours 19 minutes, pour 20, 45, 90 et 180. L'écart est nommé. Aucune composition.
- Calisthenics : le même squelette et le même `compose` que la force. 20 et 45 minutes produisent les mêmes doses. Pas de composition propre.

## Corrections à renvoyer à Mistral

1. Sans historique, ne pas remplir l'horloge en portant 2 séries à 5 ni en répétant jusqu'à quatre fois les mêmes exercices. Les doses chiffrées ci-dessus sont le défaut. Une séance plus courte dite honnêtement vaut mieux. Le plafond nouveau est une décision de Mistral.
2. Filtrer les compléments avec les mêmes règles de douleur et de matériel. Si `side_plank` ou `thoracic` touche une zone active, les omettre et garder la séance compatible. Ne pas affaiblir `stepSafetyErrors`.
3. Le minimum annoncé au refus doit être un budget qui réussit. Aujourd'hui le message dit 14 minutes, et 16 est la première durée acceptée.
4. Un minute de plus ne doit pas retirer des passages si les passages sont un choix d'entraînement.
5. La course allonge un seul footing jusqu'à 162 minutes sans historique. La mobilité reste un template de 19 minutes. Le calisthenics recopie la force. Ces limites sont documentées, pas réécrites ici.

## Non exécuté

Pas de gate des neuf modules. Pas d'instrumentation. Pas de Galaxy. Pas d'APK. Pas d'écran « Changer ma séance ».

## État

- Moteur 42 : compilé après `::capOf`. 30 des 31 tests du moteur passent. Le volume et le complément d'épaule échouent.
- Raccord Android : vert sur JVM.
- Interface : non intégrée.
- Galaxy : non vérifié.
- Samsung : non avancé. Il reste `8ea55f035e3aa24d188e99b62f61f68bc4f4de77`.

## Suite

Mistral tranche le volume sans historique, le complément filtré trop tard, le minimum annoncé et la stabilité des passages. Ensuite rejouer les 31 tests, les 3 contre-épreuves et le relevé de doses. L'admission attend un volume prudent, pas seulement un chronomètre exact.
