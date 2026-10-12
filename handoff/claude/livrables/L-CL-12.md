# L-CL-12 — Santé longitudinale : historique multi-années lisible, sans impasse ni précision inventée ; kit v1.8

- Identifiant : L-CL-12
- Date : 2026-10-13
- Agent : Claude
- Famille : 08 Santé connectée (historique long, états trop denses) ; 11 Experience (kit)
- Fonctionnalité ou anomalie : l'historique années → mois → jours est conservé ; une période trop dense mène d'un geste à une lecture entière ; les périodes incomplètes sont dites ; chaque période lue dit son écart avec la précédente ; graduations lisibles à 200 % ; accueil, nuit et séance trop denses ne proposent plus un « Réessayer » voué à l'échec (CL-15).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : d13e5734323cbbaebb5e1b1244d38e46e531f0ca (code `62847657`, captures régénérables `d13e5734`)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-11 `ae7b4e7e` (ancêtre, PR #31) ; Cursor : `HistoryRead.TooDense` dans `readHealthHistory2027`

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/health/HealthHistory.kt` | `HistoryRead.TooDense`, repli (`fallback`), `ResolutionChoice.selected`, `HistoryColumn.partialFr` / `compareFr`, consignes d'échelle |
| `app-ui/…/adaptive/HealthHistory2027.kt` | puce = échelle montrée ; un seul geste qui aboutit ; colonne incomplète pâle ; lecture en `LabelAndTrailing` ; graduations sans chevauchement |
| `app-ui/…/adaptive/Health2027.kt` | `SanteDense` pour l'accueil, la nuit et la séance trop denses |
| `experience-2027/src/test/…/HealthHistoryTest.kt`, `app-ui/src/test/…/HealthHistory2027JourneyTest.kt` | tests |
| `app-ui/src/test/…/ExperienceCaptures2027Test.kt` | captures de revue L-CL-11 et L-CL-12, ignorées sans `CAPTURES_DIR` |
| `docs/cursor/HANDOFF-CLAUDE-SANTE-LONGITUDINALE.md` | examen, défauts, contrat Cursor, limites |
| `docs/evidence/claude-l-cl-12/README.md`, `docs/evidence/claude-l-cl-11/README.md` | captures (PNG non versionnés, commande de régénération) |
| `docs/design/*` (kit v1.8, CL-15), `HANDOFF.md` | kit et état |

Aucun de ces fichiers n'est recopié ici.

## Examen

Rendus Robolectric sur données synthétiques (2019–2026, deux sources, année vide, première année partielle, année en cours), 360 dp × 200 % et 411 dp × 100 %, clair et sombre. Conservés parce que suffisants : navigation années → mois → jours → journée (toucher, double toucher, pincer, boutons, actions TalkBack), une source à la fois, vide dit, 120 colonnes au plus, totaux vérifiés seulement, renvoi de l'écran d'une mesure vers l'historique, présentation de la synchronisation (source, dernier succès, erreur, pause, reprise volontaire). Corrigés : les huit défauts du tableau §1 du HANDOFF.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `HealthHistoryTest` (5 nouveaux : trop dense et repli, échelle choisie, périodes incomplètes, écart sans précision inventée, totaux vérifiés) | oui | oui, JVM | 9 / 9 ; `:experience-2027:test` 178 / 178 ; banc `harness.sh test` 361 / 361 |
| `HealthHistory2027JourneyTest` (2 nouveaux : un geste mène d'une période dense à une lecture entière ; graduations sans chevauchement à 360 dp × 200 %) | oui | oui, Robolectric SDK 34 | 4 / 4 |
| Non-régression `*Health*`, `*FirstUse*` | déjà écrits | oui, Robolectric | 93 / 94 ; l'échec `AuditResetIntegrationTest` est un des 59 parcours anciens recensés en L-CL-09 |
| Banc desktop `compose-check.sh journeys` | — | oui | 60 / 60 |
| `ExperienceCaptures2027Test` (15 captures) | oui | oui, avec `CAPTURES_DIR` ; ignorés sans | 15 / 15, captures relues |
| `SanteDense` (accueil, nuit, séance) | non | compilé ; aucun test ne force une lecture trop dense dans ces écrans | non exécuté au rendu |
| TalkBack parlé, émulateur, Galaxy, archive réelle volumineuse | non | non | non exécuté |

Niveau : JVM et Robolectric. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : celles de la ligne « Fonctionnalité ».
- Absentes ou partielles : le lecteur de Cursor rend encore `Refused` pour une lecture trop dense ; tant que le raccord n'est pas fait, l'écran montre le message « archive modifiée » dans ce cas. Pas de comparaison « même période l'an passé » (seconde lecture à arbitrer avec les performances).

## Limites

- Données synthétiques ; performances et mémoire sur une archive réelle volumineuse : Cursor et Galaxy.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : d13e5734323cbbaebb5e1b1244d38e46e531f0ca
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor fait le raccord `HistoryRead.TooDense` et reporte les fichiers.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-SANTE-LONGITUDINALE.md` §2.
