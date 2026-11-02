# PR #316 — fuseau, événement exact et échéance du feed

Base publiée : `68666d4c4a062a352a84513332604f5a64f8de4f`.
Source produit qualifiée : `c308a0c3a75bfe7b6d8d83a77f24d04ff8e13eaa` :
correctifs `0fec19b03` et hunk Main propriétaire `a5964de10` reçu exactement en `c308a0c3a`.
Dernier delta : `7ffe86557`, **test seul** : comparer l'heure de la décision à son vrai
`recordedAt`, plutôt qu'à l'horloge du fixture (le journal peut l'avancer de 1 ms).
Le [patch exact](source/test-timestamp-only.patch) montre que le produit et les onze autres
méthodes de test restent inchangés.

## Résultat borné

**12 cas distincts verts, zéro ignoré** : 11 passes dans `final-run1`, puis le seul cas
fuseau corrigé passe dans `final-run2` (1 min 52 s). Le XML du premier lot reste intact,
avec son échec d'attente de timestamp : aucune suite mixte n'a été présentée comme verte.
[RESULTAT.json](RESULTAT.json) dénombre chaque méthode et sa véritable exécution réussie.

| Classe | Cas qualifiés |
| --- | ---: |
| TestRevisionProvenanceTest | 3 |
| AmbitionPathFeedClockTest | 3 |
| AmbitionPathFeedReviewFixesTest | 3 |
| AmbitionPathFeedLifecycleJourneyTest | 1 |
| AmbitionPathFeedApplicationJourneyTest | 1 |
| AmbitionPathTimeline2027Test | 1 |

Le vrai Main vérifie disparition de la suspension à `until` sans écriture, puis relecture
au retour `RESUMED` avec têtes inchangées ; les douleurs restent déclarées actives et les
décisions historiques identiques. L'ancien parcours à deux ambitions, adoption/révision P4,
retour Jour/Fil et annulation est rejoué sans modification. Le vrai Fil est vérifié à
360 dp / 200 %, sans événement sportif synthétique.

## Corrections

- Fuseau partagé entre binding des décisions et Fil : réglage IANA valide, sinon fuseau du
  téléphone. L'ancienne décision près de minuit avant le changement d'heure reste retrouvable.
- Cause de test : identité exacte du résultat, tête unique `test`, payload intégral identique,
  révision = véritable `Entry.id`, date = `Entry.recorded`. Ni version de protocole ni résultat
  voisin ne remplace l'événement. Retrait : tombstone exact lorsqu'authentifié, sinon ancienne
  archive réelle ; sans tête authentifiée, aucune révision exacte n'est inventée.
- Main : relecture à `RESUMED` et aux seules bornes existantes `Pain.at` / `until` de
  `RestrictionGate`. Pas de polling périodique, pas d'écriture ou décision par passage du temps.
  AppModel, ses annulations/générations et les guards P4 restent inchangés.

Les formulations CW045 sont conservées, y compris les états internes sans source exclus de
l'affichage. Aucun raccord CheminVoice, nouveau consentement, lecture Santé ou transport IA.
Le writer B5 et le raccord des références #314 restent séparés.

## Rouges et essais interrompus

- `product-red/` : deux vrais défauts avant correctifs : jour local attendu `2022-11-05`,
  affiché `2022-11-06` ; correction de test seule, notice attendue 1, réelle 0 faute de source
  d'événement valide. Ces rouges précèdent les modifications produit.
- `lifecycle-red/` : vrai Main sur ancien hôte, suspension encore visible après l'échéance, au terme
  de l'attente de 15 secondes, sans émission du journal. XML, terminal et empreinte du test sont conservés.
- `fixture-invalid/` : premier fixture rejeté car `attempt != id` ; aucun défaut produit revendiqué.
- `blocked-sandbox/` : Gradle ne pouvait ouvrir ses sockets locales ; aucun test exécuté.
- `compile-error/` : parenthèse en trop dans le correctif, corrigée avant reprise ; aucun test exécuté.
- `final-run1/` : 11 passes et un échec de test sur attente de timestamp fixe ; le jour local
  corrigé passe déjà. Le seul test est ensuite corrigé et rejoué dans `final-run2/`.

## Commandes et empreintes

Toutes les commandes ont utilisé `flock /tmp/experience2027-gradle.lock`, SDK Samsung officiel
obligatoire, dépendances strictes, Java 17 / tests Java 21 et un worker. Le
[wrapper exact](source/gradle-wrapper.sh), [SDK hash](source/sdk.sha256),
[HEAD testé](source/tested-head.txt) et [11 sources vérifiées](source/source.sha256) sont conservés.

```sh
SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh \
:engine-core:test --tests com.programmesport.chemin.c7.TestRevisionProvenanceTest \
:app-ui:testDebugUnitTest \
--tests com.programmesport.adaptive.AmbitionPathFeedClockTest \
--tests com.programmesport.adaptive.AmbitionPathFeedReviewFixesTest \
--tests com.programmesport.adaptive.AmbitionPathFeedLifecycleJourneyTest \
--tests com.programmesport.adaptive.AmbitionPathFeedApplicationJourneyTest \
--tests com.programmesport.adaptive.AmbitionPathTimeline2027Test -PrequireSamsungSdk=true

SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar \
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh \
:app-ui:testDebugUnitTest \
--tests com.programmesport.adaptive.AmbitionPathFeedReviewFixesTest.anOldAdoptionWithoutTimezoneRemainsFindableNearMidnightBeforeTheDstTransition \
-PrequireSamsungSdk=true
```

Qualification JVM/Robolectric seulement : aucune APK utilisateur ni qualification matérielle.
Les anciens dix cas restent conservés dans le reçu initial ; ils ne s'additionnent pas aux
méthodes rejouées ici. Aucun run général ou replay de suites inchangées.
