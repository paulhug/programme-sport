# Réception sélective 02 — correctifs de tests tractions Oki

Source : `grok/fix-codex-pr107-8eab4968-pullup`, SHA `7bdf63735a20fc6a406766b03f0d8549d5effe4e`. Parent de réception planning : `64cc4b328af18b884a186cff286fb58737468d76`. Deux fichiers reçus à l'identique : `FirstPullupProgramJourneyTest.kt`, `FirstTrainingTest.kt`. Le planning déjà reçu n'est pas recopié ; aucune branche source modifiée.

Modifications vérifiées : attente du vrai catalogue rendu ; assertion exacte de sous-maximal alignée sur le texte existant ; après onSaved, lecture du dépôt par repositoryFixture puis attente de la publication de cette même SessionRevision avant la prochaine commande ; assertion explicite d'engagement ; fragment de prise corrigé avec substring=true ; nouveau contre-test d'une commande périmée refusée sans deuxième validation. Aucun moteur/runtime/écran de production modifié. Les assertions de provenance, répétitions, unicité et retour Programmes restent présentes.

Preuves source : `docs/evidence/grok/fix-codex-pr107-8eab4968/CHECKPOINT.md` et `B1-instrumente/` au SHA donneur. Première campagne B1 : FirstTraining 8/8 et diagnostic du retard de publication, puis échec de fragment dans le parcours. Le checkpoint source reste « en cours » : **le correctif final 7bdf6373 n'est pas déclaré qualifié**. Aucune réussite transférée à ce nouveau HEAD.

Codex exécuté : comparaison des deux fichiers aux contenus du SHA donneur, analyse PSI des deux fichiers sans erreur et `git diff --cached --check`. JUnit/JVM Gradle/Robolectric/ART : non exécutés ici (cache incomplet, pas de nouvel essai réseau bloqué). Risque restant : validation indépendante finale du parcours et de la contre-épreuve de révision périmée.

Commande proposée pour le nouveau SHA commun, après la file actuelle d'Oki :

```sh
gradle --dependency-verification=strict --no-daemon :engine-core:test --tests '*FirstTrainingTest' --tests '*FirstPullup*Test'
SPORT_TEST_JAVA_HOME=<jdk21> gradle --dependency-verification=strict --no-daemon :app-ui:testDebugUnitTest --tests '*FirstPullupProgramJourneyTest'
```

Prochaine réception : #108 puis #109, sans nouvelle qualification générale concurrente. Aucun test supprimé/ignoré, aucune APK, signature ou fusion.
