# Banc C3 synthétique

`demos.json` conserve les cinq premières demandes structurées C1, leurs requiredScopes et l'empreinte du corpus. « Grand écart facial » est l'intitulé de la mission ; les facettes abduction/flexion de C1 sont conservées sans réannotation. Aucune phrase n'est analysée et aucun chiffre d'événement n'est généré.

Depuis la racine du dépôt, avec les JDK/SDK/Gradle configurés :

```sh
./gradlew :engine-core:test --tests '*CandidateCapacity*Test'
```

Les fixtures Kotlin sont dans `CandidateCapacityFixtures.kt`, les discriminants dans `CandidateCapacityReaderTest.kt` et les deux exports dans `CandidateCapacityBenchTest.kt`. Sorties : `engine-core/build/reports/chemin-c3/{demos,performance}.json`. Rapports de réception et commandes d'environnement exactes : `docs/evidence/chemin-c3-20261030/`.

La politique temporelle de sept jours est une fixture de test étiquetée SYNTHETIC_TEST_ONLY. Aucun registre C0 n'est modifié pour rendre un scénario vert. Les demandes de démonstration conservent volontairement leurs périmètres non enregistrés : les indicateurs sont montrés, les capacités non démontrées restent inconnues, et les questions de chemin différées. Le banc ne produit aucun programme.
