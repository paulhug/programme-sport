# Bibliothèque du Studio — commandes lisibles et disponibles au bon moment

Qualification hôte ciblée du 3 novembre 2026. Base du worktree : `b14877f61b1b98811662ccb77041b78b4afa577c`. Runtime Android figé : source `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre `ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`, SDK 34, profil Samsung, D20 désactivé. Les gardes du runner contrôlent cette source et son profil avant et après chaque exécution.

## Changement

- Les commandes ouvrir/supprimer utilisent `ActionPair`, qui les empile lorsque leur largeur naturelle ne tient plus.
- La confirmation de suppression et la restauration indiquent réellement leur indisponibilité pendant un traitement. La suppression confirmée et son annulation restent effectives.
- L'ouverture d'une nouvelle confirmation efface l'ancienne erreur. Le texte de la bibliothèque et des blocs utilise le tutoiement de D16.
- La revue visuelle root a demandé le singulier « 1 modèle ». Ce dernier changement ne touche que ce libellé ; les captures finales sont régénérées sur ce texte.

## Contre-épreuves et résultats

Le même overlay de test final est utilisé avant et après le changement de disposition.

| Exécution | Résultat et portée |
| --- | --- |
| `studio-library-controls-before-mandate16` | L'ancien bouton de confirmation reste activé pendant `busy` : échec réel. L'autre cas de cette première exécution avait un mauvais caractère d'apostrophe dans le sélecteur ; il ne constitue pas une preuve produit. Le fichier brut est conservé intégralement. |
| `studio-library-ink-diagnostic-mandate16` | Diagnostic du premier oracle `hasVisualOverflow`, non verdict de clipping : paragraphe réservé 312 px, boîte 230 × 38, ligne réelle de 0 à 228,56326 et de 0 à 38, fin visible 21/21, aucune ellipse. |
| `studio-library-ink-before-mandate16` | **1 cas, 1 échec produit réel** : dans l'ancien `Row`, « Supprimer » mesure 54 × 114 et son mot est coupé sur trois lignes. « Ouvrir dans l’atelier » reste entier. |
| `studio-library-ink-after-mandate16` | **2/2 PASS** : « Supprimer » tient sur une ligne de 125 × 38 ; ouverture du modèle exact sans activité créée ; confirmation bloquée pendant traitement ; suppression puis restauration du même modèle, sans séance ni activité ajoutée. |
| `studio-library-captures-mandate16` | **4/4 PASS**, quatre configurations de rendu à 360 dp : clair/sombre, 100 %/200 %. Capture de la bibliothèque réelle et de sa confirmation ; annulation conservant le modèle. |
| `studio-library-final-captures-mandate16` | **4/4 PASS**, mêmes configurations après la seule correction du singulier. Ce sont les huit PNG finaux conservés dans `captures/`. Il s'agit des mêmes quatre scénarios, pas de quatre comportements supplémentaires. |

L'oracle final vérifie la boîte visible, les limites gauche/droite/haut/bas de chaque ligne, le dernier caractère visible, l'absence d'ellipse et l'absence de coupure à l'intérieur des mots. Aucune tolérance de dépassement n'a été ajoutée. Le premier proxy comparait la largeur réservée du paragraphe à sa boîte resserrée ; il ne démontrait pas un texte coupé. Le défaut retenu est le mot « Supprimer » cassé dans l'ancien `Row`, pas un écrêtage inventé. Les deux cas comportementaux précèdent la seule correction du singulier ; ils ne sont pas rejoués pour ce changement de texte.

## Rendus

Les huit PNG dans `captures/` proviennent de `WorkoutStudioLibraryCaptureTest.kt`, conservé avec eux. Il utilise les composants réels `StudioSection`, `Page`, `WorkoutStudioLibrary`, `sportColors`, `SportTypography` et `SportShapes`, avec des données synthétiques. La capture de confirmation ne comprend que la fenêtre du dialogue. Ce sont des rendus du composant, pas une preuve de navigation complète dans `MainActivity`.

Inspection : à 100 %, les deux commandes restent sur la même ligne ; à 200 %, elles sont entières et empilées. Les dialogues inspectés montrent le texte et les deux actions. Les dimensions, empreintes des sources compilées, classes chargées, XML et journaux sont conservés. Revue indépendante Outdoor favorable à l'oracle et aux états `busy`.

Limites : tests Robolectric avec overlays déclarés sur le runtime16, pas de nouvelle compilation intégrée ni de qualification physique S21+/TalkBack. Aucune APK, signature, donnée personnelle ou autorisation n'a été modifiée par ce lot. Claude a été revérifié à `2ccdd086c9b8c8bcefc700c07855cbbdcc86c33a` (CW070), sans nouveau relais au moment de la reprise.
