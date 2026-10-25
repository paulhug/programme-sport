# Reçu Grokbot — L-CL-36 — croquis manquants (moteur étendu)

- **Branche de travail :** `grokbot/croquis-lcl36-work` (base moteur `claude/assistant-figures-20261025` @ `1b3df148` + ressources L-CL-34/35)
- **Branche publiée :** `grokbot/croquis-20261025` (merge moteur + lot L-CL-36)
- **Date :** 2026-10-25 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **Périmètre :** `exercise-visual-2027` ressources + `src/test` + `docs/evidence/grokbot/` uniquement. Aucun Kotlin moteur modifié par Grokbot. Pas d'APK, pas de secret.

## Admis (9) — postures rédigées + verrou de rendu

| id | Vue | Remplace | Notes |
|----|-----|----------|-------|
| `arm_circle` | front | NONE | Positions clés bas → côté → haut |
| `reverse_fly` | back | NONE | Ouverture bras ; haltères absents ; inclinaison partiellement raccourcie |
| `side_plank` | flank | NONE | Genoux puis pieds ; un seul côté |
| `cat_cow` | profile | NONE | Tronc courbé lumbar/thoracic |
| `cable_crunch` | profile | NONE | Colonne courbée + poulie/corde |
| `lateral_raise` | front | LEGACY | Sans haltères (matériel face refusé) |
| `cossack` | front | LEGACY | Un côté |
| `lateral_lunge` | front | LEGACY | Un côté |
| `wall_slide` | front | LEGACY | Mur non dessiné |

- Admission : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl36.json`
- Chaîne SHA-256 ← lcl34 : `de3136146cbbb25775af91907de54b7d6980cfe165a26ae19154cb469897a7cf`
- Verrou : `authored-render-lock-lcl36.json` (9 postures, 36 images, thème clair)
- Provenance : `SYNTHESIS_UNREVIEWED` — **non relu par un professionnel**

Rendus : [L-CL-36/rendus](L-CL-36/rendus/) · [clair/sombre](L-CL-36/rendus-themes/)

## LEGACY remplacés (4)

`lateral_raise`, `cossack`, `lateral_lunge`, `wall_slide` — retirés des déclarations LEGACY, admis AUTHORED (pending branchement).

LEGACY **conservés** (refus de remplacement trompeur) : `arnold_press`, `cable_fly`, `cable_lateral` — déclarations mises à jour (préfixe LEGACY + cause moteur).

## Refusés / encore impossibles (13) — cause technique

| id | Cause |
|----|-------|
| `hip90` | Essai réel : `seat` → PENETRATION pieds ; pieds+rotation → silhouette trop debout (raccourci cuisses). Voir [essais](L-CL-36/essais/). |
| `arnold_press` | Face + haltères + banc : matériel face refusé (DECLARATION). |
| `cable_fly` | Double poulie face : matériel face refusé. |
| `cable_lateral` | Poulie face : matériel face refusé ; sinon confondu avec `lateral_raise`. |
| `pec_deck` | Machine face : supports non supportés. |
| `reverse_pec_deck` | Machine dos : supports non supportés. |
| `hip_abduction` | Machine face : supports non supportés. |
| `hip_adduction` | Machine face : supports non supportés. |
| `db_fly` | Haltères face / vue dessus absente. |
| `pallof` | Poulie latérale face refusée ; profil invisible. |
| `woodchop` | Multi-plans + matériel : vues par étape absentes. |
| `thoracic` | Vue de dessus absente. |
| `turkish_getup` | Six étapes multi-plans : vues par étape absentes. |

Déclarations mises à jour dans `illustration-declarations-2027.json` (13 NONE restants).

## Non repris (déjà L-CL-34/35)

- `combat_shadow`, `swim_freestyle` (admis L-CL-34)
- 10 guides L-CL-35 : inchangés

## Branchement Code / Codex

Voir [NOTE-CODE-LCL36.md](NOTE-CODE-LCL36.md) (+ notes 34/35 toujours valides).

## Tests réellement exécutés

```text
export JAVA_HOME=/home/box/tools/jdk21
tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews …   # 9 × 0 écart
tools/v2/harness.sh run com.programmesport.visual.AuthoredThemePreviews …  # clair+sombre
tools/v2/harness.sh run com.programmesport.visual.AuthoredRenderLock2027 authored-render-lock-lcl36.json <9 ids>
ONLY=exercise-visual-2027 tools/v2/harness.sh test   # suite après livraison
```

Niveau de preuve : harness V2 JDK 21, checks outil + revue visuelle agent. **Pas** de validation biomécanique professionnelle. Galaxy physique : non testé.

## Fichiers touchés

- `poses2027/{arm_circle,reverse_fly,side_plank,cat_cow,cable_crunch,lateral_raise,cossack,lateral_lunge,wall_slide}.json`
- `illustration-admissions-lcl36.json`
- `illustration-declarations-2027.json`
- `src/test/resources/authored-render-lock-lcl36.json`
- `src/test/.../AuthoredRenderLock2027Test.kt`
- `docs/evidence/grokbot/croquis-20261025/L-CL-36/**`, `RECU-LCL36.md`, `NOTE-CODE-LCL36.md`

## Non faits

- Second moteur graphique : non
- Branchement `CHAINED_ADMISSIONS` / Kotlin : à Code/Codex
- APK / Release / secrets / permissions : non
