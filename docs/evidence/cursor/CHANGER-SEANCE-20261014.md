# Changer ma séance — raccord au moteur qualifié

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Branche : `cursor/session-change-bf5f`.
Base Samsung au départ : `cb42826feff17578a5e6b09bf296025abe14ecc4`.
Moteur : Sport Lab 44, `34e2882b11b28fcaa6728db7a98c2c3d37ffe2a1`, déjà requalifié sur PR #66 (`ec57eea695ca401d1ee2154b6876fb75e4898c5a`).

`SessionOnDemand.kt` est recopié tel quel. `PlateauResponse.kt` l'accompagne, inchangé : le filtre de douleur du moteur l'appelle, et ce fichier n'était sur Samsung que par la branche isolée. Le déchargement de plateau n'est pas branché au bouton. Aucune règle de volume n'est réécrite.

## Parcours

Le bouton « Changer ma séance » ouvre une feuille branchée sur `SessionOnDemandBridge`. L'appui long garde les réglages du jour.

- Sports déjà listés par l'application. Musculation (deux types réels : musculation et calisthenics), course et mobilité sont proposés. HYROX, natation, vélo, escalade, marche, marche chargée et autre activité restent visibles et inactifs, avec la raison que le moteur ne les propose pas.
- Un type par discipline du moteur : « Séance proposée par le moteur ». Pas de full body, haut ou bas du corps.
- Durée libre de 10 à 180 minutes. Les valeurs 20, 45, 60 et 90 restent des raccourcis, pas une limite.
- La durée affichée est `estimatedMinutes`. Si elle diffère du budget, la notice du moteur et la ligne de budget le disent.
- Matériel : seulement les noms du catalogue portés par les étapes. Notices et bloqueurs : le texte du moteur.
- « Voir la séance » et « Garder la séance prévue » n'écrivent pas. « Commencer » appelle `AppModel.startOnDemand`, qui exige un départ vierge déjà accepté, puis le démarrage existant. Les objectifs et le programme ne sont pas modifiés.

## Tests exécutés sur cette branche

Java Gradle 21, toolchain Java 17, `--no-daemon`.

Moteur, `:engine-core:test`, BUILD SUCCESSFUL en 38 s. 49 tests, 0 échec : SessionOnDemandTest 39, Qualification 3, Volume 4, Bridge 3.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.SessionChangeTest \
  --tests com.programmesport.adaptive.SessionChangeSheetTest
```

BUILD SUCCESSFUL en 1 min 47 s. 7 tests, 0 échec. SessionChangeTest 5 (0,187 s), SessionChangeSheetTest 2 (7,183 s). La feuille accepte 75 minutes, affiche la durée estimée, laisse la natation inactive, refuse 5 minutes sans bouton Commencer, et le retour n'appelle pas le démarrage.

`:experience-2027:test --tests com.programmesport.experience.today.TodayInteractionTest` : 7 tests, 0 échec, 0,13 s. Le réducteur des réglages n'a pas changé de comportement.

## Samsung

Fast-forward de `origin/chatgpt/samsung-health-android-043` : `cb42826feff17578a5e6b09bf296025abe14ecc4` → `db13d62107f7b9136bd5cd28163b70fe57d5f5cf` (PR #80). Ce paragraphe suit ce commit et est avancé de la même façon. `main` n'est pas touché.

## Limites

Pas d'instrumentation Android de cette feuille. Pas de Galaxy. Pas d'APK. Pas de Release.

Pour une force sans historique, 10 à 15 minutes sont refusées avec l'annonce « au moins 20 minutes », alors que 16 minutes se compose. Le minimum annoncé réussit. Ce n'est pas un volume gonflé. À revoir par Mistral si le plancher doit être le plus petit budget qui réussit.

La consultation tenue à l'écran disparaît si la feuille est fermée par le geste système : rien n'est écrit. Une séance déjà en cours ou un repère ouvert suspend la demande, comme le pont.
