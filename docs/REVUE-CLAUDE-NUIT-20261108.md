# Revue de nuit de Claude — l'expérience au-delà de la recette

*8 novembre 2026, pendant que le propriétaire dort. Parcours qu'il n'a pas testés, lus dans le code de la convergence (`6a137bfe`) et dans les captures existantes. Classement : **V1** (à faire avant la livraison, si c'est court), ou **V2**.*

## Fait par Claude cette nuit
- **Tutoiement complet (D-58)** : les 59 derniers textes au vouvoiement, dans 35 fichiers (Exercices, Studio, Planning, Santé, carte, Assistant, batteries de tests, fiches d'exercice…). Branche **`claude/v1-tutoiement-20261108`** @ `459ffc98`, partie de `6a137bfe`. Textes seulement ; les motifs bilingues de reconnaissance du moteur (`OnDemandWords`, `TrajectoryExplainer`) et « rendez-vous » sont volontairement inchangés. Aucun test ne vérifiait ces phrases. `experience-2027` compile ; les fichiers `app-ui` ne changent que des littéraux. **À recevoir tel quel dans la prochaine candidate.**

## Trouvé — V1, court
1. **Objectifs (écran du Coach) : des valeurs internes apparaissent.** « priorité MOYENNE », « Une priorité HAUTE… » : écrire « priorité moyenne » et « une priorité haute ». Les lignes techniques visibles par défaut (« Couverture du stimulus · fatigue du modèle », « Indices sans unité physiologique… », « Ce contrôle décrit les prescriptions disponibles maintenant… ») passent derrière le lien existant « Afficher les explications détaillées ».
2. **Ambitions (Le Chemin) : le vocabulaire est celui de l'ingénierie.** « Les chapitres conditionnels », « Les grandeurs que tu as dites », « Consulter la source technique du reçu », « Lire le reçu », « Ce verdict vaut pour toutes tes ambitions ensemble ». Passe de textes selon D-58 : « Les étapes du chemin », « Ce que tu m'as dit », retirer « source technique » et « reçu » de la vue principale. Pas de changement de parcours.

## Trouvé — V2
3. **Trois mots pour une même idée : ambition, objectif, programme d'objectifs.** Entraîner › Ambitions, Paramètres › Gérer les objectifs, et Paramètres › Gérer les programmes d'objectifs créent tous des buts, par trois portes différentes. En V2 : une seule porte, l'ambition, qui crée et range ses objectifs ; les deux entrées des Paramètres disparaissent.
4. **Le parcours de création d'une ambition** (Compris → Exigé → Connu → Chemin, plus les clarifications, la déclaration de conditions, le choix du test, l'adoption et le placement) est riche mais long. En V2 : un parcours en trois écrans, le reste à la demande. C'est l'Atelier de la vision V2.
5. **Le Coach (objectifs) affiche trop d'analyses** pour un usage quotidien : besoins par qualité, arbitrages, révisions. En V2 : une seule phrase de situation par objectif, le détail en dessous.

## Vérifié sans défaut notable
Premier lancement (« Pour commencer », une séance courte pour situer son niveau), Planning (le bandeau « Prototype » n'est pas affiché dans l'application réelle), Lexique, Matériel, Chapitres, Galerie, Coup d'œil : rien de bloquant dans les textes ni dans les captures de la visite CI110.
