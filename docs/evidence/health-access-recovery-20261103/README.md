# Reprise Santé après rétablissement des accès

Base source19 `35f51ba3d20ee76656c45b367fef1780690ebcdb` ; Claude `2ccdd086` vérifié par intégrateur.
Après refus de permission ou fournisseur absent, le retour automatique non forcé attendait à tort 15 minutes : ces deux échecs avaient été enregistrés comme tentatives récentes.
Le contrôle réel des permissions précède toujours la reprise ; les aperçus en attente restent conservés et les lectures réussies restent temporisées.

- Avant : deux contre-épreuves réelles, deux échecs `expected<DONE> but was<THROTTLED>` ; `before.xml`.
- Après : classe `HealthAutoReaderTest` entière, 12 réussis, aucun échec/ignoré ; `after.xml`.
- Exécution JVM locale Java21, Gradle9.6.0, SDK officiel existant ; aucun fournisseur réel, aucune preuve physique S21+.
- Commande : `:connectors:testDebugUnitTest --tests com.programmesport.HealthAutoReaderTest` ; succès26s.
- Aucun changement de schéma, de consentement, de journal confirmé, d'APK ou de signature.
