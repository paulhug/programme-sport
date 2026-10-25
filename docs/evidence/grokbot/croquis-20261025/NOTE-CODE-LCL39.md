# Note Code / Codex — branchement L-CL-39

**Branche Grokbot :** `grokbot/lcl38-postures-face-20261025`
**Moteur embarqué :** cherry-pick `6ade9e18` → `ef6307e8` (contrat `docs/contracts/MOTEUR-FIGURES-20261025.md`).
Pas la branche moteur entière : elle retire `Lcl37GuideMotions.kt` et emporte des changements Android.
**SYNTHESIS_UNREVIEWED.** Revue visuelle, pas une validation biomécanique professionnelle.

## À chaîner

Fichier : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl39.json`
Empreinte chaînée au fichier `illustration-admissions-lcl36.json` :
`16b21b05526d61f0c8c2cec469b27d2402fa6394335b223c20e8127cc89bf657`

```kotlin
"illustration-admissions-lcl34.json" to 2,   // si pas déjà fait
"illustration-admissions-lcl36.json" to 9,
"illustration-admissions-lcl39.json" to 12,
```

Ne pas insérer `illustration-admissions-lcl38.json` dans cette chaîne.

- lcl36 et lcl38 ont la même empreinte parente (le fichier lcl34). Ce sont deux reçus frères, pas deux maillons.
- lcl38 décrit le hip90 **de profil**. La spec vivante `poses2027/hip90.json` est la relecture de face. Chaîner lcl38 montrerait la nouvelle image sous l'ancien texte.
- lcl39 réadmet `hip90`. Une deuxième admission du même id est refusée par `IllustrationReview2027` dès que l'id est déjà AUTHORED.
- Le verrou du profil reste `authored-render-lock-lcl38.json`, contrôlé sur `src/test/resources/lcl38-hip90-profile.json`. Ne pas le régénérer. Le verrou de la spec vivante est `authored-render-lock-lcl39.json`.

## Douze postures candidates (spec + verrou + admission)

`hip90`, `arnold_press`, `cable_fly`, `cable_lateral`, `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction`, `db_fly`, `pallof`, `woodchop`, `turkish_getup`

LEGACY remplacés une fois la chaîne branchée : `arnold_press`, `cable_fly`, `cable_lateral`.

## Refusé

`thoracic` (rotation thoracique couchée, livre ouvert). Reste `NONE` dans `illustration-declarations-2027.json`. Preuves : `L-CL-39/refus/thoracic/`.

Le scénario du contrat (vue `top`, `trunk` −90, `trunkSide` 90, hanches et genoux à 90) se construit sans écart bloquant. L'image se lit comme un agenouillement, genoux non superposés. La même pose de face, dans l'axe du corps, est une tache. Avec `yaw` 90°, elle se lit allongée sur le ventre, jambes tendues. Aucune de ces trois caméras n'est une démonstration.

Limite utile du moteur, si le produit la reprend : une caméra où la colonne est allongée dans l'image **et** où la flexion des genoux et l'empilement des épaules restent dans le plan de l'image. La vue de dessus actuelle (`see` = x, z) écrase l'axe vertical du monde ; le flanc couché n'y ressemble pas à un livre ouvert.

## Ce qui change à l'écran, après branchement seulement

Tant que `CHAINED_ADMISSIONS` n'est pas mis à jour, ces douze specs sont hors `effectiveEntries` (mode pending, comme L-CL-34 et L-CL-36). Rien de nouveau n'est montré.

Après branchement : haltères, poulies, banc, dossier et leviers sur les douze. `hip90` n'est plus le profil. `turkish_getup` commence allongé dans l'image (face, yaw 90°), pas vu de dessus.

## Hors de ce lot

- Pas de second moteur, pas de composant Android, pas de guide L-CL-35, pas de `Lcl37GuideMotions`.
- Les 174 postures du verrou historique et les lots déjà verrouillés ne sont pas régénérés.
- `leg_press` et `lat_pulldown` ne faisaient pas partie des douze.
