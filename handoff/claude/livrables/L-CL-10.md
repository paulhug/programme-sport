# L-CL-10 — Revue esthétique passage 3 (R10–R12 assemblés), CL-13, kit v1.6

- Identifiant : L-CL-10
- Date : 2026-10-13
- Agent : Claude
- Famille : 06 Outdoor (revue R10, R11, R12) ; transverse (composant `ListRow` du kit)
- Fonctionnalité ou anomalie : verdict esthétique du passage 3 sur l'assemblage Cursor ; correctif mineur CL-13 (icône et chevron de `ListRow` à hauteur du titre quand la ligne grandit).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 9bcd1c7ea0f697d2ad578eea92ee19135cd34820 (code CL-13 : `89524b4de2f4e0e11f4c477661a76807c9239ea7`)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : assemblage Cursor `49fba88238bc07b25a084788bc42124a36737a1c` (L-GK-10 `5720ba9b` et L-CL-07 `2dbbe2a0` reportés) ; L-CL-09 `102f8289` (ancêtre, fiche en PR #26)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/REVUE-ESTHETIQUE-2027.md`, section « Passage 3 » | verdict, écarts RV-13 à RV-16, grille, CL-13, choix notés sans demande |
| `app-ui/…/adaptive/DesignSystem.kt` (`ListRow` seulement) | CL-13 : icône et chevron centrés sur la tête de la ligne (titre + première ligne du sous-titre) ; signature inchangée |
| `app-ui/src/test/…/DesignSystemJourneyTest.kt` | `theIconAndChevronStayBesideTheTitleWhenARowGrows` (nouveau) ; test CL-12 conservé |
| `docs/design/DESIGN-UX-HANDOFF-2027.md`, `README.md`, `AUDIT-CLAUDE-2027.md`, `HANDOFF.md` | kit v1.6, CL-13 au dossier d'audit, état |

Aucun de ces fichiers n'est recopié ici.

## Verdict de la revue

**R10, R11 et R12 sont validés esthétiquement** sur l'assemblage `49fba882` (40 captures du banc desktop, 360 dp × 200 % et 411 dp × 100 %, clair et sombre). RV-13, RV-14, RV-15 et RV-16 sont levés. Aucun défaut bloquant ni majeur. Un défaut mineur nouveau, dans le composant du kit, est corrigé par Claude (CL-13) ; aucune action n'est demandée à Grok, aucun écran n'est à modifier. Ce n'est ni Validé Android ni Validé Galaxy.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `DesignSystemJourneyTest.theIconAndChevronStayBesideTheTitleWhenARowGrows` contre l'ancien `ListRow` | oui | oui, Robolectric SDK 34, par Claude | échec attendu (icône à 81 hors de [11, 78]) |
| `DesignSystemJourneyTest` (2 tests) contre le nouveau `ListRow` | oui | oui, Robolectric | 2 / 2 |
| `Pedagogy2027JourneyTest`, `HealthHistory2027JourneyTest` (emploient `ListRow`) | déjà écrits | oui, Robolectric | 8 / 8, 2 / 2 |
| Captures Robolectric de `ListRow` (360 dp × 200 % clair et sombre, 411 dp × 100 %) | temporaire, non versionné | oui | relues : icône et chevron à hauteur du titre ; ligne de deux lignes inchangée |
| Suite complète, émulateur, Galaxy, TalkBack | non | non | non exécuté (preuves de compilation déjà en L-CL-09) |

## Limites

- Revue sur banc desktop : pas de téléphone, pas de TalkBack.
- CL-13 n'est pas dans l'assemblage `49fba882` ; il n'en conditionne pas le verdict.
- Écrans Journal et Sources de Mistral Lab avec le nouveau `ListRow` : non revus, pas encore assemblés.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : 9bcd1c7ea0f697d2ad578eea92ee19135cd34820
- Dernière auditée : aucune
- Intégrée : aucune (CL-13) ; R10–R12 revus sur l'assemblage `49fba882`

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie CL-13 (`89524b4d`) ; Cursor le reporte (corps de `ListRow` et `DesignSystemJourneyTest`), sans autre raccord.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : remplacer le corps de `ListRow` dans `DesignSystem.kt` par celui de `89524b4d` (imports `Box`, `heightIn`, `LocalDensity`, `testTag`) et reprendre `DesignSystemJourneyTest.kt`.
