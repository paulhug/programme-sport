# Delta Android — réception Codex (biblio-guides-20261028)

**Statut** : proposition. Ne pas merger main sans qualification Codex/Work.  
**Module touché** : `:exercise-visual-2027` uniquement (pas app-ui, pas P4, pas santé).

## Parcours produit (déjà câblé côté app)

```
Bibliothèque → Exercice (fiche) → Démonstration → Étapes → Erreurs → Correction → Retour séance
```

Entrées existantes : `TrainingHome2027`, `GuideThumbnail2027`, `ExerciseExplorer2027`, `IllustrationReview2027`.

## Pour admettre les 5 proposés

Ids : `bear_crawl`, `hanging_knee`, `burpee`, `bulgarian_split`, `box_jump`.

1. Déplacer chaque id de `ExerciseMotions.CANDIDATES` → `ALL` **et** `Motions3D.CANDIDATES` → `ALL`.
2. Ajouter à `Guides.IDS` (ordre stable) + vérifier JSON `/guides/<id>.json`.
3. `GuideThumbnails` : CHOICES ↔ IDS ; retirer des CANDIDATE_CHOICES.
4. Chaîne `IllustrationReview2027` : nouvelle entrée admissions (show=GUIDE) **après** lcl47, en documentant les issuesFr Codex éventuelles (ne pas écraser farmer/db_step_up MISLEADING).
5. `FaultStudyTest` / `Readings3D` / `MuscleZones3D` / `Rig3DTest.identitiesMatchTheProfileGuides` : mettre à jour les comptes.
6. `ReceivedGuideCohort` / tests L-CL-46 : retirer les ids promus de la cohorte candidats.

**Ne pas** baisser les seuils Invariants3 / FaultStudy pour forcer l'admission.

## Hors scope Grokbot ce lot

Transactions P4, stockage, santé, écrans Claude, campagne native Android, merge main.

## Vérif moteur déjà faite (box)

`:exercise-visual-2027:test --dependency-verification=strict` — voir `QUALIFICATION.md`.
