# CW078 — C18, projection dérivée et collecteur

Base 92d675cde63757bddeafac23be6945515065e56d. Le reçu physique 7a (commentaire6624898653) a établi deux défauts distincts : oracle galerie excluant à tort2026 et lecture10k~600ms. Claude confirme l'ordre récent→ancien, annéecourante comprise et maintient250ms (6626884976).

Le collecteur exige désormais exactement2026..2021,61mois,300signatures, et vérifie explicitement janvier2026 vide. Le validateur hôte attend exactement6/61 ; le test refuse les anciens5/60. Les lectures initiales/répétées brutes et le seuil250ms restent intacts. Les timings de projection sont ajoutés sous des noms distincts et ne remplacent pas les mesures brutes.

Chapters.Projection appartient à son lecteur, en mémoire seulement. Elle réutilise un chapitre mensuel/annuel seulement si ses faits, jours, séancescloses, moments, périodes, séancescontributrices et bornes sont égaux. Changement de catalogue/pack/zone invalide ; suppression de période retire le cache. Les momentsglobaux sont toujours recalculés afin qu'une correctionhistorique puisse modifier les records futurs. Les inconnus restent inconnus ; aucune fenêtre d'historique, schéma18 ou sauvegarde modifiés.

SelfHost prépare la projection horsMain lors des misesàjour du monde. Story peut afficher le livre connu avant les bilans et le mur des records ; ces vues restent en chargement tant que leurs vrais détails ne sont pas prêts. Le nouvel état est lié au monde/book courant. Le raccord MainActivity indique explicitement que le host possède la préparation, afin qu'une ouverture anticipée ne lance pas une seconde lecture complète concurrente. Le collecteur historique sans préparationhost garde son chemin compatible.

CLI : compilation de Chapters.kt complet contre vrais JAR ;23JUnitPASS incluant équivalences avec l'oracle antérieur, journal long et5cas de projection. Entréespinnées inchangées pendant ce CLI. Dix tests Python du validateurPASS. Aucun Gradle, APK, appareil ou écriturecentrale. Les sourcesUI/native ne sont pas encore compilées ; root doit qualifier ChaptersJourneyTest + compileAndroidTest/Lint.

Hôte Linux/Java21 uniquement :10k premièreprojection156994936ns ; lecturescomplètes répétées61831511/63962000/40500577ns ; projectionrépétée29788689/28302406/12551943ns. Ces chiffres ne qualifient pas leS21+ ni250ms. La premièreprojection reste un calcul complet et les préparations globales ne sont pas O(1). Aucun gain de premièrelecture physique, FPS ou geste nouveau n'est revendiqué.

Patch combiné et manifeste : combined.patch / SUMMARY.json. Historiquesrouges physiques conservés horsce dossier ; aucune requalification de leurs résultats.
