# P5 — Le Fil du temps (livré le 27 octobre 2026)

Mandat : passé, présent et futur deviennent une seule continuité, sans mélanger faits et projections. Le Fil sert aussi de socle visuel au simulateur P6.

Branche `claude/ux-entrainement-20261026`, PR brouillon paulhug/programme-sport#165.

## Ce que voit la personne

**Accès :** Jour → onglet **Le Fil** (à côté d'« Aujourd'hui »). Le présent et la vie entière sont ainsi au même endroit.

1. **Le héros :**
   - le nombre d'années de pratique en chiffre géant, la date du premier fait, le nombre d'activités et de familles ;
   - avec un journal vide, il dit : « Ton fil commence aujourd'hui… ».
2. **La rivière :** une scène sombre, toujours la même en clair comme en sombre, comme l'arène.
   - **Le passé :** des colonnes pleines, empilées par famille (force, course, marche, vélo, nage, escalade, combat, mobilité, autre).
   - **Le fil :** une courbe or qui relie les hauteurs. Elle est pleine dans le passé et pointillée dans le futur.
   - **Maintenant :** une ligne or qui brille.
   - **Le futur connu :** les contours pointillés des créneaux prévus et des séances proposées par le Coach.
   - **Au-delà de l'horizon du planning :** le **brouillard**. Seules les échéances d'objectif y apparaissent, sous forme de drapeau or.
   - **Sous la ligne :** les tests (losange or) et les douleurs déclarées (point braise).
   - **Une activité sans durée connue :** une perle blanche, jamais une hauteur.
3. **La traversée :**
   - on fait glisser la rivière sous un curseur central (une colonne de verre) ;
   - chaque période franchie donne un léger retour haptique ;
   - un toucher centre une période ;
   - le pincement change d'échelle, tout comme les puces Jours, Semaines, Mois et Années ;
   - la date lue est conservée d'une échelle à l'autre.
4. **La lentille :** elle lit la période visée.
   - Une étiquette de nature : faits du journal, maintenant, intentions ou au-delà du planning.
   - Les chiffres en Barlow : activités, durée **connue**, nombre **sans durée**, kilomètres, prévus, proposés, tests, échéances.
   - La répartition par famille.
   - Les évènements, chacun avec sa nature et sa source (« Réalisé · Importé · Samsung Health », plus « Import à vérifier »).
   - Chaque évènement s'ouvre **à sa source** :
     - une séance guidée ouvre son bilan ;
     - une activité ouvre sa fiche ;
     - une proposition ouvre l'aperçu de séance ;
     - un créneau ouvre le planning ;
     - une échéance ouvre l'objectif.
5. **La légende :** elle dit ce que signifient le plein, le contour, la perle, le losange, le point et le drapeau. Elle annonce aussi, honnêtement, que sommeil et santé ne sont pas encore sur le fil.

## Règles de vérité appliquées

- **Les faits** sont les activités observées (`ActivityFacts.isObserved` : terminées ou partielles), les tests et les douleurs. Les abandons et les annulations n'y figurent pas.
- **Les intentions** sont le planning réel. C'est le même calcul que l'écran Planning (`SportPlanningBinding` puis `PlanningAgenda.scene`). Les cours annulés sont retirés. Les conflits sont dits « en conflit ».
- **Le brouillard :** au-delà de l'horizon du planning (14 jours), rien n'est inventé.
- **Les durées :** une durée inconnue est comptée à part et n'est jamais additionnée. La durée d'effort mesurée est préférée quand elle existe.
- **Provenance :** chaque évènement garde son origine (mesuré, saisi, importé, estimé…) et le nom de sa source.
- **Lecture seule :** le Fil n'écrit rien.
- **Hors du fil principal :** le calcul tourne hors du fil principal. Pendant un recalcul, la dernière scène reste affichée.
- **Santé :** aucune valeur de santé ni de sommeil n'est lue ici (voir les capacités à demander).

## Choix majeurs

| Choix | Pourquoi |
| --- | --- |
| Une rivière horizontale avec un curseur fixe | Traverser le temps se fait du pouce, comme un scrubber. On lit toujours une seule période, sans viser de petites cibles. |
| Le plein pour les faits, le contour pour les intentions, le brouillard au-delà | La distinction fait/projection se voit sans légende. Le brouillard dit honnêtement « on ne sait pas ». |
| Une seule scène sombre | La rivière est un instrument, comme l'arène. Ses couleurs de famille gardent le même contraste en clair et en sombre. |
| L'échelle Années en mois serrés | Une colonne par an écraserait trois ans en trois barres. Les mois serrés montrent les saisons de la pratique. |
| Des étiquettes de dessin à taille fixe | En grand texte, des graduations agrandies se chevaucheraient. La lecture agrandie est portée par la lentille et par TalkBack. |
| Un modèle pur (`experience-2027/.../timeline/LifeTimeline.kt`) | Testable en JVM, réutilisable par P6 (`TimelineProjection`) et par l'Assistant (une période se décrit par `describeFr`). |

## Socle de P6

`TimelineInput.projections: List<TimelineProjection>` (jour, famille, libellé, fourchette basse/haute, méthode) est prêt.

- La liste est vide tant qu'aucun moteur ne la remplit.
- P6 la dessinera en fantôme sur le futur, jamais en plein.
- Le curseur et la lentille servent tels quels pour comparer « tel qu'il est » et « et si… ».

## Accessibilité

- **La rivière :** elle porte une phrase complète par période (par exemple « Octobre 2026, maintenant, 12 activités, 9 h 30 connues… »). Elle a trois actions personnalisées : « Période précédente », « Période suivante » et « Revenir à maintenant ».
- **Mouvement réduit :** le recentrage est instantané.
- **Grand texte (×2) :** vérifié sur les captures.

## Tests et preuves

| Test | Ce qu'il couvre | Résultat |
| --- | --- | --- |
| `experience-2027` `LifeTimelineTest` | Journal vide avec futur planifié, brouillard et échéance, trois ans agrégés sans perte entre échelles, durée inconnue, provenance et réserve, marqueurs, lentille | 6/6 |
| `app-ui` `LifeThreadJourneyTest`, sur l'application réelle avec journal et planning réels | Trois ans d'histoire en clair, sombre et grand texte, et journal vide (normal et grand). Parcours : maintenant, semaine passée, années, mois, brouillard avec échéance, ouverture du fait à sa source | 5/5 |

- **Captures :** lancer avec `LIFE_THREAD_TOUR=1` et `LIFE_THREAD_OUT=<dossier>`.
- **Planches :** `docs/contracts/previews/ux-refonte-totale-20261026/05-fil-du-temps-{clair,sombre,grand}.png`.

La suite complète n'a pas été relancée pour ce lot. Seul un onglet est ajouté au-dessus de Jour.

## Capacités à demander à Codex (relais CW-UX27-005)

1. **Agrégat quotidien santé/sommeil sur plusieurs années :**
   - durée de sommeil, FC de repos, pas, et VFC si présente ;
   - lu dans la fenêtre sécurisée (`HealthWindowPrivacy`), hors du fil principal, en flux ;
   - mis en cache chiffré local ;
   - avec la provenance et un statut clair : jour lu, absent ou refusé.

   Le Fil dessinera une bande « corps » sous la rivière.
2. **Lecture du planning au-delà de 14 jours** pour les engagements récurrents (sans propositions), afin de repousser le brouillard. C'est une option du planner, pas un calcul d'interface.
3. **Moteur de projection P6 :** remplir `TimelineProjection` sur une copie, sans écriture. Chaque valeur doit avoir sa fourchette et sa méthode dite.
4. **Coût Galaxy :** mesurer le calcul des quatre échelles sur 5 ans de journal (environ 2 000 activités) et le dessin de la rivière au glisser, en images par seconde sur le S21+. Mon objectif est un calcul inférieur à 300 ms hors du fil principal et 60 i/s au glisser.
