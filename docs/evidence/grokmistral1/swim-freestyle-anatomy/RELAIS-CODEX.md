# Relais Codex — anatomie de `swim_freestyle`

À intégrer dans la convergence Android (`codex/beta-convergence-20261019`, PR #112) depuis cette branche, sans modifier #112, #125, ni les branches de Claude et d’Oki1.

## SHA

- Base réelle : `3ce4791d5bb8a999155673e69408ddf7717029eb` (identique au HEAD annoncé).
- SHA du contenu anatomique : renseigné après le commit de l’entrée.
- HEAD final de la branche : renseigné après ce relais.

## Recevoir

- `anatomy-v2/.../ExerciseAnatomy.kt` : une ligne, `swim_freestyle`, schéma `CYCLICAL_CARDIO`.
- `ExerciseAnatomyTest` : 201 → 202, égalité stricte des identifiants, rôles, articulations, écarts, empreinte des 201 entrées.
- `anatomy-entries-except-swim-freestyle.txt` : empreinte des 201 entrées.
- `catalogue-discrepancies-v2.txt` et `docs/contracts/ANATOMY-CATALOGUE-DISCREPANCIES.md` : régénérés par `AnatomySnapshots`. Quatre lignes nouvelles (`coude`, `poignet`, `hanche`, `genou`). Catalogue non corrigé.
- `docs/evidence/grokmistral1/swim-freestyle-anatomy/` : provenance et points ouverts.

## Laisser en place

Formulations pédagogiques, illustrations, `Exercise.zones`, restrictions, règles de sécurité, APK, signature, Release. Oki1 qualifie cette entrée de son côté.
