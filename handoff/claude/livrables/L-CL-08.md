# L-CL-08 — Revue esthétique, passage 2 : R10, R11, R12 assemblés ; kit v1.5

- Identifiant : L-CL-08
- Date : 2026-10-12
- Agent : Claude
- Famille : 06 Outdoor (revue) ; design (kit v1.5)
- Fonctionnalité ou anomalie : décision esthétique attendue sur les rendus de L-CU-04 (écarts « Descendre » coupé, sous-titres ellipsés ; anomalie MA4-05 côté revue).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : cf031a070d5d091da49ee58b0f315f51781f2ea2
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : rendus `docs/cursor/revue-outdoor-r10-r12/` sur `cursor/android-convergence-2027` à `b51a5998db864155b4aab536bdaf74df1363c4d8` ; lot Grok L-GK-03 `c25aff04` ; correctif L-CL-07

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/REVUE-ESTHETIQUE-2027.md`, section « Passage 2 » | constats, règles citées, gravités, corrections, responsables, verdict |
| `docs/design/DESIGN-UX-HANDOFF-2027.md` (v1.5, §3 et §18), `docs/design/README.md` | kit v1.5 |
| `docs/contracts/CLAUDE-WORK-RELAYS.md` (CW-DESIGN-010) | relais pour Cursor |

Les PNG revus restent sur la branche Cursor ; ils ne sont pas recopiés.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Lecture des vingt rendus (banc desktop, 360 dp × 200 %, clair et sombre) | — | oui, par Claude | constats ci-dessous |
| Lecture des sources `PlaceSearch2027.kt`, `LongRoutes2027.kt`, `OfflineZones2027.kt`, `OutdoorPlanning.kt` à `b51a5998` | — | oui | cause de chaque écart localisée |
| Application sur appareil, TalkBack, Galaxy, 411 dp × 100 % | non | non | non exécuté, non fourni |

## Conclusions (conformité objective et décision esthétique séparées)

| ID | Écran | Constat | Nature | Gravité | Correction | Responsable |
| --- | --- | --- | --- | --- | --- | --- |
| RV-13 | R11 | « Descendre » coupé en « Descen / dre » | conformité objective (kit §8) | Bloquant | `ActionPair` pour Monter / Descendre | Grok |
| RV-14 | R10, R12 | « … » cache « Canada · Même nom ailleurs » et « l'ancien fond, s'il existe, est conservé » | conformité objective (§1.3, §7, §8) | Bloquant | défaut du composant du kit : corrigé en L-CL-07 | Claude (fait), Cursor (report) |
| RV-15 | R10 lecture | guillemet fermant seul à la ligne | décision esthétique (règle ajoutée au kit v1.5) | Mineur | espaces insécables dans les guillemets | Grok |
| RV-16 | R10 | loupe en tête d'un résultat de lieu | décision esthétique | Mineur | `SportIcons.Routes` | Grok |

Conforme sur ces rendus : titres sans mot coupé, états de lecture, d'échec et vides, thème sombre, cibles 48 dp, honnêteté des faits (aucune distance inventée, aucune zone déclarée prête par l'écran).

**Verdict esthétique** : R10, R11, R12 **non validés esthétiquement — corrections demandées**. Ce verdict porte sur des rendus du banc desktop de composants raccordés ; il ne valide pas l'application Android assemblée et n'est ni Validé Android ni Validé Galaxy.

## Fonctionnalités

- Implémentées : décision rendue sur les deux écarts signalés par Cursor et sur deux écarts supplémentaires ; règles du kit v1.5.
- Absentes ou partielles : validation esthétique finale de R10–R12, après correction de RV-13 et report de L-CL-07.

## Limites

- À vérifier sur l'application assemblée : l'état vide de R11 n'a pas d'action dans le composant ; la première action réelle doit être visible dans `RoutePlanner`, juste au-dessus.
- Anomalies ouvertes : RV-13 (Grok), RV-14 jusqu'au report de L-CL-07, RV-15 et RV-16 (mineurs).

## Trois versions

- Dernière livrée : cf031a070d5d091da49ee58b0f315f51781f2ea2
- Dernière auditée : aucune
- Intégrée : aucune (document de revue ; rien à intégrer)

## Statut d'audit

non audité (revue esthétique, hors du périmètre de qualification technique)

## Prochaine action

- Action : Grok corrige RV-13 sur sa branche et republie ; Mistral Audit qualifie ; Cursor reporte L-CL-07 et le correctif de Grok, refait les captures ; Claude rend la validation esthétique au passage 3.
- Responsable : Grok, Mistral Audit, Cursor, puis Claude.

## Instruction d'intégration

Ne rien retoucher dans les écrans de Grok côté Cursor (RV-13 se corrige chez Grok). Reporter L-CL-07 quand il est qualifié. Fournir ensuite les captures R10 et R12 (360 dp × 200 % et 411 dp × 100 %, clair et sombre) pour le passage 3.

## Extrait éventuel

aucun extrait
