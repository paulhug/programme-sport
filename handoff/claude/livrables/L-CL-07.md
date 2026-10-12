# L-CL-07 — CL-12, `ListRow` ne cache plus un fait derrière « … »

- Identifiant : L-CL-07
- Date : 2026-10-12
- Agent : Claude
- Famille : design (composant partagé du kit) ; effet visible en 06 Outdoor (R10, R12) et partout où `ListRow` est employé
- Fonctionnalité ou anomalie : écart auto-déclaré CL-12, trouvé à la revue de R10–R12 (RV-14) — le composant `ListRow` tronquait titre et sous-titre à deux lignes avec « … », ce qui cachait des faits à 360 dp × 200 %.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 2dbbe2a0cc58757830758e837d3cfae0749085a5
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : L-CL-06 (ancêtre) ; corrige l'affichage des écrans de L-GK-03 assemblés en L-CU-04 sans les modifier

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/DesignSystem.kt` | `ListRow` : plus de `maxLines` ni d'ellipse |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/DesignSystemJourneyTest.kt` (nouveau) | les sous-titres réels de R10 / R12, sans dépassement à 360 dp × 200 % |
| `tools/v2/compose-check/compose-check.sh`, `tools/v2/compose-check/desk/PostAuditRender.kt` | test ajouté au banc ; capture `p05-list-rows` |
| `docs/design/AUDIT-CLAUDE-2027.md`, `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` (section CL-12) | écart et instructions |

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `DesignSystemJourneyTest.aListRowNeverHidesItsFactsAtLargeText` contre **l'ancien** `ListRow` | oui | oui, par Claude | **échec** attendu (« … Même nom ailleurs » finit par « … ») |
| Même test contre le nouveau `ListRow` | oui | oui | vert |
| Banc desktop `journeys` | oui | oui | 59/59 |
| Banc desktop `types`, `types-host` | — | oui | OK |
| Rendu `PostAuditRenderKt` `p05-list-rows`, 360 dp × 200 % | — | oui | relu : les trois lignes entières |
| Robolectric, Galaxy | oui (même classe) | non | non exécuté |

## Fonctionnalités

- Implémentées : `ListRow` grandit au lieu de tronquer ; signature inchangée (43 appels).
- Absentes ou partielles : les captures R10 / R12 de l'application assemblée avec ce correctif restent à produire (Cursor).

## Limites

- Les lignes longues prennent plus de hauteur, partout où `ListRow` est employé : effet voulu (kit v1.5 §3).
- Anomalies ouvertes : aucune propre au lot. Écart de revue lié encore ouvert : RV-13 (Grok).

## Trois versions

- Dernière livrée : 2dbbe2a0cc58757830758e837d3cfae0749085a5
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : audit du correctif (petit, un composant et un test) ; puis report par Cursor et nouvelles captures R10 / R12.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : reporter le hunk de `ListRow` dans `DesignSystem.kt` (et le test), sans toucher les écrans de Grok ; refaire les captures R10 et R12, clair et sombre, 360 dp × 200 % et 411 dp × 100 %.

## Extrait éventuel

aucun extrait
