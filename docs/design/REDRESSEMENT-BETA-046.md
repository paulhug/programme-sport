# Redressement visuel après la bêta 0.46 (Galaxy S25+) — synthèse Claude, 14 octobre 2026

Direction : *une interface magnifique, simple, fluide et intuitive, avec un moteur extrêmement puissant et complet
derrière.* Références reçues (Samsung Health pour l'ensemble, AllTrails pour Outdoor) : des **références**, pas
l'état de l'application ; on s'en inspire sans les copier. Les captures réelles de la bêta ne sont pas encore reçues :
les constats ci-dessous viennent du retour propriétaire et de la lecture du code ; ils seront confirmés écran par écran
sur captures.

## 1. Défauts, causes, réponses

| Écran | Défaut (bêta) | Cause | Réponse | État |
| --- | --- | --- | --- | --- |
| Aujourd'hui | — (meilleure base, à préserver) | — | inchangé ; reçoit seulement de meilleures vignettes d'exercice (L-CL-17) | gardé |
| Outdoor | trop chargé, carte noyée | `RoutePlannerScreen` empile 19 boutons, 2 interrupteurs, ~40 textes permanents autour de la carte | **coque à carte dominante** : panneau à trois crans, recherche évidente, Boucle · A → B · Étapes, couches à onglets ; tout réglage rare rangé, rien retiré | L-CL-14 `40d4f8a` |
| Santé — synchronisation | « À jour » le 14 pour une lecture du 5 ; état illisible d'un coup d'œil | (1) lectures automatiques qui n'aboutissent pas — Cursor ; (2) la scène disait « à jour » quel que soit l'âge de la lecture — Claude | état `STALE` ; quatre faits fixes (réussite, tentative et résultat, attente, automatique) ; une ligne sur l'accueil Santé si tout va bien, carte sinon | L-CL-15 `edaed81` (UX) ; S1 à Cursor |
| Entraînement — changer de séance | seul chemin : l'Assistant (Gemma) | aucun parcours direct | **Changer ma séance** : sport → type → durée → proposition prête, trois touchers, sans assistant | L-CL-16 `353ceab` (écran) ; moteur Mistral, raccord Cursor |
| Fiches et vignettes d'exercice | deux langages visuels (5 guides 2027, 196 planches anciennes), « pompe au mur » hétérogène | les planches n'utilisaient pas le gréement 2027 | planches **redessinées** avec le personnage 2027 (os canoniques, contacts tenus, muscles de l'anatomie) ; 35 exercices au premier lot ; méthode d'extension A / B / C | L-CL-17 |
| Santé — cartes de mesures | moins lisibles que la référence | cartes textuelles, hiérarchie plate | cartes « objet » : valeur en grand, tendance courte, état et source dits ; à concevoir sur captures réelles | à faire |
| Finition générale | profondeur, hiérarchie, texte permanent, transitions | accumulation de textes d'explication permanents | règle du kit v2.0 : l'explication se déplie, ne s'affiche pas en permanence ; panneaux à crans ; transitions de profondeur | en continu |

## 2. Composants et contrats pour Cursor

| Lot | Composants | Contrat |
| --- | --- | --- |
| L-CL-14 | `OutdoorShell2027`, `MapFab`, `OutdoorSearchField2027`, `RouteModePicker2027`, `RouteSummary2027`, `OutdoorRouteActions2027`, `MapLayersSheet2027` | [HANDOFF-CLAUDE-OUTDOOR-SHELL](../cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md) |
| L-CL-15 | `SyncScene.glance`, `SyncStage.STALE`, `HealthSyncGlance2027`, `rememberHealthSyncScene` | [HANDOFF-CLAUDE-SANTE-SYNC](../cursor/HANDOFF-CLAUDE-SANTE-SYNC.md) |
| L-CL-16 | `SessionSwitch`, `SessionSwitch2027` ; capacité `switchCatalog` / `switchProposal` (Mistral Sport) | [HANDOFF-CLAUDE-CHANGER-SEANCE](../cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md) |
| L-CL-17 | `SketchRig2027`, `SketchFigure2027`, `SketchCard(sketch, id, nom)` | [HANDOFF-CLAUDE-ILLUSTRATIONS](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md) |

## 3. Immédiat / ultérieur

- **Immédiat (Cursor)** : héberger la coque Outdoor dans `RoutePlannerScreen` ; passer `syncGlance` à `Health2027` ;
  reporter L-CL-17 (aucun hôte à toucher) ; brancher « Changer ma séance » dès que le moteur est disponible.
- **Immédiat (Claude, à réception des captures réelles)** : diagnostic écran par écran, cartes de mesures Santé,
  finition (profondeur, texte permanent, transitions, barre de navigation basse).
- **Ultérieur** : illustrations A2 à A4 (barre, banc, haltères, barre fixe, kettlebell, assis, tête en bas), guides
  complets (niveau C) par ordre d'usage, captures appareil et TalkBack sur Galaxy.

Aucune de ces livraisons n'est validée Android ni Galaxy ; elles sont prouvées en JVM, Robolectric et banc desktop.
