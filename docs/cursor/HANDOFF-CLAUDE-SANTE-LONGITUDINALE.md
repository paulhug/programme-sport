# HANDOFF Claude → Cursor — Santé longitudinale (historique multi-années)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Lecteurs, stockage, synchronisation et navigation Android restent à Cursor : ce lot ne les modifie pas.

## 1. Examen (ce qui existait, ce qui manquait)

Rendus Robolectric de `HealthHistory2027` sur données **synthétiques** (FC au repos 2019–2026, deux sources, 2021 vide,
première année commencée en mars, année en cours), 360 dp × 200 % et 411 dp × 100 %, clair et sombre.

**Déjà suffisant, conservé** : années → mois → jours → journée (toucher, double toucher, pincer, boutons et actions
TalkBack) ; une source à la fois, jamais de moyenne entre producteurs ; vide dit, jamais zéro ; au plus 120 colonnes,
échelle recommandée (≤ 62 jours, ≤ 36 mois, sinon années) ; totaux par intervalle seulement s'ils sont vérifiés ;
couverture et effectifs ; écran d'une mesure trop dense → « Cette période se lit par mois ou par années » vers
l'historique (déjà raccordé chez Cursor, `HealthHistoryHost2027`). Synchronisation (`HealthSync`) : source, dernier
essai, dernier succès, erreur, pause, interruption, « Reprendre » volontaire, arrêts expliqués — **suffisant, non
modifié**.

**Défauts démontrés, corrigés** (CL-15) :

| # | Constat sur les rendus | Correction |
| --- | --- | --- |
| 1 | « Mois » sur trois années : la puce **« Années »** paraissait choisie (elle suivait le fil d'Ariane) | `ResolutionChoice.selected` = échelle montrée |
| 2 | Refus : « l'archive a changé **ou** la période est trop dense », « choisissez une échelle plus large » sans bouton | `HistoryRead.TooDense` distinct de `Refused` ; trop dense → bouton « Voir par année » / « Ouvrir 2026 » (lecture entière) ; archive modifiée → « Réessayer » seul |
| 3 | Année et mois en cours, première année partielle : présentés comme entiers | `HistoryColumn.partialFr` (« en cours », « depuis le 4 mars 2019 », « jusqu'au 30 juin 2025 ») ; colonne pâle, moyenne en cercle creux, légende |
| 4 | Aucune comparaison | `HistoryColumn.compareFr` : écart avec la période précédente qui a des mesures, arrondi comme les valeurs, avec les effectifs ; « trop peu de mesures » sous 3 ; rien au jour pour une mesure quotidienne ; totaux vérifiés seulement |
| 5 | 360 dp × 200 % : la graduation « 50 » recouvrait « janv », « 64 » et « 62 » se superposaient | graduation au-dessus de sa ligne ; une graduation qui en chevaucherait une autre est omise (sa ligne reste) |
| 6 | 200 % : lecture de la colonne écrasée en colonne étroite à côté d'« Ouvrir » | `LabelAndTrailing` : « Ouvrir » passe dessous |
| 7 | « 2780 jours : choisissez d'abord une période plus courte » sans dire comment | « … : ouvrez un mois pour lire ses jours » / « ouvrez une année pour lire ses mois » |
| 8 | Accueil, nuit, séance trop denses : « Lecture indisponible… Réessayer » (qui échouerait pareil) | `SanteDense` : la phrase vraie et « Toutes mes données » |

## 2. Contrat de raccordement (Cursor)

1. **`readHealthHistory2027`** (base Cursor) : rendre `HistoryRead.TooDense` quand la synthèse ou une agrégation est
   limitée (`summary.limited`, `read.limited`), et garder `HistoryRead.Refused` pour l'archive modifiée pendant la
   lecture (`receipt != stamp()`) et l'échec de lecture. Rien d'autre ne change dans le lecteur.
2. **`HealthHistoryHost2027`** : `onCrumb(scene.fallback)` est déjà le geste de navigation (`::navigate`) ; aucun
   paramètre nouveau. La puce suit `ResolutionChoice.selected`.
3. Reporter `HealthHistory.kt`, `HealthHistory2027.kt`, les trois appels `SanteDense` de `Health2027.kt`, et les tests
   `HealthHistoryTest`, `HealthHistory2027JourneyTest`.
4. `HistoryRead` gagne un cas : un `when` exhaustif de la base Cursor sur `HistoryRead` doit le traiter (le compilateur
   le signale).

## 3. Ce que ce lot ne fait pas

- Pas de lecture partielle d'une période dense, jamais (« rien n'est montré à moitié »).
- Pas de comparaison « même mois l'an passé » : la fenêtre lue ne la contient pas toujours ; elle demanderait une
  seconde lecture, à arbitrer avec les performances de Cursor.
- Performance des lecteurs sur des millions de points, mémoire, Galaxy : Cursor. Le graphe, lui, ne dessine jamais plus
  de 120 colonnes, quel que soit le nombre de mesures.

## 4. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `HealthHistoryTest` (9, dont 5 nouveaux : trop dense et repli, échelle choisie, périodes incomplètes, comparaison sans précision inventée, totaux vérifiés) | JVM | 9 / 9 ; `:experience-2027:test` 178 / 178 ; banc `harness.sh test` 361 / 361 |
| `HealthHistory2027JourneyTest` (4, dont 2 nouveaux : trop dense → un geste → lecture entière, puce, incomplète, écart, légende ; graduations sans chevauchement à 360 dp × 200 %) | Robolectric SDK 34 | 4 / 4 |
| Non-régression Robolectric `*Health*`, `*FirstUse*` | Robolectric | 93 / 94 : l'échec `AuditResetIntegrationTest` est l'un des 59 parcours anciens recensés en L-CL-09, sans lien |
| Banc desktop `compose-check.sh journeys` | Compose desktop | 60 / 60 |
| `SanteDense` (accueil, nuit, séance) | compilation Android ; pas de test qui force une lecture trop dense dans ces trois écrans | non exécuté au rendu |
| TalkBack parlé, émulateur, Galaxy, archive réelle volumineuse | — | non exécuté |

Rendus : [`docs/evidence/claude-l-cl-12/`](../evidence/claude-l-cl-12/README.md).
