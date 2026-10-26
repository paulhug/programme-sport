# Reçu Grokbot — L-CL-38 (moteur figures intégré)

- **Branche :** `grokbot/lcl38-moteur-integre-20261026`
- **Base :** `origin/claude/ux-refonte-20261025` @ `ad66e482` (feat graphics: receive figure engine + admit row/RDL)
- **Date :** 2026-10-26 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **SYNTHESIS_UNREVIEWED** — revue visuelle, pas validation biomécanique professionnelle.

## Synthèse

Les **13** exercices auparavant déclarés LEGACY/NONE disposent de postures AUTHORED sur le moteur Code intégré
(vues face/dos/top, haltères, banc/dossier, poulies, assise/leviers, `trunkTwist`, `hipHorizontal`, vues par étape).

| Statut pour Codex | Ids | Commentaire |
|---|---|---|
| **Prêts admission** (géométrie + lecture claire) | `arnold_press`, `cable_fly`, `cable_lateral`, `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction`, `pallof`, `woodchop` | 9 |
| **Candidats renforcés** (à confirmer œil) | `db_fly`, `thoracic`, `turkish_getup`, `hip90` | Vue dessus / multi-vues / bascule hanches — géométrie OK, lecture potentiellement trompeuse |
| **Hors lot (déjà admis)** | `bar_row`, `bar_rdl` | Ne pas recommencer |
| **Toujours candidats 3D (L-CL-37)** | `reverse_lunge`, `strict_press`, `hip_thrust`, `front_plank`, `dips`, `goblet_squat` | 2D OK ; Motion3D non fidèle sans extension Solve3 — **non touchés** |
| **Bloqués matériel** | `leg_press`, `lat_pulldown` | Axe horizontal / machines profil — pas couverts par le matériel face à axe vertical |

## Fichiers

| Chemin | Rôle |
|---|---|
| `poses2027/{13 ids}.json` | Postures rédigées |
| `illustration-admissions-lcl38.json` | Chaîne AUTHORED (13) |
| `illustration-declarations-2027.json` | `entries` vide |
| `IllustrationReview2027.kt` | `CHAINED_ADMISSIONS` += lcl38×13 |
| `authored-render-lock-lcl38.json` | 13 postures / 56 images |
| `Lcl38ReceptionTest.kt` | Réception |
| `docs/.../L-CL-38/rendus(+themes)/` | SVG+PNG clair/sombre |

## hip90

Reprise après refus Codex du profil L-CL-38 partiel : **vue face + yaw 25°**, assis (`seat`+pieds+mains), bascule via
`hipHorizontal` / `hipRotation` (scénario Code). **Pas** de déplacement de bras pour simuler la hanche.
Statut : **candidat renforcé** si la bascule reste ambiguë à la revue Codex.

## Guides L-CL-37 (ce chantier)

Aucune correction 3D forcée : les insuffisances documentées (`CANDIDATE_UNFAITHFUL_3D_IDS`) et les machines
`leg_press` / `lat_pulldown` restent hors capacité sans réécrire Solve3 / MachineKit.

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:cleanTest :exercise-visual-2027:test --dependency-verification=strict --rerun-tasks
```

Exécuté 2026-10-26 (Europe/Paris) : **115/115 OK**.

SYNTHESIS_UNREVIEWED.
