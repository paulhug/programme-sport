# L-CL-47 — Delta Android pour Codex (réception)

**Statut** : proposition — **ne pas** merger main sans qualification Codex/Work.  
**Module** : `:exercise-visual-2027` (Kotlin pur) + hooks déjà présents dans `:app-ui`.

## Parcours produit cible

```
Bibliothèque d’exercices
  → Exercice (fiche)
    → Étapes (guide JSON + Motion 2D)
      → Animation 2D / 3D (ExerciseExplorer2027)
        → Faute (Fault3 / FaultStudies)
          → Correction (texte guide + mesure)
            → Retour (navigation explorateur)
```

Points d’entrée Android déjà câblés (ne pas réinventer) :

| Couche | Fichier | Rôle |
|--------|---------|------|
| Accueil training | `app-ui/.../TrainingHome2027.kt` | tuile « Bibliothèque d’exercices » |
| Vignette liste | `app-ui/.../GuideThumbnail2027.kt` | lit `GuideThumbnails.CHOICES` uniquement |
| Explorateur | `app-ui/.../ExerciseExplorer2027.kt` | `Guides.of` + `ExerciseMotions.of` + `ExerciseExplorer` |
| Show registre | `IllustrationReview2027.show(id)` | `GUIDE` si admis chaîne lcl47 |

## Ce que cette PR active (si reçue)

Pour **farmer, db_step_up, bear_crawl, hanging_knee** :

1. `Guides.IDS` + JSON `/guides/<id>.json` → `Guides.of` non null.  
2. `ExerciseMotions.ALL` / `Motions3D.ALL` → animation 2D/3D + fautes.  
3. `GuideThumbnails.CHOICES` → vignette bibliothèque.  
4. `illustration-guide-admissions-lcl47.json` → `IllustrationShow.GUIDE` (après L-CL-37).  
5. `Readings3D` / `MuscleZones3D` → lectures pédagogiques / zones anatomiques.

**Aucune charge utilisateur inventée** : le guide affiche poids du corps / kg prescrits / charge totale barre comprise uniquement quand le JSON le dit ; sinon laisser le tempo/séries/repos du pack sportif.

## Checklist réception Codex

- [ ] Relire PNG `admitted/*` (profil / face / ¾ si pack existant).  
- [ ] Confirmer parcours Robolectric `ExerciseIllustration2027JourneyTest` / `ExerciseExplorer2027Test` sur les 4 ids.  
- [ ] Vérifier que les **réservés** (burpee, bulgarian_split, box_jump) restent `CANDIDATE_*` et `show ≠ GUIDE`.  
- [ ] Ne pas admettre machines/sleds/dead_hang dans ce lot.  
- [ ] FaultStudy catalogue = 29 ; suite module **FAIL=0**.  
- [ ] Si OK : qualifier + intégrer ; sinon renvoyer avec motifs (ne pas greenwasher).

## Fichiers clés du delta

```
exercise-visual-2027/src/main/kotlin/.../guide/Guides.kt
exercise-visual-2027/src/main/kotlin/.../ExerciseMotions.kt
exercise-visual-2027/src/main/kotlin/.../GuideThumbnails.kt
exercise-visual-2027/src/main/kotlin/.../IllustrationReview2027.kt
exercise-visual-2027/src/main/kotlin/.../rig3d/Motions3D.kt
exercise-visual-2027/src/main/kotlin/.../rig3d/{Lcl44Motions3D,MuscleZones3D,Readings3D}.kt
exercise-visual-2027/src/main/resources/illustration-guide-admissions-lcl47.json
exercise-visual-2027/src/main/resources/guides/{farmer,db_step_up,bear_crawl,hanging_knee,...}.json
exercise-visual-2027/src/test/kotlin/.../Lcl47GuidesTest.kt
exercise-visual-2027/src/test/kotlin/.../rig3d/FaultStudyTest.kt
```

## Conventions pédagogiques à conserver

- Poids du corps **explicite** si applicable.  
- Charge en **kg** si prescrite ; charge **totale barre comprise** si barre.  
- Séries / répétitions / repos / tempo = données pack, pas inventées par l’illustration.  
- Sécurité + alternatives dans le JSON guide.  
- STOP + douleur vive sur les erreurs critiques.

SYNTHESIS_UNREVIEWED.
