# Checkpoint 42 — départ volontaire et faits de préparation Outdoor

Mission : poursuivre CV-OUTDOOR-1/5/6, sans deuxième GPS, routeur, journal ni modification des données historiques. Parent de développement : `ec1372e7017019ad23cb7d9e9f64c64d4f6cf380` (Santé, qualification distincte ouverte). Le SHA de ce lot est celui du commit qui porte ce checkpoint et de la PR #112.

## Changements réels

- Réception sélective Claude `dabe4ec655cea975d9e5e496c67b638244375ab7` : `OutdoorStart2027.kt` (blob `26fefc8d2dd6ce597c20d0780d26141e9c29f491`), `RouteFigures.kt` (`842fb5792ff618517b82cde0d950a2dc94910de3`), adaptation de `OutdoorPreparation.kt` et des seuls faits de `OutdoorRoute.kt`. Pas de fusion de branche ni de ressource graphique.
- `OutdoorRecordingPanel` présente la feuille réelle « Commencer la sortie ». Le choix déclaré est transmis au service existant : Marche n'est plus transformée silencieusement en Randonnée. Le parcours confirmé est retenu pendant le retour des autorisations. Sans parcours, aucun type caché ne permet de démarrer. Annuler n'envoie aucune commande.
- Depuis `RoutePlanner`, le même point d'entrée permet « Suivre sans enregistrer » ou « Enregistrer ». Le retour à la sortie garde la carte existante ; le suivi seul n'appelle jamais le service d'enregistrement. La reprise d'un enregistrement garde sa confirmation distincte.
- Les faits et « Avant de partir » partagent la lecture canonique `OutdoorUse`/`GeoFidelity`, conservée avec l'identité du parcours et calculée hors du fil principal. Les causes `GeoCause` prennent priorité sur les mots du moteur. La durée se présente arrondie avec son incertitude, sans réécrire sa valeur exacte. Aucune heure limite sur une durée incertaine ; garde `OutdoorReception` existante conservée.
- « Estimer en marche » sélectionne le mode Marche et ramène aux paramètres pour un recalcul volontaire ; aucun appel réseau caché. Les durées inconnues et les trous de relief demeurent inconnus.

## Vérification

Tests écrits : `OutdoorStartHostJourneyTest` (3 cas : choix explicite/annulation, identité/type exacts dans la commande, suivi volontaire sans service) et `RouteFiguresTypedReceptionTest` (5 cas : marche justifiée, vélo incertain, causes distinctes, priorité des causes typées sur les textes, ancienne durée non justifiée). Tests existants de départ/enregistrement conservés et adaptés au composant livré. La fixture de lumière justifiée le dit explicitement ; les contre-tests d'incertitude restent séparés.

À l'écriture de ce checkpoint, **aucun nouveau test Kotlin n'est encore exécuté**. Commandes de réception inscrites au workflow ciblé :

```
./gradlew :experience-2027:test --tests '*RouteFiguresTypedReceptionTest' --tests '*OutdoorPreparationTest' --tests '*OutdoorRouteTest' --tests '*OutdoorReceptionTest' --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:testDebugUnitTest --tests '*OutdoorStartHostJourneyTest' --tests '*OutdoorRecordingJourneyTest' --tests '*OutdoorOutingHost2027Test' --tests '*OutdoorUse49JourneyTest' --tests '*OutdoorRoute2027JourneyTest' --dependency-verification=strict --no-daemon --console=plain
```

Contrôles locaux réellement exécutés : construction du registre (72/72 décisions, 371 références), chaîne CI et auto-déclenchement (15 workflows, aucun écart). Ce sont des contrôles Python/statiques, pas des tests Android. Le manifeste épingle tous les blobs reçus et adaptés.

La première tentative Santé du run `39330003536` s'est arrêtée à la vérification stricte d'un POM Kotlin, avant compilation. Un seul nouvel essai du même SHA a été demandé, sans modifier les dépendances ni leurs empreintes. La campagne native du run `39327379494` est maintenant terminée : 33 cas bibliothèque, 9 plateforme et deux lecteurs après arrêt forcé, tous verts (reçu `40-NATIVE-KVM-RESULTAT.json`). Elle porte `b1299d308ef2b87d8fb55954085a106db09e8ef1`, pas ce lot. Ses résultats ne lui sont pas attribués.

## Réception restante

À qualifier sur ce SHA : compilation stricte, ciblés Santé et Outdoor, puis gate hôte consolidé. Restent à recevoir : étapes Claude avec commandes réelles, fiche canonique/retour à la trace, finitions de prescriptions/Assistant. Samsung officiel absent et Galaxy/GPU/voix/batterie non validés. Aucune APK utilisateur, Preview, Release ou fusion.

Prochaine action : exploiter le résultat du job hôte ciblé, corriger les défauts démontrés, poursuivre les lots indépendants et transmettre le SHA figé à Oki. Une intégration Git ne vaut pas réception fonctionnelle.
