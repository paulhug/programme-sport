# Tests physiques guidés — lot interne 0.18.0

Ce lot prolonge les intégrations 0.16 et 0.17. Il applique les protocoles internes des §9 et §43 du cahier des charges 1.9.1, sans les présenter comme des barèmes de sélection officiels. La dernière bêta envoyée reste la 0.15.0 ; la recette sur téléphone sera groupée.

## Protocoles

| Protocole | Score | Fenêtre de réexamen |
| --- | --- | --- |
| Tractions strictes MAX | Répétitions valides, sans kipping ni lest | 21–35 jours |
| Pompes MAX continu | Répétitions valides, profondeur fixe décrite | 21–35 jours |
| Pompes 2 minutes | Total, durée et comptage réellement relevé à 60 s | 21–35 jours |
| Dips stricts MAX | Répétitions valides, appuis et amplitude décrits | 28–42 jours |
| Suspension à la barre | Secondes, prise et barre décrites | 21–35 jours |
| Planche antérieure | Secondes, arrêt au plus tard à 120 s | 28–42 jours |

Ces fenêtres n’imposent aucune séance à rattraper. Les bornes minimales et les délais de récupération existants sont vérifiés. Les critères complets sont dans le pack embarqué versionné `cdc-1.9.1-internal-1`. La fiche Suspension à la barre porte le catalogue à 201 mouvements et utilise un croquis de maintien bras tendus.

## Préparation et conditions

Le départ exige un repère facile complet du même mouvement datant de moins de sept jours, à technique et marge connues, ainsi que le matériel confirmé. Les restrictions, douleurs, délais de récupération et séance déjà active restent prioritaires. Un ancien record ou le repère d’un autre mouvement ne suffit pas.

Le parcours prévoit marche, mobilité au mur, activation, repos et deux séries spécifiques faciles. La dose spécifique est proposée à la moitié du plus petit réalisé du repère, plafonnée à quatre répétitions ou dix secondes ; elle peut être réduite et son origine est affichée. Ce calcul est une règle logicielle conservatrice de préparation, pas une validation physiologique personnelle. La durée standard de préparation reste de huit à douze minutes. Une dose réalisée différente est conservée comme écart.

Les conditions d’exécution sont décrites avant le test. Le poids peut rester inconnu ; aucun résultat Boditrax ancien ni mesure Health Connect n’est recopié comme poids du jour. Le poids éventuellement saisi est une condition déclarée du test, pas une nouvelle mesure de santé insérée dans le journal.

## Réalisé, interruptions et corrections

Chaque étape demande la saisie du réalisé. Les minuteurs n’enregistrent ni répétition ni score. L’annulation de la dernière étape préparatoire est disponible avant le début de l’effort. Le temps utilise l’horloge monotone ; un redémarrage ou une horloge indisponible conserve les faits mais retire la qualification standardisée. Référence technique : [Android SystemClock](https://developer.android.com/reference/android/os/SystemClock).

Un test interrompu ne reprend pas comme un effort maximal continu. Le score reste à renseigner, avec les écarts. Zéro est un résultat valide ; vide reste inconnu. Les contrôles de 120 secondes, du comptage intermédiaire, des plafonds, de la préparation et de l’exécution déterminent le statut interne standardisé ou libre. Aucun résultat ne devient une capacité actuelle ou une hausse de charge automatique.

Le journal conserve une tentative, un score et une seule activité associée. Le score ne produit pas une deuxième contribution. Les étapes préparatoires restent marquées échauffement. Un score nul ne crée pas une série de travail positive. La correction demande un motif et révise atomiquement ces trois objets ; la valeur précédente reste dans les faits bruts. Leur suppression et leur restauration respectent le même lien.

## Comparaisons

Le meilleur comparable et la médiane récente exigent le même protocole/version, les mêmes conditions décrites, dose préparatoire et poids mesuré déclaré. Un poids inconnu, estimé ou non contemporain empêche la comparaison standardisée. La médiane exige trois à cinq résultats distincts dans les 180 derniers jours ; la différence premier–dernier reste descriptive. Les résultats libres et anciennes observations demeurent consultables.

## Limites encore ouvertes

Les repères 60/120 secondes sont visuels, sans annonce audio ni signal garanti en arrière-plan. Le comptage est saisi par l’utilisateur, sans capteur de répétitions. Les tests de course, navette, Cooper et 5 km, la batterie complète, les variantes réglementaires et la validation physique sur Galaxy restent à réaliser. La carte corporelle conserve ses huit zones larges ; elle ne représente pas une anatomie détaillée ou un diagnostic.
