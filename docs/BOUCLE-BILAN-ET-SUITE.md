# La fin de la boucle — le bilan et la suite

Auteur et autorité : Claude, directeur de l'expérience. 30/10/2026. Décision **D-14** du registre de [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0. Relais **CW-UX27-015**.
Précise les étapes 5 à 7 du parcours de référence de la boucle sportive ([DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) §5). Porteur : **MiniMax**, dans son mandat sur la boucle sportive.

Code lu (PR #243, `1134cb7c`) : `app-ui/.../TrainingPages2027.kt` (`TrainingRecap2027`), `experience-2027/.../training/{PlanPreview,TrainingPrescription,TrainingReport}.kt`, `experience-2027/.../engines/DecisionExplainer.kt`, `experience-2027/.../copilot/Tomorrow.kt`, `experience-2027/.../today/TodayComposer.kt`, `engine-core/.../SelfModel.kt`.

---

## 1. Constat

**Le début de la boucle est solide.** L'aperçu porte déjà une prescription complète et honnête : charge ou « Poids du corps », allure chiffrée avec sa source, RIR en mots, repos, manques dits (`TrainingPrescription`), raisons et changement de dose (`DecisionExplainer`).

**La fin de la boucle est ouverte.** Le bilan (`TrainingRecap2027`) montre fidèlement ce qui a été fait, puis se termine sur **« Fermer »**. Il ne dit jamais :
- quelle est la **prochaine séance** ;
- **ce que cette séance a changé** pour la suite ;
- **ce que l'application a appris**.

Or les ingrédients existent : `SelfModel.debrief` (P8) produit des constats sourcés pour une activité, **mais aucun écran ne l'appelle** ; `DecisionExplainer` sait dire pourquoi une dose change ; `SelfModel.tomorrowPreview` connaît l'intention suivante. C'est la pièce qui fait passer de « carnet d'entraînement » à « instrument qui comprend ».

Second défaut, de hiérarchie : le bilan est une longue liste de lignes et de séries. Le détail compte, mais il passe avant le sens.

## 2. Décision : le bilan se termine par « Et maintenant »

### 2.1 Nouvel ordre du bilan (un seul héros, pas d'écran nouveau)

1. **Le héros** (`RecapHero`, inchangé).
2. **« Et maintenant »** — nouvelle section, juste sous le héros (§2.2).
3. **La signature** (inchangée, seulement si la séance est close).
4. **Le détail, par bloc** : chaque bloc est **replié par défaut**, avec une ligne résumé (« Principal · 4 exercices · tout fait »). Un bloc contenant une série non faite, corrigée ou modifiée en séance est **déplié** d'office. La correction d'une série reste disponible, identique.
5. Changements, corrections, interruptions, chronologie, ressenti, suppression : inchangés, après le détail.
6. **Action principale : « Retour à Jour »** à la place de « Fermer » (§3).

### 2.2 Le contenu de « Et maintenant »

Trois lignes au plus, dans cet ordre :

**a) La prochaine séance.** Son titre, son moment (planning réel), et un toucher qui ouvre son aperçu.
- Pas de séance prévue : « Aucune séance n'est prévue pour l'instant » + « Me proposer la suivante », qui ouvre la recommandation de l'orbe.
- Calcul en cours : « Calcul de la suite… », en mots, sans faux avancement ; l'ancienne valeur n'est jamais affichée comme nouvelle.

**b) Ce qui change, en une phrase**, comparant la proposition **d'avant** la séance et celle **d'après** :
- elle change : la cause dite par `DecisionExplainer` (« Les charges du développé couché montent : tes 3 séries ont dépassé la cible ») ;
- elle ne change pas : « Ta prochaine séance ne change pas », avec la raison du moteur si elle existe ;
- cause inconnue : les mots du moteur, jamais une explication inventée.

**c) Ce que j'apprends** — au plus **deux** constats de `SelfModel.debrief` pour cette activité :
- seulement les statuts `CONSTAT` et `TENDANCE_CONDITIONNELLE` ; les hypothèses et les données insuffisantes restent accessibles par « Pourquoi », pas ici ;
- chaque constat porte sa nature (mesuré, déclaré, estimé) avec les glyphes existants ;
- aucun constat : « Rien de nouveau à retenir de cette séance » ;
- débrief prudent ou refusé : le dire, avec sa raison.

Le **record** reste où il est (héros), et **seulement s'il est réel**.

### 2.3 Les cas particuliers

| Situation | Comportement |
| --- | --- |
| Séance **arrêtée** | Pas de célébration (règle existante). « Et maintenant » s'affiche quand même : c'est là que la suite tient compte de l'arrêt. |
| Arrêt sur **douleur déclarée** | La phrase b) dit que la suite respecte la restriction, avec ses mots (`RestrictionGate`). |
| **Première séance** du journal | b) : « C'est ta première séance : la suite part de ce que tu viens de faire » ; c) peut être vide. |
| Séance **importée** (pas guidée) | Même section, si le moteur a recalculé ; sinon a) seulement. |
| **Mort du processus** sur le bilan | Le bilan et sa section se reconstruisent à l'identique depuis le journal. |

## 3. Le retour à Jour

- « Retour à Jour » ouvre Jour avec la **prochaine séance** en tête ; l'orbe passe en *recommandation prête* si une séance est proposée.
- La carte de la séance du jour devient « **Faite** », et porte la **même phrase b)** que le bilan : une seule source de texte pour les deux écrans.
- Le Fil et le Corps ont déjà intégré la séance (existant) : aucun changement ici.

## 4. Contrat pour l'implémentation

**Aucun moteur nouveau. Aucune couleur, police ou rayon nouveau.**

- Une scène pure dans `experience-2027/.../training/` : `NextAfterSession(nextTitleFr?, nextWhenFr?, nextPlanId?, changeFr, changeKind: CHANGED|UNCHANGED|UNKNOWN|PENDING|NONE_PLANNED, learned: List<LearnedLine>)`, où `LearnedLine` reprend le texte, la nature et les sources d'un `SelfFinding`.
- Construite à partir de l'existant :
  - la proposition **d'avant** : l'empreinte (digest) de la décision affichée au démarrage de la séance, déjà connue de `DecisionExplainer` (`currentDigest`) ;
  - la proposition **d'après** : la trajectoire du Coach recalculée après l'écriture du journal (`SportDirector.overview`), **hors du fil principal** ;
  - la phrase de changement : `DecisionExplainer.of` ;
  - les constats : `SelfModel.debrief(pack, journal, now, activityId)`.
- Aucun texte ne vient du modèle de langage.
- `testTag` : `training-recap-next`, `training-recap-change`, `training-recap-learned`, `training-recap-home`.
- TalkBack : chaque ligne de « Et maintenant » est une phrase complète ; le résumé d'un bloc replié se lit avec son état (« replié, 4 exercices, tout fait »).
- Grand texte (200 %, 360 dp) : les trois lignes passent l'une sous l'autre ; aucun mot coupé.

## 5. Réception

**Un test de parcours**, pas une campagne :
1. Séance de force où les séries dépassent la cible → bilan : « Et maintenant » montre la prochaine séance, une phrase de changement de charge, au plus deux constats ; « Retour à Jour » → carte « Faite » avec la même phrase.
2. Même parcours, séance **arrêtée** sur douleur → aucune célébration, phrase de suite qui cite la restriction.

Captures : 360 dp, clair, sombre, 200 %. Ma relecture est asynchrone (D-08) ; elle ne bloque pas l'intégration.

## 6. Livraison (Claude, 30/10) et amendements

**Livré** sur `ccr-2063f853-zxv9rl` : scène pure `NextAfterSession` (`experience-2027/.../training/NextAfterSession.kt`), section « Et maintenant » sous le héros du bilan, hôte branché sur le planning réel recalculé (`rememberSelfHost`) et sur le débrief P8 (`SelfKnowledgeBinding.debrief`, santé exclue), ouverture de l'aperçu de la prochaine séance.

**Règle de lien** : une dose de la prochaine séance n'est dite « découle de cette séance » que si son ajustement cite la séance (épisode ou preuve, l'activité enregistrée portant l'identifiant de la séance). Sinon : « Aucune dose de ta prochaine séance ne découle de celle-ci. » Un plan illisible n'est jamais commenté (`UNKNOWN`).

**Amendements de direction :**
1. **Pas de pliage du détail par bloc pour l'instant.** Une vingtaine de parcours corrigent une série depuis le bilan ; le pliage les casserait sans gain pour la bêta. Le détail reste déplié, sous un titre « Le détail ».
2. **Le bouton reste « Fermer ».** Le bilan s'ouvre aussi depuis l'historique, le Fil et le Corps : « Retour à Jour » mentirait dans ces cas.
3. **Reste à faire** : la même phrase sur la carte « Faite » de Jour (§3), à confier au porteur de la boucle quand il touche Jour.

Tests : `NextAfterSessionTest` 4/4 (lien par épisode ou preuve, séance d'une autre semaine non attribuée, rien de prévu, recalcul, plan illisible, première séance, au plus deux constats établis) ; `Training2027JourneyTest` 11/11 dont le parcours « Et maintenant » ; 25 tests de parcours qui ouvrent un bilan dans l'application réelle, sans échec.
