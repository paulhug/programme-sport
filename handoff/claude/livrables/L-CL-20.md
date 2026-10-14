# L-CL-20 — Bêta réelle : accueil Santé photographié

- Identifiant : L-CL-20
- Date : 2026-10-14
- Agent : Claude
- Famille : 05 Santé (accueil)
- Fonctionnalité ou anomalie : accueil Santé de la bêta 0.46 photographié après vidage du cache (9 photos), intégré au diagnostic (H1 à H11). Défauts constatés :
  - la tête dit « rien de nouveau » sans dire que la lecture attend ;
  - une valeur ancienne d'une source est montrée alors qu'une autre source est plus récente ;
  - les silences sont dits en heures et la source est répétée ;
  - le mur de manques est complet ;
  - la FC détaillée est vide un jour sans mesure ;
  - les chiffres ne suivent pas la police de l'application.
  
  Correctifs CL-21. La restauration de navigation sort du périmètre (Android).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 3bacf322d5a7619837f5c25a85c7bc5fb3813ee3
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-19 `91192f55` (ancêtre) ; raccord `syncGlance` (L-CL-15, N3) côté Cursor

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DIAGNOSTIC-BETA-046-REEL.md` §5 ter | constats H1 à H11, ce qui reste à vérifier sur Galaxy |
| `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 ter | report, raccord demandé |
| `docs/design/DESIGN-UX-HANDOFF-2027.md` v2.4.2 | règle du kit |
| `docs/evidence/claude-l-cl-20/README.md` | checkpoint |
| `experience-2027/…/health/HealthHome.kt` ; `app-ui/…/Health2027.kt` | correctifs |
| test : `HealthEngineTest.theLatestValueWinsTheReadCauseComesFirstAndSilencesAreInDays` | preuve |

Aucune photo n'est versionnée (données de santé). Aucune signature publique ne change.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `HealthEngineTest` (cas de la photo) | JVM | 23 / 23 |
| `HealthHistory2027JourneyTest` | Robolectric SDK 34 | 4 / 4 |
| `Health2027JourneyTest` | non | `samsungTest`, SDK Samsung absent de l'environnement |
| Non-régression Robolectric (159 cas) | oui | 2 échecs hors lot : `ProductChartGapsTest` (préexistant, rouge sur `d843a02`) ; `Movement3D2027JourneyTest` (concurrence dans le lot, seul 8 / 8 deux fois) |
| `harness.sh test` ; banc desktop | oui | 383 / 383 ; 60 / 60 |
| Galaxy, police Samsung, TalkBack | non | non exécuté |

## Trois versions

- Dernière livrée : 3bacf322d5a7619837f5c25a85c7bc5fb3813ee3
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor reporte §2 ter et passe `syncGlance` à `Health2027` (N3).
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 ter.
