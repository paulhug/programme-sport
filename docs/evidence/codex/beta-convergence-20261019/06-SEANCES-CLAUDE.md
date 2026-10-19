# Réception 06 — nouvelle livraison Claude détectée pendant la convergence

Au contrôle final, la branche Claude a avancé de `06429c102fd6bdb6b5a6006a5b8e03494275b7ee` à **f8e3f1aa61be7fd304900bcd4772c154606a66ed**. Le delta de six fichiers a été examiné ; aucune illustration, admission ou ressource graphique changée. La réception continue sur notre branche, sans attendre un nouveau mandat.

## Code réellement reçu et raccordé

- `OnDemandWords.kt` et ses neuf méthodes de test Claude : titres de séance et d'étape, dose cardio continue, faits À savoir et refus avec actions. `ActivityDurations.kt`, helper pur de présentation déjà disponible chez Claude, est reçu comme dépendance ; aucun verdict de référence n'est recalculé.
- **CV-SEANCE-1, raccord partiel réel** : miroir d'énumérations depuis `SessionChangeView`, titres/étapes/dose continue dans le véritable aperçu existant. À l'acceptation, le nom éditorial suit `Session.plan` et `initialPlan` ; mêmes identités, étapes, allures, charges, repos et empreinte de prescription (`doseSignature` inchangé, ne lit pas le nom). Le journal peut garder ce nom. Les rôles des étapes pendant la séance et dans le bilan, et les entrées Assistant, restent à finir avec leurs données typées ; cette décision n'est pas déclarée entièrement intégrée.
- **CV-SEANCE-6, vrai parcours** : `FinishChoice.entryFr()` dit toujours Arrêter la séance pour ABORT. Sans série, le dialogue dit Arrêter sans aucune série / Arrêter sans rien compter et annonce l'historique abandonné. Avec séries, il dit précisément ce qui reste. Le choix FINISH/ABORT, les séries comptées et le réducteur ne changent pas. Le rendu `Training2027` utilise déjà `entryFr()` dans le socle Work ; pas de copie aveugle de ce fichier ni de perte des callbacks de #107.
- `SessionStopTest` (3 cas Claude) reçu, nouveau scénario naturel dans `Training2027JourneyTest`, contrôle du nom/prescription dans `SessionChangeTest`.
- **CV-SEANCE-2/3 : composant pur présent, parcours encore partiel**. Les lignes et refus ne sont pas substitués arbitrairement dans les écrans : faits typés et actions à raccorder avec SessionSwitch/canonical Grokmistral. Aucun deuxième moteur ou prescription inventée.

## Compatibilité et défauts révélés

L'import brut d'OnDemandWords dépendait de `SessionSwitch.minutesFr`, classe absente du socle. Le compilateur autonome l'a démontré (`seances/compile-before.txt`). Adapter ce seul formatteur est suffisant : la fonction pure Claude est reprise à l'identique comme helper privé de l'objet ; six appels sont redirigés vers elle. La scène SessionSwitch complète n'est pas importée prématurément. Les neuf tests Claude passent après cette adaptation. Aucun changement d'algorithme sportif.

`TrainingSession.kt` diffère de la branche Claude car il contient déjà les protections Work. Seules la fonction entryFr et les phrases de FinishChoice sont reportées. Le reste est conservé, dont les raccords de la prise de repères.

L'ancien `SessionChangeTest.onlyEngineSportsAreSelectableAndTheOthersStayVisible` attendait encore trois sports, alors que SessionKind comprend Sport49 et que le catalogue existant active toute catégorie ayant un kind. Ce décalage précède notre réception. Le banc autonome exerce les **vraies déclarations/fonction** du catalogue avec les énumérations source : neuf sports activables, cinq catégories sans moteur désactivées, deux variantes musculation. Le test est aligné sur cette liste explicite ; le refus des catégories non prises en charge reste exigé. Ce contrôle du catalogue ne signifie pas qu'une séance de chaque sport est admissible sans ses conditions métier.

## Contrôles réellement exécutés

```sh
python3 tools/beta-convergence/verify-on-demand-words.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out /workspace/work/beta-convergence-20261019/proof-words
python3 tools/beta-convergence/verify-sport-names.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out /workspace/work/beta-convergence-20261019/proof-catalog-current
```

Neuf méthodes Claude exécutées avec adaptateur autonome : titres, rôles, doses, avis connus/inconnus et refus ; pas JUnit, pas moteur ou réducteur. Déclarations Step/Block extraites sans sérialiseurs ; types de charge opaques non exercés. Le vrai SportNames et les helpers purs de présentation sont compilés. Le banc du catalogue exécute également les deux méthodes SportNames, quatre contrôles de noms et trois contrôles du vrai catalogue pur extrait ; pas une compilation Android. Analyse PSI des sources modifiées et `git diff --cached --check` également exécutés. Sorties sous `seances/` et `catalogue/`.

**Non exécuté ici :** SessionStopTest, Training2027JourneyTest et SessionChangeTest via Gradle/JUnit/Robolectric ; démarrage/restauration réel des séances sous Android. Le défaut de démarrage Gradle déjà documenté persiste, sans nouvel essai ni installation. Claude annonce 261 tests experience et 14 parcours Training sur son SHA ; c'est une preuve déclarée par le donneur, **pas une qualification de notre adaptation**.

## Réception indépendante et suite

Sur le nouveau SHA exact : compiler strictement, exécuter OnDemandWordsTest, SessionStopTest, SessionChangeTest, SessionChangeGuardTest, OnDemandJournalStartTest, Training2027JourneyTest et FirstPullupProgramJourneyTest ; vérifier nom au journal, identité, prescription inchangée, refus de contexte périmé et abandon sans performance fictive. Réutiliser les contre-épreuves de charges/allures/repos.

Mettre ensuite à jour le registre des 72 décisions avec ce nouveau code ; recevoir les ports Planning/Grokmistral/Grok dès leur livraison qualifiable. Cette réception illustre la convergence continue, sans refaire les chantiers des autres agents. Aucune illustration, permission, modèle persisté, clé, dépendance, sécurité, APK ou Release changée.
