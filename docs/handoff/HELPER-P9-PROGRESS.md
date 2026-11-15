# HELPER-P9-PROGRESS — Progrès « Période trop dense » (P9)

Branche : `helper/p9-progress`, issue de `origin/claude/sharp-knuth-ox64hf` @ `384978f84`.
Règles : code produit seulement, aucun test modifié, aucun fichier épinglé (`tools/v2/quality`, `HealthReading2027`), pas de schéma d'archive, données SYNTHETIC uniquement.

## État de base (384978f84)
`ProgressLongitudinalJourneyTest` : **1/5** (4 échecs)
- PASS `sportOnlyPeriodSaysItAndStaysComplete`
- FAIL `selectionSurvivesRestorationWithoutLosingContext` (ComposeTimeoutException 15 s)
- FAIL `periodChangeAndCorrectionUpdateTheFacts` (ComposeTimeoutException 15 s)
- FAIL `bodyProgressReadsJournalAndHealthTogetherAndOpensTheExactPoint` (AssertionError : dernier point = journal au lieu de Santé)
- FAIL `restAndActivityAreReadSideBySideWithSourcesAndHonestAbsences` (ComposeTimeoutException 15 s)

## Cause mesurée (trace temporaire, retirée)
Trace dans `HealthDashboardProjectionStore.read` sur `restAndActivity…` (identifiants tronqués, aucune valeur) :
`days=8 dayComplete=[true×8] amb=true` ; chaque nuit qui traverse minuit est publiée par ses deux jours civils
avec des vues **identiques** (même id, mêmes observations). Exemple : `8b69d1f4/obs=[8b69d1]/unres=1` ×2 et
`bc36aa5c/obs=[bc36aa]/unres=1` ×2 (nuit montre w-4 et nuit téléphone p-2, chevauchantes mais non rapprochées :
paire candidate non résolue).

**Le diagnostic transmis ne correspond pas à la mesure** : les deux vues d'une même nuit ne diffèrent pas
d'observations (l'identité d'un épisode ne contient que les records de séance, qui touchent les deux jours et sont
donc présents dans les deux `buildDay`). La simulation domain-model (`HealthEpisodes.build` par jour civil sur le
même jeu SYNTHETIC) donne exactement les mêmes vues.

Cause réelle : `HealthEpisodeViews.singleViews` n'accepte une vue recouvrante comme « déjà vue » que si
`unresolved` est vide des deux côtés. La **même** vue répétée par deux jours, portant une paire candidate non
résolue (w-4 ↔ p-2), est donc déclarée contradictoire → `ambiguous=true` → `complete=false` →
`HealthReading2027.universe` (épinglé) renvoie `limited=true` (« Période trop dense »).

## Avancement
- [x] État de base relevé
- [ ] Cause confirmée
- [ ] Correctif
- [ ] Non-régression
