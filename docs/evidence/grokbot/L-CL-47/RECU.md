# L-CL-47 — Reçu Grokbot (guides intégrables)

**Branche** : `grokbot/lcl47-guides-integrables-20261027`  
**Base** : `77c807eb` = HEAD [#211](https://github.com/paulhug/programme-sport/pull/211) (L-CL-46)  
**Mission** : maturation + proposition d'admission concrète (sous-groupe quotidien) + FaultStudy + burpee documenté.  
**Provenance** : SYNTHESIS_UNREVIEWED.

## Tests (XML exact)

```
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

JDK21 `/home/box/tools/jdk21`

**TOTAL=158 · OK=157 · SKIP=1 · FAIL=0**

- SKIP préexistant (`Candidate3DPreviewTest` / assume) — inchangé.  
- Aucun test ignoré pour greenwash.  
- FaultStudy : catalogue 29, vert.  
- + `Lcl47GuidesTest` (parité 4 admis + burpee transitions).

## Proposition

| Statut | N | Ids |
|--------|--:|-----|
| **Admissible** (proposé GUIDE) | **4** | farmer, db_step_up, bear_crawl, hanging_knee |
| **Réservé** (candidat) | **3** | burpee, bulgarian_split, box_jump |
| **Différé** | **11** | dead_hang + 6 L-CL-37 + leg_press + lat_pulldown + sled_push + sled_pull |

Détail décisions : `DECISIONS.md`. Delta Android Codex : `ANDROID-DELTA-CODEX.md`.

## Corrections

1. Burpee3D plant FLAT systématique ; fenêtres 0.25/0.72 **réservées** (pas d'admission).  
2. FaultStudyTest : catalogue explicite 29 (garantie équivalente, pas d'Ignore).  
3. Admission registres pour **4** seulement (ceux qui passent Rig3D fautes+contacts).  
4. Demotions : burpee, bulgarian_split, box_jump → CANDIDATES (raisons DECISIONS).  
5. Différés : `err-pain` STOP ajouté sur sled_push / sled_pull.  
6. Guides JSON enrichis (région, topics, variants catalogue) sur le lot principal + sleds/dead_hang.  
7. Tests L-CL-37/42/43/44/46 adaptés aux demotions ; `Lcl47GuidesTest` nouveau.

## Preuves PNG

- `admitted/{farmer,db_step_up,bear_crawl,hanging_knee}-light.png` (reprises L-CL-46, inchangées code hors registres).  
- `reserved/burpee-light.png` + `reserved/burpee-phases/` — réserve transitions.  
- `reserved/{bulgarian_split,box_jump,dead_hang,sled_*,leg_press,lat_pulldown}-light.png`.

## Non-régression

- Branche isolée depuis #211 ; antérieurs L-CL-40→46 intacts sur leurs branches.  
- Pas de merge main / APK.

SYNTHESIS_UNREVIEWED.
