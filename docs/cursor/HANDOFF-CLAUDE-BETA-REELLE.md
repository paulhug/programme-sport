# HANDOFF Claude → Cursor — corrections issues des captures réelles de la bêta 0.46

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non
intégré**. Diagnostic complet : [DIAGNOSTIC-BETA-046-REEL](../design/DIAGNOSTIC-BETA-046-REEL.md).

## 1. À reporter tel quel (CL-19, code Claude)

| Fichier | Changement | Visible |
| --- | --- | --- |
| `app-ui/…/SignatureV2.kt` | `SignatureNavigation` : libellé via `FitText`, `letterSpacing = 0.sp`, `minScale = .8f`, tag `nav-label-<id>` | « Entraînement » entier dans la barre basse |
| `experience-2027/…/health/HealthSync.kt` | `inSentence` (sigles intacts) ; état `STALE` avant une perte d'autorisation **partielle** ; fait `lost` dans `glance` ; alerte sur la dernière réussite ancienne | « Aucune lecture réussie depuis 9 jours » au lieu de « Vfc / hrv rmssd : … » |
| `experience-2027/…/today/TodayInteraction.kt`, `TodayComposer.kt` ; `app-ui/…/Today2027.kt` | `TodayEvent.OpenQuickActions` ; bouton « Changer ma séance » (tag `today-change-session`) ; feuille titrée, choix en `ListRow` ; puces seulement pour ce qui est actif | Une action au lieu de quatre puces |
| `app-ui/…/Programs2027.kt` | `MissingDetails` : « N informations à compléter », dépliable | Plus de murs orange « À préciser » |
| `app-ui/…/ProductActivityVisuals.kt`, `Glossary.kt` | `frDay`, `recorded`, accords | « 17 juil. 2026 », « 1 activité », « 118 termes » |

Aucune signature publique ne change ; `TodayEvent` gagne un cas (le `when` de `TodayInteraction` est à jour).

## 2. Hôte (Cursor) — spécifications

**N1 — le retour nomme le lieu d'où l'on vient.**
- Constat : depuis Entraînement → Outdoor, l'en-tête dit « ← Retour à Aujourd'hui ».
- Attendu : « ‹ Entraînement » (le libellé de l'onglet actif, ou celui du lieu précédent de la pile) ; dans la coque
  Outdoor, `MapFab(SportIcons.Back, "Retour vers Entraînement")`.
- Critère : le libellé du retour = le libellé de l'onglet surligné dans la barre basse, ou celui du lieu précédent.

**N2 — en-tête allégé.**
- Constat : trois icônes sans libellé sur chaque page ; ⇄ est ambigu.
- Attendu : la loupe seule à droite du titre de page, plus un « ⋮ » qui regroupe ⇄ (sous son vrai nom) et les
  réglages ; chaque icône a une description TalkBack ; cibles ≥ 48 dp.
- Critère : aucune icône d'en-tête sans nom ; le titre de page est sur la même ligne que les icônes.

**N3 — Santé, « Données et sources ».**
- Supprimer le bouton « Retour » pleine largeur (retour par l'en-tête).
- En tête : `HealthSyncGlance2027(rememberHealthSyncScene(vm, now).glance, …)` (L-CL-15).
- Les deux sources (« Samsung Health direct », « Health Connect · archive multi-sources ») deviennent des `ListRow`
  avec leur état en sous-titre. Elles ne sont plus deux boutons primaires.
- « Arrêter : trois choses différentes » et « Sources et diagnostic » sont repliés sous « Gérer les sources ».
- Critère : une seule action principale par état (celle de `SyncScene.primary`).

**N4 — Progrès.** Retirer « Votre rythme » (le calendrier `ProductActivityCalendar` de `ExerciseProgressScreen`) de la
page Progrès : `Progress2027` montre déjà la régularité. Le garder dans l'analyse détaillée.

**N5 — Entraînement, univers.** Les quatre tuiles restent. La liste dessous ne garde que : Tests physiques, Prendre
des repères, Activité libre, Historique, Matériel et charges, Douleurs et restrictions (plus de doublon de
Programmes, d'Outdoor, de la Bibliothèque ni de « Composer »).

**N6 — Bibliothèque.**
- Le lien « Course et tests · Luc Léger, Cooper, distances » quitte l'en-tête des onglets et rejoint la liste des
  tests.
- Matériel : une ligne de tête « N matériels à confirmer » au lieu de « · à confirmer » sur chaque ligne.
- Chevron unique `ListRow` (pas de « → »).

**N7 — Outdoor.** Héberger la coque L-CL-14 ([contrat](HANDOFF-CLAUDE-OUTDOOR-SHELL.md)). Cela règle aussi « Trek
multiétape / s » : la coque emploie « Étapes ».

## 3. Preuves (ce lot)

| Test | Niveau | Résultat |
| --- | --- | --- |
| `HealthSyncTest.aRemovedCategoryNeverHidesNineDaysWithoutReadingAndAcronymsKeepTheirCase` (cas exact de la capture B28) | JVM | vert |
| `TodayInteractionTest.changeMySessionOpensTheSameSheetWithoutAGesture` | JVM | vert |
| `NavigationLabels2027Test` (300 dp, police 110 %, cinq libellés entiers) | Robolectric SDK 34 | 1 / 1 |
| Non-régression : voir le [checkpoint](../evidence/claude-l-cl-18/README.md) | JVM, Robolectric, bancs | voir checkpoint |
| Police Samsung, TalkBack parlé, Galaxy | — | **non exécuté** ; la largeur réelle du libellé dépend de la police de l'appareil |
