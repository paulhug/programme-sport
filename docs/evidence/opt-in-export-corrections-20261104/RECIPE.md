# Six exports opt-in — préparation uniquement

Aucune commande Gradle lancée. Liste exacte lue dans `/workspace/qualification-consolidated-final/expected-opt-in-skips.json` ; source des six tests inspectée. Root exécutera seulement après clôture D8 et gel de la source choisie. Le commentaire `app-ui/build.gradle.kts:37` « signing receipt requires zero skipped tests » active automatiquement **AUDIT_DIR/CAPTURES_DIR**, pas les trois opt-ins de cette liste ; il ne signifie pas que ces six tests ont déjà tourné.

| Sélection | Opt-in réel | Portée / sorties |
|---|---|---|
| `Candidate3DPreviewTest.sheets` | `CANDIDATE3D_DIR` non nul | 14 mouvements **déjà présents** dans `Motions3D.CANDIDATES`, deux thèmes, 4 vues × 3 phases par planche : 28 SVG. `MACHINE_STUDIES` vide. Aucun nouveau mouvement, aucune admission dans `ALL` / `Guides.IDS`, aucune ressource production modifiée. |
| `EmptyStatesTourCaptureTest.tourOfEveryUniverseWithAnEmptyJournal` | `EMPTY_TOUR=1` | Robolectric API34/français/411×891dp, journal test réinitialisé, 11 écrans ; PNG + arbres sémantiques `app-ui/build/screenshots/empty-*`, plusieurs racines possibles. |
| `EmptyStatesTourCaptureTest.tourOfTheSessionStudio` | `EMPTY_TOUR=1` | Même environnement isolé, 3 écrans Studio ; mêmes sorties. |
| `GridFinishTourCaptureTest.light` | `GRID_TOUR=1` | Robolectric API34/360×800dp, clair ; 73 séances de force + 21 courses synthétiques. 15 PNG + arbres `app-ui/build/screenshots/grid/clair-*`. |
| `GridFinishTourCaptureTest.dark` | `GRID_TOUR=1` | Idem sombre, 15 PNG + arbres `sombre-*`. |
| `GridFinishTourCaptureTest.large` | `GRID_TOUR=1` | Idem texte200%, 15 PNG + arbres `grand-*`. |

Ce sont des exports hôte existants, autorisés ici par la tâche root, pas une collecte native/physique, une illustration neuve de production ou un visa esthétique. Aucun visa préalable **à ces exports de revue** n'a été trouvé dans les tests ni les directives consultées. La frontière production reste explicite dans `Motions3D.kt:680` : « **Admis seulement — les candidats restent hors projection jusqu'à admission Codex.** » `PROJECT-LAWS.md:26` maintient « **Illustrations closes et périmètre fonctionnel 2027 conservés** ». Le rendu temporaire des candidats existants n'ouvre ni admission ni modification de ce périmètre. L'historique Claude `docs/REVUE-ETATS-VIDES-20261030.md:5` décrit déjà la même capture `EMPTY_TOUR=1`, et précise « Rien n'est qualifié sur appareil ».

## Disque et préservation

Relevé : ~729 Mio libres ; aucun `empty-*` ni fichier dans `screenshots/grid` à cet instant. Les tests **n'ont aucun plafond d'export codé**. Minimum attendu : 59 PNG (14 + 45), 59 arbres, 28 SVG ; le nombre de racines Empty peut ajouter des PNG/arbres. Les dimensions en dp ne sont pas un plafond d'octets PNG. Aucun budget maximal fiable n'est donc promis. Conserver au moins le seuil de départ 512 Mio déjà utilisé par le runner consolidé, surveiller le disque ; la compilation et les rapports peuvent consommer en plus des exports. Aucun cache ni preuve n'est supprimé par cette recette.

Avant lancement, root vérifie HEAD/source et stabilité des entrées ; archive tout `empty-*` / `screenshots/grid` éventuellement apparu entre-temps dans un dossier de preuve neuf, sans effacer d'autres captures. Le CANDIDATE3D_DIR neuf et l'init externe ci-joint séparent les SVG et rapports JUnit/HTML/binaires du full déjà reçu. Les deux tests UI gardent leur chemin codé existant ; ne pas prétendre qu'une variable peut le rediriger.

## Commande ciblée pour root, pas exécutée ici

Créer `RECEIPT_NEUF` et son sous-dossier `candidate3d` neufs, puis depuis `/workspace/reception-guard` :

```sh
OPT_IN_SIX_RECEIPT=RECEIPT_NEUF \
CANDIDATE3D_DIR=RECEIPT_NEUF/candidate3d EMPTY_TOUR=1 GRID_TOUR=1 \
bash /workspace/qualification-source19/gradle-source19.sh \
  -I /workspace/qualification-source19/test-home.init.gradle \
  -I /tmp/final-opt-in-six/reports.init.gradle \
  --continue --dependency-verification=strict --no-build-cache \
  :exercise-visual-2027:test \
  --tests com.programmesport.visual.rig3d.Candidate3DPreviewTest.sheets \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.EmptyStatesTourCaptureTest.tourOfEveryUniverseWithAnEmptyJournal \
  --tests com.programmesport.adaptive.EmptyStatesTourCaptureTest.tourOfTheSessionStudio \
  --tests com.programmesport.adaptive.GridFinishTourCaptureTest.light \
  --tests com.programmesport.adaptive.GridFinishTourCaptureTest.dark \
  --tests com.programmesport.adaptive.GridFinishTourCaptureTest.large
```

Remplacer RECEIPT_NEUF par un **chemin absolu** neuf réel (pas littéralement ces exemples). Le verrou existant du wrapper reste en place. Pas de `--rerun-tasks`, ni full suite, appareil, APK, signature, nouvel outil ou changement d'oracle. Le filtre et les destinations de résultats diffèrent du full ; vérifier les cas réellement sélectionnés dans les XML, jamais supposer qu'un message UP-TO-DATE signifie ces six PASS.

Réception : code OS réel, exactement 1 cas exercise-visual + 5 app-ui, zéro échec/erreur/skip, noms et source exacts ; archiver les PNG/arbres ciblés +28 SVG et leurs empreintes. Ne pas publier les chaînes `invariants OK` peintes par le candidat comme un visa : `sheets` est un **exporteur sans assertion d'admission**. Un éventuel échec est un résultat réel à diagnostiquer, pas un motif de modifier des assertions. Conserver le full original à 6534 cas : 6523 réussis, 5 échecs et 6 ignorés. Le composite corrigé actuel comporte 6528 réussis et 6 ignorés ; si la source/entrées pertinentes sont inchangées, le reçu complémentaire peut remplacer ces six identités dans une agrégation disjointe explicite. Il ne réécrit pas l'historique original et ne donne aucun visa esthétique ou physique.
