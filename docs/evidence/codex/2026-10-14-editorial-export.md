# Codex — export éditorial — checkpoint du 14 octobre 2026

## Mission et périmètre

Corriger les lectures bloquantes évitables de l'export éditorial au SHA de référence `e6a0d5954985bf57945e81b3eb02022e9ec85c00`, sur une branche exclusive ; préserver chiffrement, restauration, effacement et intégrité. Aucun mandat sur production, CI, Coach ou signature.

Livraison : [PR #54](https://github.com/paulhug/programme-sport/pull/54), branche `codex/editorial-export-fixture-20261013`.
Commit technique : `3168b93a87a96bb9b381e710107032a38b05496c`.
GitHub indique au contrôle du 14 octobre que la PR a été fusionnée ; commit de fusion `1568c4594fb591c2844c225ca4748a135a3f9131`. Codex n'a pas effectué cette fusion. Aucune validation ultérieure de l'intégrateur n'est revendiquée ici.

## Produit et garanties

Un fichier technique modifié : `app-ui/src/test/kotlin/com/programmesport/adaptive/EditorialExportRelayTest.kt`. Aucun contrat de production créé.

- Sept lectures `runBlocking` remplacées par `compose.repositoryFixture`.
- Parcours chiffré inchangé hors remplacement du helper : mêmes assertions de restauration et d'effacement.
- Cas corrompu : journal synthétique non vide, comparaison exacte avant/après, préférences complètes intactes, zéro ouverture du flux et zéro octet écrit.
- Ancien message remplacé par une sentinelle ; erreur comparée au décodage fautif de la fixture selon la limite de 220 caractères du modèle.
- Marqueurs de phase fixes sans payload ; nettoyage ViewModel tenté même si le nettoyage des préférences échoue.

Le helper existant travaille sur IO, pompe un callback Main déjà dû par tour, borne l'attente à 20 s, propage les erreurs et annule son scope. Il ne préempte pas un callback natif bloquant. Le deadlock du run [38407967314](https://github.com/paulhug/programme-sport/actions/runs/38407967314) reste une hypothèse.

## Contrôles réellement exécutés

- `git diff --no-index --check /workspace/work/editorial-export-patch/before.kt /workspace/work/editorial-export-patch/EditorialExportRelayTest.kt` : aucune erreur whitespace.
- Vérifications Python exécutées sur ces deux fichiers : sept remplacements, absence de runBlocking, huit appels au helper avec la nouvelle écriture, deux méthodes conservées ; comparaison du premier parcours après normalisation des remplacements ; présence des assertions d'ouverture, d'erreur et d'intégrité. Résultat : contrôles statiques réussis.
- API GitHub : comparaison base/commit (un commit, un fichier) ; relecture du contenu publié identique octet par octet au patch.

**Zéro test Kotlin/Android/Robolectric exécuté ; aucune compilation validée.** Lecture de RepositoryFixturePumpTest et du shadow Robolectric 4.17 : inspection uniquement.

Blocages de l'époque : checkout antérieur sans SHA demandé (`git worktree add --detach ... e6a0d595...` : invalid reference), JDK 17 absent ; essai Gradle antérieur arrêté avant les tests sur « Could not determine a usable wildcard IP for this machine ». Aucune installation répétée ni campagne complète.

## Statut, risques et prochaine action

Code publié et intégré d'après GitHub ; qualification runtime non effectuée par Codex. Risques : cancellation native non préemptible, assertions du message dépendant du même décodeur. Dépendance : Cursor pour exécution Android officielle et intégration finale ; aucun autre développement agent requis.

Commande proposée, **non exécutée par Codex**, avec SDK Samsung officiel et toolchain du dépôt :

```sh
./gradlew :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.EditorialExportRelayTest' \
  --tests 'com.programmesport.adaptive.RepositoryFixturePumpTest' \
  --dependency-verification=strict --no-daemon --no-build-cache --info
```

Vérifier également corrompu seul puis les deux ordres via JUnit dans une même JVM. En cas de blocage : dernière phase et piles du worker ; aucune hausse de délai ou suppression d'assertion pour obtenir du vert.

Ce checkpoint documentaire ne modifie aucun test, secret, SDK privé ou artefact utilisateur.
