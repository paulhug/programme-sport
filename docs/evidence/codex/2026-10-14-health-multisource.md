# Codex — Santé multi-sources — checkpoint du 14 octobre 2026

## Mission et périmètre

Corriger le défaut ciblé du run [#77 / 38446136222](https://github.com/paulhug/programme-sport/actions/runs/38446136222), base `bc24cc671cfbac4cbdc20920bb4a7fb3ad6b1978`. Préserver trois variantes, lisibilité 130 %, comparaison et provenance Samsung/Health Connect, audit, navigation et confidentialité. Cursor conserve l'intégration ; aucun changement de production, CI ou signature.

Livraison : [PR #56](https://github.com/paulhug/programme-sport/pull/56), branche `codex/health-multisource-ui-thread-20261013`.
Commit technique : `4102e0cc4d0bfcfd35027173b2bf06eba9ef95fb`.
GitHub indique au contrôle du 14 octobre que la PR a été fusionnée avec ce SHA. Codex n'a pas effectué cette fusion. Les validations ultérieures ne sont pas auditées dans ce checkpoint.

## Diagnostic et produit

Le journal montre deux variantes réussies, puis applyChanges / UiApplier.remove / requestLayout sur DefaultDispatcher-worker-4 au lieu du thread UI SDK 36. SlotTable échoue ensuite pendant dispose : conséquence possible, pas cause initiale démontrée. Le warning de compilation recommande les API Compose v2 avec StandardTestDispatcher à la place d'UnconfinedTestDispatcher. Aucun défaut de production déclaré réfuté.

Un fichier technique modifié : `app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMultiSourceJourneyTest.kt`. Aucun contrat de production créé.

- Règle Android Compose v2 avec ComponentActivity.
- LocalDensity à 1.3 dans le parcours agrandi, avec assertion de l'échelle rendue ; aucune mutation globale de Resources.
- Cycle ActivityScenario CREATED → RESUMED remplaçant les événements Registry manuels ; vérification d'états, de FLAG_SECURE avant/après et d'un seul dialogue.
- Fermeture Activity avant la base synthétique, sans suppression des erreurs.
- Contre-épreuve à barrières CompletableDeferred : résultat sur worker, remplacement d'un sous-arbre, reprise lifecycle et dispose sur Main.

Les trois méthodes originales restent présentes. Garanties conservées : huit pages, 5 km HC / 4,82 km Samsung affichés, sources brutes consultables, fermeture et retour, dates conservées, trois records sans doublon et observation Samsung inchangée. Aucun sleep ni test ignoré.

## Contrôles réellement exécutés

- `git diff --no-index --check /workspace/work/health-multisource-patch/before.kt /workspace/work/health-multisource-patch/HealthMultiSourceJourneyTest.kt` : aucune erreur whitespace ; diff non vide.
- Script Python exécuté sur ces deux fichiers : neuf lignes d'assertion originales conservées verbatim, sécurité renforcée, quatre tests dont les trois variantes, fontScale 1.3 et assertion de densité, absence de mutation globale/sleep/Ignore, fermeture Activity avant store. Résultat : contrôles statiques réussis.
- API GitHub : un commit descendant direct, un seul fichier ; contenu publié relu identique au patch.
- Journal #77 et sources Santé lus ; API AndroidX v2 amont inspectée. Inspection ne vaut pas compilation de l'artefact verrouillé.

**Zéro test Kotlin/Android/Robolectric exécuté ; aucune compilation validée.** Préflight Python/git : SHA absent localement, AAR officiel Samsung 1.1.0 absent des archives fournies, JDK 17 absent. Reproduction sur la base et répétitions non lancées ; aucun stub ou installation répétée.

## Statut, risques et prochaine action

Code publié et intégré d'après GitHub ; comportement runtime du patch non qualifié par Codex. Vérification par Cursor nécessaire avec toolchain et AAR officiel. Risques : API v2 non compilée ici, annulation IO native non jointe par la seule fermeture Activity, police Compose différente d'un réglage système natif. Aucun autre développement agent requis.

Commande proposée, **non exécutée par Codex** :

```sh
SPORT_CI_TEST_MODE=diagnostic ./gradlew :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.HealthMultiSourceJourneyTest' \
  -I tools/ci-test-observer.gradle \
  --dependency-verification=strict \
  --no-daemon --no-build-cache --console=plain
```

Le mode est requis par le script, sans changer failFast. Vérifier ensuite la méthode 130 % seule, puis trois répétitions maximum dans des workers frais. Si seul le groupe échoue, imposer l'ordre via JUnit ; les filtres Gradle ne le garantissent pas. Capturer la première pile et les XML avant toute correction production.

Ce checkpoint documentaire ne modifie aucun test, secret, SDK privé ou artefact utilisateur.
