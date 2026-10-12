# Revue esthétique — R10, R11, R12 — passage 1

Ce fichier est le passage 1, sur `c25aff04` assemblé à `b51a5998`. Il reste l'archive des écarts alors vus (« Descendre » coupé, ellipse). Le passage 3, après le report qualifié, est `docs/cursor/REVUE-PASSAGE3-R10-R12.md`. Les PNG de ce passage 1 ne sont pas remplacés.

12 octobre 2026. Dépôt `paulhug/programme-sport`, branche `cursor/android-convergence-2027`.
Lot pris : PR #10, branche `grok/ui-2027-outdoor-cursor`, HEAD `c25aff043400d45114fa038cbccb8932fb9f67bb`.
Kit déjà dans ce HEAD : `docs/design/DESIGN-UX-HANDOFF-2027.md`, v1.1, source Claude `637c6d5525b2cc230eaf034fb9dd51d9bc5309f0`.
Critères demandés : kit §15.4 (360 dp × police 200 %) et §15.5 (thème sombre).

Cursor a raccordé les trois écrans. Il ne les a pas redessinés. Aucune APK, aucune Release, aucune fusion vers `main`.
PR #9 (`grok/ui-2027-outdoor`, `49b50bb`) est fermée sans fusion.

Statut : **intégrés techniquement — validation esthétique en attente**. Ce n'est pas une acceptation définitive.

## Rendus

Banc desktop `tools/v2/compose-check`, `DESK_WIDTH_DP=360`, `DESK_FONT_SCALE=2`, `RENDER_MAIN=demo2027.OutdoorPlanningRenderKt`.
Ce banc n'est pas un téléphone, pas TalkBack, pas un Galaxy.

| Dossier | Contenu |
| --- | --- |
| `docs/cursor/revue-outdoor-r10-r12/360-200/` | dix PNG, thème clair |
| `docs/cursor/revue-outdoor-r10-r12/360-200-sombre/` | dix PNG `dark-*` |

| Fichier | Écran | Faits du banc |
| --- | --- | --- |
| `r10-lieux` | `PlaceSearch2027` | deux « Annecy », phase prête, aucun choix |
| `r10-lieux-vide` | idem | requête vide, aucun lieu |
| `r10-lieux-lecture` | idem | phase lecture |
| `r10-lieux-echec` | idem | phase échec, « Lyon » |
| `r11-itineraire` | `LongRoutes2027` | liaison 4,2 km puis boucle sans distance |
| `r11-itineraire-vide` | idem | aucune partie |
| `r12-zones` | `OfflineZones2027` | Vercors prêt, 12 Mo ; Chartreuse absente |
| `r12-zones-vide` | idem | aucune zone |
| `r12-zones-lecture` | idem | phase lecture |
| `r12-zones-echec` | idem | Vercors en échec |

Les faits des PNG sont synthétiques, pour montrer les états de l'écran. L'hôte produit, lui, ne fournit que des faits déjà calculés (voir plus bas). L'état `ABSENT` de Chartreuse est un fait du banc : l'hôte ne l'émet pas pour un paquet enregistré.

## Écarts vus sur ces captures

À juger selon le kit §15. Gravité proposée, pas une décision esthétique.

1. **R11, mot coupé.** À 360 dp × 200 %, le bouton « Descendre » se coupe en « Descen » / « dre » dans les deux parties (`r11-itineraire.png` et `dark-r11-itineraire.png`). La cible reste affichée, hauteur minimale 48 dp (`LongRoutes2027`). Proposition : **bloquant** au sens du §15.4 (mot coupé). Cursor ne retouche pas l'écran.
2. **R10, sous-titre ellipsé.** « commune · Haute-Savoie, France » et « commune · Nouvelle-Écosse, Canada » finissent par « … » (`r10-lieux.png`, clair et sombre). Le titre « Plusieurs lieux portent ce nom » passe à la ligne sur des mots entiers. Proposition : **bloquant** si l'ellipse cache un mot utile au choix du lieu ; Claude tranche.
3. **R12.** Titre, phrase d'absence et lignes « Disponible sans réseau · 12 Mo » / « Pas de fond pour cette zone » tiennent sans ellipse sur ces captures, clair et sombre. Rien à signaler de plus sur cet échantillon.

TalkBack, contraste mesuré et appareil réel : non produits ici.

## Raccord d'hôte

Fichier : `app-ui/.../adaptive/RoutePlanner.kt`. Traduction des faits : `experience-2027/.../outdoor/OutdoorPlanningBinding.kt`.

| Écran | Scène | D'où viennent les faits |
| --- | --- | --- |
| `PlaceSearch2027(scene, onChoose, onRetry)` | `OutdoorPlanning.places` | `controller.search` déjà appelé par le planificateur ; résultats `state.places` |
| `LongRoutes2027(scene, onMoveUp, onMoveDown)` | `OutdoorPlanning.route` | étapes `stops` ou tronçons `state.segments` déjà tenus par l'hôte |
| `OfflineZones2027(scene, onOpen, onRetry)` | `OutdoorPlanning.zones` | `offline.summaries` déjà lus ; ouverture = `openSaved` existant ; nouvel essai = `refresh()` |

La distance affichée est `route.distanceM` déjà comptée, et seulement si le tronçon est `READY`. `repeats` reste 1. Un tronçon encore en calcul, ou une étape sans tronçon, a une distance nulle : le total ne la remplace pas par une somme.

Conservé du même HEAD, sans réécriture : `diagnosticsEnabled = snapshot.settings.developerDiagnosticsEnabled` ; le diagnostic de position de `NativeMap` n'apparaît que si la position et le mode développeur sont actifs ; cible 48 dp.

## Ce qui n'est pas branché

- Aucun géocodeur, aucun index de lieux, aucun calcul de tracé et aucun téléchargement ajoutés par ces écrans.
- La distance « à vol d'oiseau » de l'ancienne tuile de terrain n'a pas de champ dans `PlaceSearchScene`. Elle n'est pas réinventée.
- Une boucle générée sans étape et sans tronçon ne reçoit pas de parties synthétiques.
- Si le nombre de tronçons diffère du nombre d'étapes, Monter / Descendre ne déplace rien.
- `onRetry` des zones relit le magasin local (`refresh()`). Il ne relance pas un téléchargement.
- `PARTIAL` n'est jamais produit : l'hôte n'a pas ce fait. `ABSENT` n'est pas appliqué aux paquets enregistrés.
- Le second `OfflineMapPanel`, plus bas dans la page, n'a pas un second `OfflineZones2027`.
- R13 (D3) et R26 ne sont pas commencés.
- Le laboratoire `programme-sport-lab` n'entre pas dans cet assemblage.

## Réserve GEO-S-01

Inchangée, non corrigée, non retirée du registre. Texte : `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`. Un fichier `.lock` qui est un lien crée sa cible extérieure. Ce n'est pas un trou de cet assemblage.

## Tests

| Niveau | Résultat |
| --- | --- |
| JVM `OutdoorPlanningTest` | 12/12 |
| JVM `OutdoorPlanningBindingTest` | 5/5, dont « 6 km » pour 4 200 m + 1 800 m, sans multiplication |
| `compileDebugAndroidTestKotlin` | succès, vérification stricte, SDK local hors dépôt |
| `OutdoorPlanning2027InstrumentedTest` (9) et `OutdoorPositionDiagnosticInstrumentedTest` (1) | **compilés, non lancés** : l'émulateur `emulator-5554` est resté hors ligne, `boot_completed` non atteint |
| Banc desktop des rendus | 10 clairs + 10 sombres, après correction du fond du banc (une capture ne garde plus les pixels de la scène précédente) |
