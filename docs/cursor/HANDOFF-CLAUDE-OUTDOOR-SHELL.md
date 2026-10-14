# HANDOFF Claude → Cursor — coque Outdoor 2027 (carte dominante)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Présentation pure : aucun moteur de routage, aucune persistance, aucune lecture réseau ni géolocalisation n'est modifié.
Les gestes de carte, la caméra, MapLibre / tuiles, l'hors ligne et le placement du départ (PR #60) restent à Cursor.

Constat de la bêta 0.46 (retour propriétaire, Galaxy S25+) : Outdoor est **trop chargé** — `RoutePlannerScreen`
(`cursor/android-convergence-2027` `55967cf3`) empile au-dessus et au-dessous de la carte 19 boutons, 2 interrupteurs et
une quarantaine de textes permanents (réglages rares, avertissements de confidentialité, crédits, explications hors
ligne). La carte n'est qu'un bloc parmi d'autres. Cible : **la carte occupe l'écran, un panneau montre ce qui sert
maintenant, tout le reste est à un geste**. Aucune capacité retirée : elles sont rangées.

## 1. Composants (`app-ui/…/adaptive/OutdoorShell2027.kt`)

| Composant | Rôle | Règles tenues (prouvées, §5) |
| --- | --- | --- |
| `OutdoorShell2027(sheet, onSheet, map, topStart, controls, locate, peek, body, actions)` | carte plein écran + panneau à trois crans `OutdoorSheet.PEEK / HALF / FULL` | la carte reçoit `PaddingValues(bottom = hauteur du panneau)` : la caméra cadre au-dessus du panneau ; boutons de carte masqués en `FULL` ; animation 260 ms, nulle en mouvement réduit |
| poignée du panneau | glisser (32 dp ou 800 dp/s), toucher (aperçu ↔ moitié), actions TalkBack « Agrandir / Réduire le panneau » | état lu : « Panneau réduit / à moitié / déplié » ; **seule** la poignée glisse le panneau : la carte garde tous ses gestes |
| `MapFab(icon, descriptionFr, onClick, badge, primary)` | bouton rond 56 dp sur la carte | nom TalkBack obligatoire ; pastille (ex. nombre de calques actifs) |
| `OutdoorSearchField2027(placeholderFr, onClick)` | entrée de recherche, ≥ 56 dp, rôle bouton | ouvre la recherche (§2), ne saisit pas sur place |
| `RouteModePicker2027(selected, onSelect)` + `RouteMode2027` | Boucle · A → B · Étapes | choix exclusif, `selectable` + rôle radio |
| `RouteSummary2027(titleFr, stats, onOpen, onClose, subtitleFr)` | parcours choisi : titre entier, 4 chiffres, fermer 48 dp | chiffres lus « Distance : 7,6 km » ; titre jamais coupé |
| `OutdoorRouteActions2027(secondaryFr, onSecondary, primaryFr, onPrimary)` | barre fixe : Télécharger · Commencer | côte à côte à parts égales ; **empilées pleine largeur dès police ≥ 130 %** ; rien de coupé à 360 dp × 200 % |
| `MapLayersSheet2027(tabs, tab, onTab, onToggle, thumbnail, onClose, footer)` + `MapLayer2027`, `MapLayerSection2027`, `MapLayerTab2027`, `LayerSwatch2027` | couches : onglets, fond exclusif (radio), calques cumulables (case), couche indisponible dite et désactivée | l'indisponibilité est **écrite** (« Aucune zone téléchargée ici »), pas seulement grisée |
| `SportIcons` | `Layers`, `Locate`, `Close`, `Back`, `Download`, `Loop`, `PointToPoint`, `Stages` | grille 24, trait 1,8 |

## 2. Où va chaque élément de `RoutePlannerScreen` (aucune suppression)

| Aujourd'hui (texte ou contrôle permanent) | Dans la coque |
| --- | --- |
| `← $returnLabel` + surtitre « OUTDOOR » | `topStart` : `MapFab(SportIcons.Back, "Retour")` ; le titre disparaît (la carte dit où l'on est) |
| « Afficher la carte en ligne », « Couper les fonds en ligne », avertissement IGN / OSM (`outdoor-live-network-paused`) | couches, onglet **Carte de base** : fond en ligne / hors ligne ; la phrase de confidentialité devient le `detailFr` du fond en ligne |
| « Placer le départ » | `controls` : `MapFab(SportIcons.Edit, "Tracer un parcours")` ; appui long sur la carte (geste Cursor) ; le flux de confirmation (`place-confirm`, `place-on-map`, `place-cancel`) reste, affiché dans le panneau `HALF` |
| « Préparer un parcours » (formulaire) | `peek` : `OutdoorSearchField2027("Où allez-vous ?")` + `RouteModePicker2027` ; distance cible, sol, sport : `body` en `HALF` |
| interrupteurs « Suggestions en ligne pendant la saisie », « Privilégier les lieux près du départ », bascule coordonnées | écran de recherche (panneau `FULL`), ligne d'options sous le champ — jamais sur l'arrivée |
| « Oublier le départ mémorisé » | recherche `FULL`, action sur la ligne « Départ mémorisé » |
| « Trouver des terrains autour du départ » | recherche `FULL`, suggestion sous le champ |
| propositions calculées, « Effacer les propositions » | `RouteSummary2027` par proposition ; « Effacer » = fermer (✕) du résumé |
| « Séance : ${plan.name} » | `subtitleFr` du résumé |
| « Un détail à compléter » | dans le `body` `HALF`, au-dessus du profil |
| profil d'altitude | `body` `HALF` : `RouteProfile2027` (inchangé) |
| « Crédits OpenStreetMap ↗ » | attribution **sur la carte**, coin bas, petite, toujours visible (obligation de licence) — dans le slot `map` |
| parcours enregistrés, « Retirer ce parcours » | `body` : `ListRow` « Mes parcours » → liste `FULL` ; « Retirer » dans le détail du parcours, avec `Receipt2027` (D6) |
| « Que reste-t-il disponible sans réseau ? » et ses 5 phrases | couches, onglet **Hors ligne**, `footer` repliable |
| textes de suivi (« Progression locale… », « Profil en consultation… ») | sortie : `OutdoorOuting2027` (D3) ; dans la coque, une seule ligne d'état dans `subtitleFr` |
| `Ma position` | `locate` : `MapFab(SportIcons.Locate, "Ma position")`, bas gauche, au-dessus du panneau |

## 3. Correspondance des modes (lecture seule du modèle)

| `RouteMode2027` | `RouteShape` (`domain-model/Routes.kt`) |
| --- | --- |
| `LOOP` (Boucle) | `GENERATED_LOOP` ; `CIRCUIT` pour une boucle tracée |
| `A_TO_B` (A → B) | `POINT_TO_POINT` ; « aller-retour » (`OUT_AND_BACK`) est une option du `body`, pas un quatrième mode |
| `STAGES` (Étapes) | `ORDERED` |

Le mode ne lance rien : il change le formulaire du `body` et ce que Cursor demande au moteur. Les modes qu'un sport ne
permet pas restent visibles et le `body` dit pourquoi (pas de mode caché).

## 4. Raccordement (Cursor)

1. `RoutePlannerScreen` devient l'hôte : `var sheet by rememberSaveable { mutableStateOf(OutdoorSheet.PEEK) }`, carte
   MapLibre dans `map = { modifier, padding -> … }` avec `padding` en marge de caméra (`contentPadding` / `fitBounds`).
2. Rien dans `peek` au-delà de la recherche, des modes **ou** du résumé d'un parcours choisi ; la liste du §2 décide du reste.
3. Couches : construire `MapLayerTab2027` depuis l'état réel (fond en ligne autorisé, zones téléchargées, calques
   affichés) ; `badge` du bouton couches = nombre de calques actifs, `null` si aucun.
4. Retour système : `FULL` → `HALF` → `PEEK` → résumé fermé → sortie d'Outdoor (fermer d'abord le plus profond, §6 du kit).
5. Tests Cursor à garder verts : ceux de `RoutePlanner` qui cherchent les tags `place-*`, `outdoor-live-network-paused`
   (le tag suit la phrase dans les couches). Nouveaux tags de la coque : `outdoor-shell`, `outdoor-sheet`,
   `outdoor-sheet-handle`, `outdoor-search`, `outdoor-mode-<MODE>`, `outdoor-actions`, `outdoor-action-primary`,
   `outdoor-action-secondary`.

## 5. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `OutdoorShell2027JourneyTest` (4) : arrivée (recherche ≥ 56 dp, 3 modes radio, boutons nommés ≥ 56 dp, aucun réglage rare, « Panneau réduit ») ; poignée toucher → moitié, glisser → déplié, boutons masqués, action TalkBack « Réduire » ; parcours choisi à 360 dp × 200 % (actions entières, chiffres lus, fermer ≥ 48 dp) ; couches (radio, cases, indisponible désactivée, onglets) | Robolectric SDK 34 | 4 / 4 |
| Non-régression `*2027*`, `*Today*`, `DesignSystemJourneyTest` | Robolectric | 108 / 108 (23 captures ignorées sans `CAPTURES_DIR`) |
| Captures `outdoor-*` ([évidence](../evidence/claude-l-cl-14/README.md)) | Robolectric | relues |
| Carte réelle (MapLibre), gestes, caméra, TalkBack parlé, Galaxy | — | **non exécuté** : la carte du banc est synthétique |

La carte du banc (`OutdoorShellDemo.kt`, sources de test) est dessinée et marquée « Carte synthétique · banc » ; le
parcours est la géométrie de démonstration du banc Outdoor, ses chiffres sont lus sur le même profil que le graphique.
Rien de cela n'entre dans le produit.
