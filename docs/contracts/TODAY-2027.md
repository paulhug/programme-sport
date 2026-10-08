# Contrat TODAY-2027 — l'écran Aujourd'hui comme page vivante

> Branche `claude/v2-specialized-systems`. Logique dans le nouveau module pur Kotlin
> `:experience-2027` (paquet `com.programmesport.experience.today`, dépend de `:domain-model`,
> `:anatomy-v2`, `:editorial-2027`) ; écran Compose `app-ui/.../Today2027.kt` branché sur l'entrée
> `Today(...)` existante (même signature, le shell ne change pas). HEAD Work observé : `2a8ad9f`.
>
> Niveaux (loi IV) : logique **codée, compilée, testée localement** (14 tests) ; prototype vivant
> produit par le vrai composeur ([artefact](https://claude.ai/artifact/Ci2ic8hC7Mkw6WsUbJmXzi),
> `tools/v2/today2027/build_today.sh`) ; écran Compose **écrit sans compilateur Android local**
> (Google Maven refusé ici) : il est vérifié par le workflow `validate-cycle` de Work au checkpoint,
> et rien n'est mesuré sur Galaxy.

## 1. Ce qui change, et pourquoi

L'ancien Aujourd'hui empilait une carte « Bonjour » avec un anneau de jours actifs, une carte séance,
une carte semaine dépliable, une liste de contexte. Le propriétaire a constaté en 0.46 une interface
« trop proche de l'ancienne », sans profondeur ni interactivité. La page 2027 a une hiérarchie :

1. **Épigraphe** : la phrase du jour, en tête, avec son attribution complète (bibliothèque
   EDITORIAL-2027) ; au-dessus, la date, la semaine et le **titre de semaine**.
2. **Objet principal** : la prochaine séance proposée, sur une matière lumineuse qui s'enfonce sous le
   doigt. Nom, durée en chiffre, intensité, priorité, objectifs ; **structure de la séance** (un
   segment par exercice, largeur = part des séries prescrites, colorée par bloc) que l'on parcourt au
   doigt pour lire chaque prescription exacte ; **carte « fait travailler »** (face et dos, atlas
   2027), muscles nommés depuis le catalogue anatomique ; « Pourquoi cette séance ? » dépliable.
3. **Traversée des jours** par balayage : avant-hier, hier (ce qui a été fait, et la phrase montrée ce
   jour-là), aujourd'hui, puis « Ensuite » (les séances suivantes, **sans date inventée** : la
   trajectoire n'est qu'un ordre indicatif).
4. **Rythme des 14 derniers jours** : barres des durées **vérifiées** à l'échelle (barre pleine
   = au moins 45 min, échelle affichée), point pour une activité sans durée, hachure pour une
   activité à relire (exclue du volume), toucher ou glisser pour le détail exact d'un jour.
5. **Signaux reçus** (FC au repos, sommeil, pas…) avec instant et source ; la fenêtre est protégée
   des captures **seulement** pendant leur affichage (`HealthWindowPrivacy`, politique de Work).
6. **Cap et univers** : dernière activité, objectifs, Entraînement, Santé ; Assistant
   (« Comprendre ma prochaine séance ») ; « Personnaliser Aujourd'hui ».

## 2. Capacités conservées (aucune perte)

| Ancien écran | Aujourd'hui 2027 |
| --- | --- |
| Prochaine séance, « Voir la séance complète », « Pourquoi cette séance ? » | objet principal (toucher, bouton du même libellé, dépliable `today-why`) |
| Autre sport, Douleur / restriction, Sans matériel ↔ Rétablir, Me reposer ↔ Revoir | puces sous l'objet **et** menu au toucher long |
| Historique vide → « Faire un test guidé » | objet « Votre historique est vide » |
| Anneau 7 jours, semaine dépliable, « Explorer mes progrès » | rythme 14 jours (7 derniers jours repérés), bouton `today-week-details` |
| Dernière activité, Votre cap, Entraînement, Santé | « Cap et univers » (sections personnalisables respectées) |
| Signaux observés + réessayer + FLAG_SECURE | « Signaux reçus » (`today-health-signals`, `today-health-signals-retry`) |
| Comprendre ma prochaine séance, Personnaliser | conservés |
| Séance en cours (pause/reprise) | inchangé : le shell affiche `LiveScreen` à la place d'Aujourd'hui |

Données : aucune nouvelle donnée de santé lue ; les calculs (moteur, Coach, signaux) sont ceux de
l'écran précédent. L'effort du jour n'influence pas encore la phrase (contexte neutre).

## 3. Gestes (grille VISUAL-DIRECTION appliquée)

| Élément | Toucher | Toucher long | Balayage | Glisser |
| --- | --- | --- | --- | --- |
| Phrase / titre de semaine | fiche : original, source, fiabilité, contexte, jours d'affichage, favori, copier, partager (toujours avec l'attribution) | favori (vibration de confirmation) | suit la page du jour | — |
| Objet principal | ouvre la séance | actions rapides | jour précédent / « Ensuite » | — |
| Structure de séance | segment → exercice et prescription | — | — | parcourt les exercices (vibration à chaque exercice, jamais par pixel) |
| Rythme | jour → détail | — | — | parcourt les jours |
| Signal | ouvre la mesure dans Santé | — | — | — |

Pinch : sans fonction sur cet écran (doctrine). Chaque geste a son équivalent au toucher simple ou
par un bouton visible ; TalkBack lit la page, l'objet, la structure et le rythme en phrases.

## 4. Mouvement

Ouverture en moins de 0,8 s (en-tête → épigraphe → objet → structure → rythme…), barres du rythme qui
poussent depuis leur base, objet qui s'enfonce de 1,5 % sous le doigt, fiche qui monte, balayage
qui suit le doigt. **Aucune animation permanente.** Mouvement réduit (réglage système) : état final
immédiat, même hiérarchie, mêmes informations (`TodayMotion`, testé).

## 5. Vérité

- Structure de séance : largeur = séries prescrites (fait), jamais une durée inventée par exercice.
- Carte musculaire : rôles du catalogue anatomique validé, pondérés par les séries ; chaque exercice
  principal apporte son muscle de référence (premier cité par le catalogue : grand pectoral au
  développé couché, grand dorsal à la traction) ; carte partielle signalée.
- Rythme : durées vérifiées seulement ; « durée inconnue » n'est pas zéro ; « à relire » est exclu
  du volume et le dit ; « Ce n'est pas un objectif » dans la description.
- « Ensuite » : ordre indicatif, aucune date.
- Signaux : valeur, instant, source ; jamais de score de forme.

## 6. API (module `:experience-2027`)

```kotlin
val scene = TodayComposer(AnatomyV2.default.exercises).compose(TodayInputs(now, trajectory, …))
val (ui2, effects) = TodayReducer.reduce(scene, ui, TodayEvent.LongPressHero)
// effets : Haptic, Announce, OpenPlan, OpenQuote, ToggleFavorite, OpenMetric, Navigate, Modal,
//          ToggleRest, ToggleEquipment, RetryCalculation, RetrySignals, AskAssistant
```

## 7. Raccords Work

| Sujet | État sur la branche Claude | À faire par Work |
| --- | --- | --- |
| Compilation Compose | écrit contre les API déjà utilisées par l'app (HorizontalPager excepté, stable dans le BOM 2026.09) | vérifié par `validate-cycle` au checkpoint ; corriger ici tout écart signalé |
| Historique éditorial | `EditorialPreferencesStore` (SharedPreferences, identifiants et dates seulement) | stockage cible dans le journal chiffré + sauvegarde + compatibilité de restauration (EDITORIAL-2027 §8) |
| Atlas sur l'appareil | `TodayAnatomy.shared` (chargement unique hors fil principal), rejeu natif `NativeDrawOps` | mesurer chargement et image sur Galaxy |
| Effort du jour → phrase | non branché | facultatif : `DayContext(effort)` depuis la séance proposée |
| Tests UI | balises `today-2027`, `today-hero`, `today-structure`, `today-rhythm`, `today-rhythm-detail`, `today-epigraph`, `today-quote-sheet`… ; trois tests mis à jour (ancienne semaine dépliable remplacée par le rythme) | relancer la suite Robolectric complète |
