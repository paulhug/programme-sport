# L-CL-21 — Accueil Santé terminé (H6 à H11)

- Identifiant : L-CL-21
- Date : 2026-10-14
- Agent : Claude
- Famille : 05 Santé (accueil, détail d'une mesure)
- Fonctionnalité ou anomalie : fin de la remise à niveau de l'accueil Santé de la bêta 0.46 (diagnostic §5 ter, H6 à H11). Correctifs CL-22 :
  - cause de lecture typée : « attend » seulement pour un aperçu à vérifier, jamais pour une interruption, un échec, une autorisation retirée ou un état inconnu ;
  - source dite une fois par groupe et dans le détail ;
  - courbe du poids arrêtée à sa dernière pesée, avec une note qui le dit ;
  - « Tout voir » par groupe ;
  - « N mesures sans nouvelles » ;
  - mention médicale unique ;
  - libellés du catalogue clarifiés ;
  - surtitre neutre du détail ;
  - quatre défauts à 320 dp × 200 % trouvés et corrigés à la relecture.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : acc0df0e94937b0bbb7246975ac3a760f5a8233b
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-20 `3bacf322` (ancêtre)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DIAGNOSTIC-BETA-046-REEL.md` §5 quater | réponses H6 à H11, écarts avec §5 ter, cohérence entre écrans, ce qui reste |
| `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 quater | report fichier par fichier, raccords, critères d'acceptation |
| `docs/design/DESIGN-UX-HANDOFF-2027.md` v2.4.3 | règles du kit |
| `docs/evidence/claude-l-cl-21/README.md` | checkpoint |
| `experience-2027/…/health/HealthHome.kt`, `HealthCatalog.kt`, `HealthBrief.kt` ; `app-ui/…/Health2027.kt`, `HealthBrief2027.kt`, `HealthReading2027.kt` | correctifs |
| `HealthEngineTest`, `HealthBriefTest` ; `samsungTest/…/Health2027JourneyTest` (3 parcours) | preuves |

Aucune donnée personnelle ni capture n'est versionnée. Changements de signature, tous avec valeur par défaut :
- `HealthHomeInputs.reads` ;
- `HomeObject.Lines.trendNoteFr` ;
- `HealthBrief2027(showBoundary)`.

`HealthReading2027.readStatus` rend désormais `List<SourceRead>`.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `:experience-2027` (dont 5 nouveaux tests Santé) | JVM Gradle | 200 / 200 |
| Non-régression Robolectric (231 cas) | oui | 1 échec préexistant (`ProductChartGapsTest`, rouge sur `d843a02`) |
| `harness.sh test` ; banc `journeys` (dont 3 nouveaux parcours Santé) | oui | 388 / 388 ; 63 / 63 |
| Rendus 430 dp clair et sombre, 320 dp × 200 % | oui (banc desktop) | relus |
| Robolectric de `Health2027JourneyTest` | non | `samsungTest` : SDK Samsung absent |
| Galaxy, TalkBack | non | non exécuté |

## Trois versions

- Dernière livrée : acc0df0e94937b0bbb7246975ac3a760f5a8233b
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie. Cursor reporte §2 quater, fournit `PERMISSION` depuis `SyncFacts`, raccorde `syncGlance` et vérifie sur Galaxy.
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 quater.
