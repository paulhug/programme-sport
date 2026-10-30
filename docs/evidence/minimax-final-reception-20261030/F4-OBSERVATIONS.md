# Fiche exercice : résultat résiduel déclaré, non reproduit

Cas : `ExerciseSheet2027JourneyTest.theRealExerciseDetailLoadsRepresentativeFamiliesAndKeepsItsReturn`, symptôme déclaré MiniMax `exercise-sheet-tier — not displayed`.

| Source et condition réellement exécutée | Résultat de la classe | Preuve |
|---|---|---|
| `7c1aba3f` (delta final MiniMax reçu), première passe ciblée, profil usuel du dépôt | 5/5, dont le cas concerné | `development/EXERCISE-initial.xml` |
| `bc5c91b7`, campagne mixte de quatre classes | 5/5 ; campagne 23/23 | `host/pre-card-matrix/` |
| Référence `1134cb7c`, classe isolée, compilation depuis le worktree de référence | 5/5 | `host/reference-243/`, `host/reference-execution.txt` |
| Candidate finale `2d4b7b00`, campagne consolidée de 15 classes app-ui, JVM 800m/métaspace 1000m, forkEvery=2 | 5/5 ; ensemble final 116/116 | `host/consolidated/app-ui/`, `host/consolidated-execution.txt` |

**Zéro échec du cas sur quatre exécutions observées, dans des conditions différentes.** Ce n'est pas une estimation statistique d'un taux de panne. Nous ne reproduisons pas toute la campagne de 1 013 cas de l'auteur, ni sa machine à 3 Go. Les XML finaux individuels de cette campagne ne figurent pas dans son delta publié ; son ignoré n'est pas identifiable avec certitude.

## Analyse du chemin réel

La fixture monte `ExerciseDetailScreen`, change neuf familles via `key(id)` et réalise le retour pour chacune. La clé recrée le scroll et son ancre ; ce n'est pas une pile de neuf écrans. Le retour est compté neuf fois. L'en-tête `exercise-sheet-tier` est recherché par son tag puis effectivement amené dans la fenêtre et vérifié visible : une existence sémantique seule ne suffit pas.

Pour un guide, le test attend une action sémantique publiée par l'explorateur avant de défiler. Le guide est préparé hors Main ; la hauteur du placeholder peut changer. `StableGuideReading2027` compense précisément ces changements à partir du scroll et des coordonnées réellement mesurés. D'autres figures peuvent publier une spécification via `produceState` / `Dispatchers.Default`. Le contrôle de visibilité attend ensuite un état observable, avec la synchronisation Compose existante. Le délai d'animation de `SketchCard` ne tourne que si la lecture est activée ; cette fixture ne l'active pas.

Un chargement tardif, un déplacement de scroll ou une transition pourraient donc expliquer une visibilité perdue dans certaines conditions, mais **aucune de ces hypothèses n'est démontrée ici**. Une forte pression mémoire pourrait modifier l'ordonnancement ; elle ne prouve pas la cause. Le profil JVM de l'auteur a été repris pour la passe consolidée, sur un hôte de 16 Gio, sans prétendre reproduire sa limite système de 3 Go.

Les sources de production de la fiche, de l'ancre de lecture et cette fixture sont identiques octet pour octet à #243 (`REUSE-AND-PRESERVATION.json`). Ni le déplacement du bandeau Assistant, ni les tests de fuseaux ne changent ce chemin. Cela exclut une modification directe de ces fichiers ; cela ne prouve pas l'absence de tout effet indirect de campagne.

## Classement et suite

**Intermittence déclarée, non reproduite indépendamment ; cause et gravité produit non établies.** Aucun défaut de production attribué à MiniMax sur ce point. Aucun correctif spéculatif, délai ajouté, assertion supprimée ou test ignoré. L'échec historique reste archivé dans les documents source, sans être requalifié en réussite.

Si le symptôme revient : conserver le premier identifiant de famille, le dump Compose de l'attente existante, les dimensions/scroll avant-après publication du guide et le profil mémoire exact ; comparer le même cas et l'ordre précédent sur la référence et la candidate. Une répétition aveugle ne remplace pas ces observations.
