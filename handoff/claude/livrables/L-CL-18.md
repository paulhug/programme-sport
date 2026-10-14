# L-CL-18 — Bêta réelle 0.46 : diagnostic des captures Galaxy et correctifs P0 ; kit v2.4

- Identifiant : L-CL-18
- Date : 2026-10-14
- Agent : Claude
- Famille : 11 Experience (barre basse, Aujourd'hui, kit), 05 Santé (synchronisation), 13 Analyse (Progrès), programmes
- Fonctionnalité ou anomalie : diagnostic hiérarchisé des 30 captures réelles de la bêta 0.46 (P0-1 à P0-7, P1-1 à P1-8, P2), avec les références Samsung Health et AllTrails. Correctifs CL-19 : « Entraînemen » coupé ; « Vfc / hrv rmssd » et 9 jours sans lecture masqués ; quatre puces → « Changer ma séance » ; murs orange « À préciser » ; dates ISO et « 1 activités ». Spécifications hôte N1 à N7.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 43c204c2ccad47ccd8646804bfa1c4e7674590e2
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-17 `cdcdf596` (ancêtre) ; L-CL-14 (coque Outdoor) et L-CL-15 (synchronisation) pour N3 et N7

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DIAGNOSTIC-BETA-046-REEL.md` | diagnostic réel ↔ cible, priorités, apports des références |
| `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` | report §1, spécifications hôte N1 à N7 avec critères |
| `docs/evidence/claude-l-cl-18/README.md` | checkpoint (mission, captures, limites, tests, risques) |
| `app-ui/…/SignatureV2.kt`, `Today2027.kt`, `Programs2027.kt`, `ProductActivityVisuals.kt`, `Glossary.kt` | correctifs visibles |
| `experience-2027/…/health/HealthSync.kt`, `…/today/TodayInteraction.kt`, `TodayComposer.kt` | scènes |
| tests : `HealthSyncTest`, `TodayInteractionTest`, `NavigationLabels2027Test` | preuves |

Aucun de ces fichiers n'est recopié ici. Aucune capture réelle n'est versionnée (données personnelles).

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `HealthSyncTest` (cas exact de la capture B28) ; `TodayInteractionTest` | oui | oui, JVM | verts |
| `NavigationLabels2027Test` (300 dp, police 110 %) | oui | oui, Robolectric SDK 34 | 1 / 1 |
| Non-régression Robolectric `*2027*`, `*Today*`, `*Sync*`, `V2InteractionsTest` | déjà écrits | oui | verts |
| Anciens parcours `MainActivity` (lot élargi) | déjà écrits | oui, ce lot et `d843a02` | 10 échecs identiques sur les deux (préexistants) |
| `harness.sh test` ; banc desktop | — | oui | 381 / 381 ; 60 / 60 |
| Police Samsung, TalkBack parlé, Galaxy | non | non | non exécuté |

## Trois versions

- Dernière livrée : 43c204c2ccad47ccd8646804bfa1c4e7674590e2
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor reporte §1 et applique N1 à N7 (dont la coque Outdoor L-CL-14).
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §1 et §2.
