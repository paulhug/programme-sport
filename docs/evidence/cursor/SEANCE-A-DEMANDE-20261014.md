# Séance à la demande : moteur compilé, raccord hôte, recette Full Body non qualifiée

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/session-on-demand-bf5f`.
Commit du moteur et du raccord : `4eb4f1d5a3cf0a878598cb1561576cba2fbb3f47`.
Samsung distant vérifié au début : `802f418132c798df0c358688d1fc136e9e803097`.
La correction Santé déjà qualifiée est maintenant admise : Samsung `8ea55f035e3aa24d188e99b62f61f68bc4f4de77`. Elle n'est pas refaite ici.
Source Mistral : `paulhug/programme-sport-lab` PR #4, commit `8c5f4c0bf995026b6c13b3b28d6d2e37499bab46`.
Checkpoint Mistral : `docs/evidence/mistral-sport/CHECKPOINT-40-SEANCE-A-DEMANDE.md`.

Ce lot n'est pas admis sur Samsung. La recette « course prévue → Full Body 45 minutes → séance complète » ne produit pas de séance.

## Mission

Importer uniquement le moteur de séance alternative, le compiler sur le pack du produit, exécuter ses 21 tests, préparer le raccord vers les faits locaux, et ne pas écrire dans le journal. Ne pas fusionner le reste de la PR #4. Ne pas modifier les règles métier de Mistral. Ne pas dessiner « Changer ma séance ».

## Produit

Moteur importé tel quel, plus un raccord de langage : `toLowerCase()` est une erreur de compilation du produit, remplacé par `lowercase(Locale.ROOT)`. Aucune charge, aucun budget, aucune sécurité, aucun modèle de données changé.

`PlateauResponse` est importé en entier parce que `substitution` est appelé par le moteur. `deload` n'est pas branché et n'a pas été qualifié à part.

`SessionOnDemandBridge` reprend la sélection déjà utilisée par l'application : activités observées seulement, objectifs d'entraînement résolus, matériel du catalogue recouvert par le matériel enregistré, direct si une séance ou un benchmark est ouvert. La bascule « refusé aujourd'hui » est fournie par l'appelant ; elle n'est pas lue dans le journal. Les états d'hôte PROPOSED, ACCEPTED et REFUSED sont tenus en mémoire. ACCEPTED n'existe qu'après `SessionOnDemand.accept` sur une proposition encore acceptable. Accepter ne change pas l'état moteur d'origine, qui reste PROPOSED. Refuser appelle `decline`. Aucune activité, aucune séance et aucun objectif ne sont persistés.

## Diagnostic pour Mistral Sport Lab

Les 21 tests ont été exécutés sur le pack du produit. 10 échouent. La cause observée n'est pas un écart de signature.

Recette centrale, matériel du catalogue confirmé, aucune activité observée, objectif course :

`Sécurité : Référence spécifique à construire : Pompes au sol`
`Sécurité : Référence spécifique à construire : Tractions pronation`

Le plan est assemblé (pushup, squat, pullup, bridge, poids du corps et RIR dits) puis entièrement refusé. `strengthTemplate` copie le premier MAIN de `push` et de `pull`. Ces étapes sont `hard: true` dans `base-fr.json` au commit `8c5f4c0` (lignes 13614 et 13883 du lab, mêmes drapeaux dans le produit). Le `Plan` assemblé laisse `calibration` à faux. `Engine.stepSafetyErrors` refuse alors toute étape difficile sans exposition MAIN de cet exercice sur 28 jours. `propose` transforme cette erreur en bloqueur et renvoie `plan = null`.

Les neuf autres échecs sont le même refus, ou un refus voisin :

- Sans matériel, ou demande au poids du corps : `pullup` est retiré, `pushup` reste difficile, le refus « Pompes au sol » efface le plan attendu.
- Douleur d'épaule : `pushup`, `pullup` et `side_plank` sont retirés. `wall_slide` (échauffement, zones épaule et dos) n'est pas substitué. `stepSafetyErrors` renvoie `Sécurité : Restriction active : Épaule` et la proposition entière tombe. Le test attend un plan amputé.
- Récupération : le test attend une séance sans étape `hard` et une notice « suspendu ». Le code, s'il passait la sécurité, refuse toute la demande dès qu'une étape difficile sert un objectif dont la récupération suspend le travail difficile. Il ne retire pas ces étapes. Le commentaire du test et le catalogue se contredisent : la recette centrale exige `pushup` et `pullup`, le test de récupération exige qu'aucune étape ne soit difficile.

Trois questions restent à Mistral, sans correction silencieuse ici :

1. Une demande Full Body de 45 minutes sans historique doit-elle sortir une séance, et comment la règle « référence à construire » s'applique-t-elle aux étapes difficiles des templates `push` et `pull` ?
2. Une douleur qui retire des exercices principaux doit-elle laisser la séance, ou un échauffement encore sur la zone doit-il tout refuser ?
3. Une récupération qui suspend le travail difficile doit-elle refuser la demande, ou retirer les étapes difficiles et le dire ?

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt`
- `engine-core/src/main/kotlin/com/programmesport/PlateauResponse.kt`
- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemandBridge.kt`
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt`
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandBridgeTest.kt`

Aucun schéma, aucun secret, aucune clé, aucune APK, aucun écran.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :engine-core:test --tests com.programmesport.SessionOnDemandTest
```

`SessionOnDemandTest` : 21 tests, 10 échecs, 0 erreur de compilation. BUILD FAILED. Échecs : recette Full Body, course exclue, sans matériel, poids du corps, charge historique, absence de calibration, récupération, douleur active, acceptation, arrêt partiel. Les 11 autres passent, dont mobilité 20 minutes, course à la demande, drapeau rouge, budget invalide, contexte direct, journal non écrit et états sur une mobilité.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :engine-core:test \
  --tests com.programmesport.SessionOnDemandBridgeTest \
  --tests com.programmesport.EngineTest \
  --tests com.programmesport.CoachCycle029Test
```

BUILD SUCCESSFUL.

- `SessionOnDemandBridgeTest` : 3 tests, 0 échec. La course PLANNED reste prévue, les objectifs ne changent pas, aucune série n'est inventée, l'acceptation d'un refus de sécurité ne démarre rien. Une mobilité de 20 minutes, elle, se consulte, s'accepte ou se refuse sans écriture.
- `EngineTest` : 37 tests, 0 échec.
- `CoachCycle029Test` : 21 tests, 0 échec.

## Non exécuté

Pas de gate des neuf modules. Pas d'instrumentation Android. Pas d'essai sur Galaxy. Pas d'APK. `deload` n'est pas qualifié. L'interface « Changer ma séance » n'existe pas : son placement, l'affichage des bloqueurs et le rappel « rien à rattraper » restent à Claude.

## État

- Moteur importé et compilé. Non validé : 10 tests de sa propre spec échouent sur le pack réel.
- Raccord Android validé sur JVM pour la transformation des faits, les trois états et l'absence d'écriture. Il reproduit le refus du moteur ; il ne le contourne pas.
- Interface non intégrée.
- Comportement Galaxy non vérifié.
- Samsung est à `8ea55f035e3aa24d188e99b62f61f68bc4f4de77` pour la Santé seulement. Ce lot de séance n'y est pas admis.

## Suite

Mistral tranche les trois questions et renvoie un moteur dont les 21 tests passent sur ce pack. Ensuite seulement : rejouer la recette Full Body, puis admettre le raccord sur Samsung. Après cette admission, les contrôles ciblés porteront sur la séance du jour, le journal et les objectifs. Une campagne transversale attendra plusieurs admissions, pas ce commit.
