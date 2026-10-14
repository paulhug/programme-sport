# Requalification du checkpoint 41 — séance à la demande

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/session-on-demand-bf5f`.
Samsung vérifié, inchangé : `8ea55f035e3aa24d188e99b62f61f68bc4f4de77`.
Sport Lab `mistral/sport-2027` vérifié : `b6489013e25566307c5af63d74cb13be608f321c`.
Checkpoint Mistral : `docs/evidence/mistral-sport/CHECKPOINT-41-CORRECTION-SEANCE-DEMANDE.md`.
Lot précédent : `docs/evidence/cursor/SEANCE-A-DEMANDE-20261014.md`, publication `cfad65d009f7c3e0dd9f57de374642f36d011672`.
Commit de cette requalification : `05351fdd931b771e0d84c00a98d841fc7c20d096`.

Ce lot n'est pas admis sur Samsung. Les 23 tests du moteur passent. Deux incohérences métier sont reproduites.

## Mission

Remplacer uniquement `SessionOnDemand.kt` et `SessionOnDemandTest.kt` par le checkpoint 41. Conserver le raccord et l'absence d'écriture. Ne pas réimporter la PR lab #4. Exécuter les 23 tests, puis le raccord, `EngineTest` et `CoachCycle029Test`. Contre-éprouver le retrait du travail difficile et la durée du Full Body 45 minutes.

## Produit

Les deux fichiers du commit `b648901` remplacent les versions du lot précédent. `SessionOnDemandBridge` est conservé. Son test de course prévue attend désormais une proposition, parce que le moteur en produit une, et vérifie toujours qu'aucune activité, aucune série et aucun objectif n'est écrit. Aucune interface. Aucune APK. `lowercase()` compile sans nouvel ajustement.

## Tests exécutés

Java Gradle 21, toolchain Java 17.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :engine-core:test \
  --tests com.programmesport.SessionOnDemandTest \
  --tests com.programmesport.SessionOnDemandBridgeTest \
  --tests com.programmesport.SessionOnDemandQualificationTest \
  --tests com.programmesport.EngineTest \
  --tests com.programmesport.CoachCycle029Test
```

BUILD FAILED. 87 tests, 3 échecs.

- `SessionOnDemandTest` : 23 tests, 0 échec.
- `SessionOnDemandBridgeTest` : 3 tests, 0 échec.
- `EngineTest` : 37 tests, 0 échec.
- `CoachCycle029Test` : 21 tests, 0 échec.
- `SessionOnDemandQualificationTest` : 3 tests, 3 échecs. Ce sont les contre-épreuves du contrat attendu. Elles échouent parce que le moteur ne le tient pas. Les règles n'ont pas été modifiées pour les faire passer.

## A. Récupération trop large

`filterHardWork` appelle `Coach.serves(pack, base, goal)` sur le plan entier, à chaque étape difficile.

Reproduction directe. Objectif `legs`, récupération qui suspend le travail difficile, périodisation qui ne le suspend pas. Plan : `pushup` difficile du template `push` (transferts `push` et `core`, pas `legs`) et le squat de `foundation` marqué difficile pour la sonde (le catalogue n'a pas d'autre étape difficile de jambes ; les seuls `hard` des templates sont `pushup` et `pullup`). Résultat : les deux étapes sont retirées. Notices :

- `pushup : étape difficile retirée — legs suspend le travail difficile ou spécifique...`
- `squat : étape difficile retirée — legs suspend le travail difficile ou spécifique...`

Reproduction par `propose`. Objectif jambes interrompu, squat ancien, pompes avec exposition MAIN il y a 2 jours. Les MAIN restants sont `squat`, `bridge`, `calf`. `pushup` est retiré avec la même notice, alors que ses transferts ne contiennent pas `legs`. Le test de Mistral `recovery constraints remove hard work...` reste vert : il ne vérifie que les étapes difficiles encore présentes, et il n'y en a plus.

Correctif attendu, non appliqué ici : décider le retrait avec `Coach.serves` sur un plan réduit à l'étape examinée, pas sur le plan complet. Le squat difficile qui sert `legs` part. La pompe qui ne le sert pas reste.

## B. Durée de 23 minutes non dite

Full Body 45 minutes, sans historique, objectif course. Séance produite, 0 bloqueur.

- Durée estimée : 23 minutes. `Coach.estimateMinutes` confirme 23.
- Blocs présents : échauffement, MAIN, tronc, mobilité, retour au calme.
- MAIN : `wall_pushup` (push, core), `squat` (legs, core), `bridge` (legs, core), `calf` (legs, mobility). Aucun tirage. Aucune étape difficile. `calibration` faux.
- Charges : poids du corps et RIR du catalogue, dits comme sans exposition comparable.
- La condition `estimated < budget / 2` vaut `23 < 22` à cause de la division entière. La notice de sous-utilisation n'est pas émise. Les raisons disent « 45 minutes disponibles » et ne nomment pas les 23 minutes.

Le même chemin ajoute, pour l'objectif course sans historique : « les étapes difficiles ont été retirées ». Aucune étape difficile n'était dans cette séance.

Correctif attendu, non appliqué : la séance de 23 minutes sur un budget de 45 doit porter la notice déjà écrite, qui dit la durée estimée et le reliquat non comblé. La phrase sur les étapes retirées ne doit apparaître que si une étape difficile a réellement été retirée.

## Prescription à renvoyer à Mistral

Sans historique, la séance est une prise de repères : poussée au mur, jambes, aucun tirage. C'est conforme à l'arbitrage du checkpoint 41, et ce n'est pas encore un Full Body adapté au niveau. Lorsque les expositions le permettent, `pushup` et `pullup` entrent (le test dédié des 23 est vert), avec la charge comparable déjà dite. Le budget restant n'augmente pas les séries des templates réels. Une séance de niveau pourrait utiliser ce reliquat pour des séries déjà présentes au catalogue, jamais pour des exercices inventés.

## Non exécuté

Pas de gate des neuf modules. Pas d'instrumentation. Pas de Galaxy. Pas d'APK. Pas d'écran « Changer ma séance ».

## État

- Moteur 41 : compilé, 23 tests verts, deux incohérences reproduites.
- Raccord Android : vert sur JVM, y compris course prévue, consultation, acceptation, refus, journal intact.
- Interface : non intégrée.
- Galaxy : non vérifié.
- Samsung : non avancé. Il reste `8ea55f035e3aa24d188e99b62f61f68bc4f4de77`.

## Suite

Mistral corrige le périmètre de `filterHardWork` et la notice de durée, sans contourner la sécurité. Ensuite rejouer les 23 tests et les 3 contre-épreuves. L'admission sur Samsung attend qu'elles passent.
