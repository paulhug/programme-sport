# Note Code / Codex — L-CL-38 (moteur figures intégré)

**Branche Grokbot :** `grokbot/lcl38-moteur-integre-20261026` (issue de `ad66e482`).  
**Ne pas** merger vers `main` / ux-refonte / branches Claude·Codex·Code·Grok sans cherry-pick sélectif.

## Postures — 13 AUTHORED (chaîne lcl38)

Fichier : `illustration-admissions-lcl38.json` (chaîné après lcl36 ; `historicalRegisterSha256` = SHA de lcl36).  
Verrou : `authored-render-lock-lcl38.json` (56 images).  
`CHAINED_ADMISSIONS` déjà mis à jour côté Grokbot pour les tests de réception ; Codex confirme / ajuste.

### Priorité d’admission Codex (recommandée)

1. **Prêts** : `arnold_press`, `cable_fly`, `cable_lateral`, `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction`, `pallof`, `woodchop`
2. **Revue œil renforcée** : `db_fly` (top), `thoracic` (top / risque lecture assise), `turkish_getup` (étape 0 top), `hip90` (trois quarts, bascule hanches)
3. Si un id de (2) reste trompeur : le retirer de la chaîne lcl38, remettre une déclaration NONE/LEGACY à jour, garder le JSON dans `docs/evidence/.../candidates/`

## Guides L-CL-37

- `bar_row` / `bar_rdl` : déjà GUIDE admis sur la convergence — **ne pas** re-toucher.
- 6 candidats 3D non fidèles + 2 bloqués machines : inchangés ; attendre Solve3 / MachineKit (Code).

## Ordre cherry-pick

1. `poses2027/` (13) + `illustration-admissions-lcl38.json` + déclarations vidées
2. `IllustrationReview2027.kt` (ligne CHAINED lcl38)
3. `authored-render-lock-lcl38.json` + patch `AuthoredRenderLock2027Test`
4. `Lcl38ReceptionTest.kt`
5. Preuves `docs/evidence/grokbot/croquis-20261025/L-CL-38/` (+ RECU / NOTE)

## Limitations techniques rappelées (contrat)

- Kettlebell overhead (TGU classique) non modélisée → haltère
- Leviers machine : axe **vertical** seulement
- Vue de dessus : lecture parfois ambiguë (thoracic, TGU step 0)
- Barre olympique / EZ / mur refusés en face

SYNTHESIS_UNREVIEWED.
