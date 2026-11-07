# L-CL-05 — Reçu « Annuler » (D6), emplacement de guidage (D3), carte des muscles (R22), kit v1.4

- Identifiant : L-CL-05
- Date : 2026-10-12
- Agent : Claude
- Famille : transverse (D6, toutes les écritures réversibles) ; 06 Outdoor (D3) ; 12 Pédagogie (R22)
- Fonctionnalité ou anomalie : composant `Receipt2027` ; contrat `GuidanceLine` / `OffRouteLine` et politique d'alerte en données ; emplacement `guidance` dans la sortie Outdoor ; carte face / dos des muscles dans la fiche d'exercice.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : f7f972007f3d82f3202de1fb8385cc72b61f54d8
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : L-CL-04 (ancêtre) ; D3 : adaptateur `LiveGuidance` de Grok (non livré), service de premier plan et notification de Cursor ; D6 : utilisé par les écrans de Mistral Lab et Grok ; R22 : compilation Android par Cursor

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `app-ui/…/adaptive/States2027.kt` | `Receipt2027`, `RECEIPT_UNDO_MS` |
| `experience-2027/…/outdoor/OutdoorGuidance.kt` (nouveau) | `GuidanceLine`, `OffRouteLine`, `GuidanceEvent`, `GuidanceAlertRule`, `OutdoorGuidance.rule` / `alertsDue` |
| `app-ui/…/adaptive/OutdoorRoute2027.kt` | `OutdoorOuting2027(…, guidance = null, returnToStart = null)`, ligne de manœuvre, bandeau hors tracé |
| `app-ui/…/adaptive/Pedagogy2027.kt` | `ExerciseAnatomyFigure`, `MuscleMap2027` |
| `app-ui/…/adaptive/ExerciseAnatomyFigure2027.kt` (nouveau, **Android seulement**) | préparation native de la carte |
| `app-ui/…/adaptive/ExerciseDetails.kt` | un argument `anatomy = …` |
| `app-ui/src/test/…/States2027JourneyTest.kt` (nouveau), `OutdoorRoute2027JourneyTest.kt`, `Pedagogy2027JourneyTest.kt` ; `experience-2027/src/test/…/OutdoorGuidanceTest.kt` | tests |
| `tools/v2/compose-check/desk/PostAuditRender.kt`, `tools/v2/compose-check/glue-stubs/` | rendu de banc, stubs de vérification de types |
| `docs/design/*` (kit v1.4), `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` (sections D6, D3, R22) | kit et instructions |

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| JVM `tools/v2/harness.sh test` | oui | oui, par Claude | 348/348 (dont `OutdoorGuidanceTest` 5) |
| Banc desktop `types`, `types-host` | — | oui | OK |
| Types de `ExerciseAnatomyFigure2027.kt` contre stubs de signatures | — | oui | OK — **pas une compilation Android** |
| Banc desktop `journeys` | oui | oui | 58/58 (`States2027JourneyTest` 4, sortie Outdoor +3, pédagogie +1) |
| Rendus `PostAuditRenderKt` | — | oui | clair, sombre, 360 dp × 200 % relus |
| Gradle Android (compilation du fichier Android), Robolectric, émulateur | oui pour les parcours | non | non exécuté |
| Galaxy, TalkBack réel (annonce « Hors tracé », guidage écran éteint) | non | non | non exécuté |

## Fonctionnalités

- Implémentées : reçu après effet, « Annuler » 10 s (prolongé si le système le demande), une seule fois, absent pour l'irréversible ; ligne de guidage et bandeau hors tracé (prudence, annoncé une fois), retour sur le tracé dit 5 s ; politique d'alerte D3 §4 en données testées ; carte des muscles R22 avec légende en mots, noms écrits conservés.
- Absentes ou partielles : guidage réel (aucun adaptateur, aucun service, aucune notification) ; vibration, son et voix (Cursor) ; écritures réversibles des autres écrans (propriétaires) ; capacité « Annuler » par correction au journal (Cursor).

## Limites

- Sans `guidance`, la sortie Outdoor est strictement inchangée ; sans `anatomy`, la fiche aussi.
- Le fichier Android R22 n'est pas compilé ici.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : f7f972007f3d82f3202de1fb8385cc72b61f54d8
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : audit ; puis adaptateur `LiveGuidance` → `GuidanceLine` (Grok).
- Responsable : Mistral Audit, puis Grok et Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, sections D6, D3 et R22, et la simulation de report sur `1d77615` (un seul conflit, trivial, en fin d'`OutdoorRoute2027.kt`). Ne pas inventer de guidage : `guidance` reste `null` sans adaptateur qualifié.

## Extrait éventuel

aucun extrait
