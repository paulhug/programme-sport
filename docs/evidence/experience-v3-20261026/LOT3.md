# Lot 3 — parcours UX

Référence relue : EXPERIENCE-2027 et VISUAL-DIRECTION-2027. Aujourd'hui n'est pas réécrit. Changements séparés par sujet, sans changement de modèle de données.

## Ce qui change

- **Navigation et Santé & Progrès** : la barre accepte la hauteur naturelle des libellés et la police système, au lieu d'un plafond 130 % et d'une hauteur fixe. À partir de 150 % de police (ou sur une barre étroite), les destinations se répartissent sur deux colonnes, toutes visibles sans défilement. Les cinq noms actuels restent complets, les cibles tactiles et les noms TalkBack restent présents. Progrès devient un titre de section explicite dans Santé & Progrès ; sa vue complète conserve toutes ses analyses et propose le retour visible vers cet univers, également branché au retour système de son accueil. Les retours de détails internes restent prioritaires.
- **Plans calculés** : le planning propose « Recalculer les propositions », relié à une nouvelle clé du calcul réel SportPlanningBinding. Ce calcul ne fait aucune suppression ni écriture de séance ; à entrées identiques, les mêmes propositions sont possibles. Les programmes réellement enregistrés conservent leur cycle de vie existant. La différence archive réversible / suppression définitive est explicitée, journal conservé.
- **Croquis** : les neuf notes L-CL-36 deviennent des consignes sportives dans la couche de présentation. Haltères absents, mur non dessiné, côté unique, positions clés et raccourci de perspective restent annoncés. L'absence de validation professionnelle reste explicite. JSON, verrous, figures et provenance approuvés inchangés.

## Parcours inspectés et conservés

| Parcours | Constat dans le code réel |
|---|---|
| Aujourd'hui | Conservé ; point de retour de la barre. |
| Carte | Entrée en un geste ; fond local / chargement / refus traités au lot 1. |
| Boucle | Le parcours existant affiche départ → distance/durée → génération → aperçu/enregistrement ; il utilise GENERATED_LOOP, les résultats réels et les refus du service. Aucune seconde génération ajoutée. |
| Bibliothèque | Recherche sans résultat explicitée avec proposition de changer le mot ou la famille ; retour des fiches conservé. |
| Fiches | Les consignes restent accessibles si l'image ne se prépare pas. Neuf fiches réellement ouvertes/réouvertes, thèmes clair et sombre. |
| Santé | Progrès reste accessible même pendant l'ouverture ou l'échec d'ouverture de l'archive ; erreur lisible et Réessayer existants. |
| Suppression | Séance : confirmation/Annuler ; programme : accès liste + détail et archive distincte ; modèle enregistré : suppression et annulation conditionnée à sa révision. Ces mécanismes sont conservés. |
| Grand texte / sombre | Barre réelle testée à 300 dp et police 200 %, couleurs sémantiques du thème sombre. Les textes ordinaires gardent leur échelle système. |

## Recette téléphone

1. Agrandir la police système : toucher chaque destination du bas ; vérifier les noms et les zones tactiles. Revenir à Aujourd'hui sans perdre ses fonctions.
2. Santé & Progrès → Progrès → une analyse → retour → « Santé & Progrès ». Vérifier la continuité, notamment sans archive santé chargée.
3. Entraînement → Planning → « Recalculer les propositions ». Vérifier la phase de calcul et le retour de la semaine ; les séances réalisées ne doivent pas disparaître.
4. Dans un programme enregistré, lire la différence Archiver/Supprimer ; ouvrir puis Annuler chaque confirmation avant un éventuel essai sur un objet jetable. Un plan calculé n'offre pas une fausse suppression.
5. Bibliothèque → élévation latérale, oiseau, glissement au mur et planche latérale : lire les consignes, parcourir les positions, revenir à la liste ; vérifier les limites toujours dites.
6. Carte → Boucle → départ → distance → génération → aperçu → enregistrement ; vérifier aussi un refus réseau et le bouton Réessayer. Aucun tracé inventé en cas de refus.

Preuves : hôte/Robolectric uniquement ; pas d'instrumentation ni de validation physique Galaxy. Aucun APK utilisateur, aucune clé ou signature produite.

Compilation stricte et **9 tests ciblés Robolectric UX réussis** ; [reçus communs Santé/UX](HEALTH-UX-tests.json). [Capture native hôte à 200 %](navigation-dark-200.png), inspectée visuellement ; ce n’est pas une capture Galaxy.
