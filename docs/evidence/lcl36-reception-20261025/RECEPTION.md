# Réception Android L-CL-36 — 25 octobre 2026

Base d’intégration : `125d807cd12e080b21040b5c0d59198bd6b05848`, branche exclusive `claude/ux-refonte-20261025`. Source GrokBot contrôlée : `6057f7230a1c61ef1b508a6d90691af83867877b`. Claude demeure directeur principal ; ChatGPT coordonne pendant son indisponibilité ; Codex assure l’intégration Android.

## Réception sélective et accès réel

Seuls les fichiers de ressources, le verrou L-CL-36 et les preuves de la livraison `6057f723` sont repris. Aucun merge de l’historique GrokBot, aucune réimportation du moteur Code, aucune modification du moteur cartographique. Les tests provisoires autorisant `pendingAdmission` ne sont pas repris.

Les neuf postures `arm_circle`, `reverse_fly`, `side_plank`, `cat_cow`, `cable_crunch`, `lateral_raise`, `cossack`, `lateral_lunge`, `wall_slide` sont raccordées à `CHAINED_ADMISSIONS`, après L-CL-34. Leur admission ne demande aucune nouvelle exception aux gardes : toutes sont déjà dans le registre historique. Les quatre dernières remplacent effectivement LEGACY par AUTHORED. La distribution effective devient 185 AUTHORED, 5 GUIDE, 3 LEGACY et 10 NONE.

La chaîne L-CL-36 référence l’empreinte L-CL-34 `de3136146cbbb25775af91907de54b7d6980cfe165a26ae19154cb469897a7cf`. Les JSON source, déclarations, verrous et preuves ne sont pas régénérés.

`SketchCard` prend désormais le nombre de positions et leur séquence dans la posture admise, même lorsqu’une ancienne planche existe. Les anciennes légendes de planche ne décrivent plus un nouveau dessin. La note de la posture reste affichée dans la fiche, avec les consignes du catalogue. Les trois images du cercle de bras sont libellées « Position » par le rythme cyclique existant : bras en haut ne doit pas être appelé « Retour ». Le rendu demeure `AuthoredFigure2027` et le peintre Code ; aucun second moteur.

`AuthoredPose2027.change()` ignorait une abduction, rotation ou inclinaison latérale seule (résultat zéro pour une vraie différence). La contre-épreuve isole les angles réellement utilisés par les nouvelles ressources : le changement frontal seul était invisible, même si leurs autres variations articulaires pouvaient faire passer le contrôle global. La correction inclut les quatre angles de membres et `trunkSide` dans la mesure, y compris le côté opposé ; elle ne touche ni aux coordonnées, ni aux peintres, ni aux ressources. Une contre-épreuve isole chaque angle sans inventer un changement du coude.

## Présentation honnête et limites

Les notes GrokBot restent dans les ressources et sont visibles dans les fiches : haltères absents pour `reverse_fly` et `lateral_raise`, inclinaison raccourcie pour `reverse_fly`, mur absent pour `wall_slide`, un seul côté pour `side_plank`, `cossack` et `lateral_lunge`, cercle représenté par positions clés pour `arm_circle`. Aucun dessin n’est présenté comme une validation biomécanique professionnelle.

Treize exercices restent sans nouvelle admission :

| Exercice | Raison |
|---|---|
| `hip90` | Essai assis avec pénétration des pieds ; variante tournée trop verticale. |
| `arnold_press` | Haltères et banc non pris en charge de face ; LEGACY conservé. |
| `cable_fly` | Double poulie de face non prise en charge ; LEGACY conservé. |
| `cable_lateral` | Poulie de face absente, mouvement sinon confondu avec l’élévation latérale ; LEGACY conservé. |
| `pec_deck` | Supports de machine de face absents. |
| `reverse_pec_deck` | Supports de machine de dos absents. |
| `hip_abduction` | Supports de machine de face absents. |
| `hip_adduction` | Supports de machine de face absents. |
| `db_fly` | Haltères de face et vue de dessus absents. |
| `pallof` | Poulie latérale de face refusée ; profil insuffisant. |
| `woodchop` | Matériel et mouvement multi-plans nécessitant des vues par étape. |
| `thoracic` | Vue de dessus absente. |
| `turkish_getup` | Six étapes multi-plans nécessitant des vues par étape. |

Les dix guides JSON L-CL-35 restent candidats faute de moteurs `ExerciseMotions` correspondants. Aucun nouvel identifiant de guide ni vignette animée fictive ; les cinq guides existants restent accessibles.

## Preuves et recette

**Compilation Android réussie ; 46 cas ciblés distincts réussis (24 graphiques/pédagogiques, 22 Android), zéro échec final et zéro ignoré.** Les résultats de la compilation et de la réception ciblée sont consignés dans [RECEPTION.json](RECEPTION.json). Les captures [Android clair/sombre](android-captures/) montrent le dessin réellement produit dans les fiches par Robolectric, pas une photographie Galaxy. Les contrôles portent sur l’admission réelle, le catalogue, les 72 SVG livrés (neuf postures × deux thèmes × trois étapes et vignette), les 1 486 empreintes historiques, les fiches Android et les guides existants. La référence historique n’est pas régénérée et aucune tolérance de rendu n’est élargie.

Sur une future construction autorisée : Bibliothèque → rechercher chacun des neuf exercices → ouvrir la fiche → sélectionner les trois positions → lire la note et les consignes → revenir au catalogue → rouvrir. Refaire en thème sombre. Pour les quatre anciens LEGACY, vérifier la nouvelle vue de face et les limites de matériel annoncées.

Niveaux de preuve : compilation et tests locaux Android/Robolectric ; aucun essai physique Galaxy, aucune validation professionnelle, aucune qualification de la Preview historique. Aucun APK, Release, workflow, clé, signature, secret, permission ou schéma modifié par cette réception. Les réserves Samsung et Gemma de la convergence précédente restent inchangées.

### Exécutions ciblées

```text
./gradlew --dependency-verification strict -I /workspace/android-env-check/test-environment.gradle :exercise-visual-2027:test --tests com.programmesport.visual.Lcl36ReceptionTest --tests com.programmesport.visual.AuthoredPixelLock2027Test --tests com.programmesport.visual.AuthoredPose2027Test --tests com.programmesport.visual.AuthoredRenderLock2027Test --tests com.programmesport.visual.IllustrationRegister2027Test --tests com.programmesport.visual.IllustrationCoverage2027Test :app-ui:compileDebugSources :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.Lcl36JourneyTest --tests com.programmesport.adaptive.ExerciseIllustration2027JourneyTest --tests com.programmesport.adaptive.ExerciseExplorer2027Test --continue
./gradlew --dependency-verification strict -I /workspace/android-env-check/test-environment.gradle :app-ui:compileDebugSources :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.Lcl36JourneyTest
./gradlew --dependency-verification strict -I /workspace/android-env-check/test-environment.gradle :exercise-visual-2027:test --tests com.programmesport.visual.MovementRhythm2027Test :app-ui:compileDebugSources :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.Lcl36JourneyTest
```

Première passe : 21 tests graphiques et 20 parcours existants réussis ; les deux nouveaux parcours cherchaient à tort le texte brut du catalogue là où une fiche essentielle fournit les consignes enrichies. L’attente corrigée vérifie toutes les lignes de préparation et d’exécution réellement prévues, sans modification de ces consignes. Les deux parcours passent ensuite. La dernière passe qualifie le libellé cyclique de `arm_circle` et rejoue seulement les parcours L-CL-36 affectés. Les preuves des moteurs graphiques et des autres parcours sont réutilisées sans répétition générale.

L’init script externe ne fait que diriger le domicile des tests vers le workspace inscriptible ; la vérification des dépendances reste stricte. Gradle 9.6.0, SDK Android 37 ; parcours Robolectric API 34 et anciens guides API 34/36. Variante Samsung privée non compilée ; pas de faux SDK.
