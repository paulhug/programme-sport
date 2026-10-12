# Contrat TODAY-2027 — l'écran Aujourd'hui comme page vivante

> Branche `claude/v2-specialized-systems`. Logique dans le nouveau module pur Kotlin
> `:experience-2027` (paquet `com.programmesport.experience.today`, dépend de `:domain-model`,
> `:anatomy-v2`, `:editorial-2027`) ; écran Compose `app-ui/.../Today2027.kt` branché sur l'entrée
> `Today(...)` existante (même signature, le shell ne change pas). HEAD Work observé : `57467b9` (fusionné).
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

### Bas de page refondu (recette Galaxy 0.46, 2026-10-10)

Le haut (date, semaine, phrase du jour, titre de semaine, héros de séance, dégradés, carte
musculaire, raisons) est apprécié par le propriétaire : **inchangé**. Le bas, jugé « plat et parfois
vide », devient quatre modules, chacun avec une utilité et une forme propres :

- **Ma semaine** : quatorze jours en barres **empilées par famille de sport** (musculation, course,
  marche, vélo, natation, autres ; durées vérifiées seulement), un point coloré par activité sans
  durée, une marque pour ce qui est à relire ; légende écrite ; séparation entre la semaine d'avant
  et les 7 derniers jours ; « semaine d'avant : N jours actifs » en comparaison écrite (jamais un
  objectif) ; détail du jour touché ou glissé ; **dernière activité** en une ligne ; « Mes progrès ».
- **Le geste du jour** : un exercice principal de la prochaine séance (un par jour), dessiné, avec
  un repère de sa fiche (guide complet, sinon fiche essentielle) et une erreur fréquente avec sa
  correction, qui changent d'un jour à l'autre ; la dose dite est celle de la séance. Toucher → la
  fiche. Pas de séance proposée ou pas de fiche : pas de module.
- **Signaux reçus** : inchangés (fenêtre protégée, fraîcheur, source).
- **Le cap** : jusqu'à trois objectifs actifs, l'échéance la plus proche d'abord (« échéance dans
  9 jours », « échéance passée de 3 jours », « sans échéance »), mise en relief sous 14 jours ;
  toucher → la trajectoire de cet objectif ; sans objectif, une invitation et un bouton.

Retirés : les rangées génériques « Entraînement » et « Santé » (la navigation les porte déjà), les
boutons texte « Explorer mes progrès » et « Comprendre ma prochaine séance » (le premier est dans
Ma semaine, le second dans le héros et les actions rapides). **Séance ouverte** : le héros le dit
(« Séance en cours · Haut du corps · Développé couché · série 2 sur 4 ») et son action devient
« Reprendre la séance » — il ne propose plus de démarrer une seconde séance.

Moteur : `TodayComposer(anatomy, pedagogy)` (`GestureSource`), `TodayInputs.goals`/`live`,
`DayActivity.sportKey` ; scène `gesture`, `cap`, `Rhythm.families/previousActiveDays7/last`,
`RhythmDay.segments/unknownFamilies` ; effets `OpenExercise`, `OpenGoal`, `ResumeLive`. Écran :
`TodayModules2027.kt` (présentation pure, vérifiée sur le banc) ; hôte : `Today2027.kt`.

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
| Séance en cours (pause/reprise) | le shell affiche `TrainingLiveHost` / `TrainingLive2027` avec le runtime Work à la place d'Aujourd'hui |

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

## 7. Retour, recréation, cycle de vie (relais Work `57467b9` adoptés le 2026-10-09)

Le patch plateforme de Work a été relu bloc par bloc et appliqué tel quel, sauf un point produit
(référence retirée, ci-dessous). Contrat :

- **État sauvegardé** (`ClaudeTodayCheckpoint`, clé `today-v1-<jour>`) : page logique (clé, pas
  seulement l'index), fiche ouverte (identifiant), menu rapide, « Pourquoi », jour du rythme et
  segment de structure — ce dernier seulement si le plan est le même. Aucune donnée de santé,
  aucun texte de phrase, aucun plan dans l'état de l'Activity. Nouveau jour = page d'aujourd'hui.
- **Restauration** : ni vibration, ni annonce, ni favori rejoués ; la page « Ensuite » absente
  pendant un recalcul est restaurée dès qu'elle revient, sans effet de balayage.
- **Cycle de vie** : mouvement seulement au premier plan (`rememberForegroundMotion`) ; vibrations
  et annonces seulement en RESUMED ; une animation interrompue se termine par l'état final.
- **Éditorial** : `TodayEditorial.load` (suspend) migre l'éventuel intérim, puis choisit et engage
  la phrase et le titre par `ClaudeEditorialBinding` (gagnant engagé, jamais une substitution).
  Favori : écriture suspend, l'écran se met à jour avec l'instantané relu. Fiche calculée hors fil
  principal. Échec de chargement : message « Historique éditorial non chargé ; données conservées »,
  la page reste utilisable sans épigraphe.
- **Phrase retirée** (décision Claude) : pas de message à chaque ouverture ; la page du jour passé
  dit « La phrase montrée ce jour-là a depuis été retirée de la bibliothèque » (`phraseRetired`).
- **Accessibilité des frises** : actions TalkBack par exercice (« nom : prescription ») et par jour
  du rythme (détail exact), qui envoient au réducteur les mêmes événements que le doigt.
- **Dessin natif** : scène validée une fois avant compilation (`requireNativeScene`), même
  transformation pour le dessin et le toucher (`AndroidSceneViewport`), pile du Canvas restaurée
  même en cas d'erreur.

## 8. Raccords Work

| Sujet | État sur la branche Claude | À faire par Work |
| --- | --- | --- |
| Compilation Compose | écrit contre les API de l'app ; relais compilés par Work en overlay | vérifié au prochain `validate-cycle` (pas de CI complète dans ce lot) |
| Historique éditorial | journal chiffré via `ClaudeEditorialBinding` ; intérim arrêté | rien (fait) ; mesurer `select` + `references` sur Galaxy avec un long historique |
| Atlas sur l'appareil | `TodayAnatomy.shared` (chargement unique hors fil principal), rejeu natif `NativeDrawOps` | mesurer chargement et image sur Galaxy |
| Effort du jour → phrase | non branché | facultatif : `DayContext(effort)` depuis la séance proposée |
| Tests UI | balises `today-2027`, `today-hero`, `today-structure`, `today-rhythm`, `today-rhythm-detail`, `today-epigraph`, `today-quote-sheet`… | relancer la suite Robolectric complète au checkpoint |
