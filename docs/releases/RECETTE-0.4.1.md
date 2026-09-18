# Recette de l’incrément 0.4.1

## État de la livraison

**NO-GO pour une déclaration de V1 1.9.1 complète ou une diffusion de production.** Les intégrations, la validation exhaustive du moteur, la signature durable et la recette physique S25+ restent ouvertes. L’APK fourni est un incrément d’essai.

Les résultats exécutés sont consignés dans `docs/evidence/verification.json` et les rapports JUnit adjoints. Le script de livraison refuse d’emballer un APK absent ou des suites de tests en échec. Les captures d’écran proviennent des tests locaux Robolectric et ne constituent pas des captures d’un téléphone physique.

## Portée des contrôles automatisés

- Moteur JVM : charges, allures, demi-vies, refus, spécificité, restrictions, dose réellement réalisée, projections, replays déterministes et historique synthétique de 10 000 activités.
- États de séance : validation idempotente, repos, pause, changement d’heure, redémarrage, matériel occupé, retour et arrêt partiel.
- Journal Room : correction, export → reset → restore, échec de restauration sans perte, fin de séance atomique, douleur et pause atomiques, idempotence d’import, migrations synthétiques N−1/N−2.
- Interface locale : démarrage avec historique vide, navigation, prévisualisation complète et début de séance ; capture graphique et refus de valider un réalisé vide. Aller-retour fiche/séance avec saisie et position verticale conservées, retour Android vers l’aperçu, parcours sans départ présumé et conservation de la distance saisie.
- Migration depuis le schéma 3 publié : réalisé, RIR, repos et payload existant conservés ; version de base portée à 6 ; test distinct du schéma 4 avec minuteur suspendu.
- Cartographie : réponse réelle d’une boucle sur un lieu public de Paris, contrôle de fermeture et distances, refus des accès restreints, absence d’allure, altitude inconnue, GPX, déduplication et panne réseau sans tracé inventé.
- Rendus locaux : les phases des 200 croquis, écrans de fiches et du planificateur, dessin d’un tracé réel hors ligne et sélection manuelle d’un point.

Ces contrôles n’établissent pas une efficacité d’entraînement ni une adéquation médicale individuelle.

## Parcours restant à exécuter sur Galaxy S25+ / Android 16

1. Installer l’APK d’essai, lancer en mode avion ; vérifier navigation, saisie et lecture hors ligne.
2. Ouvrir la séance entière, commencer, consigner deux séries avec RIR réel différent de la cible. Fermer puis relancer l’application et vérifier exactement le réalisé et la position.
3. Pendant un repos, verrouiller l’écran, mettre en arrière-plan, tuer le processus puis redémarrer le téléphone. Vérifier le minuteur et l’absence de validation automatique.
4. Changer l’heure et le fuseau sur un jeu de données d’essai. Vérifier que les instants du journal restent corrects et que le repos ne devient pas une série effectuée.
5. Mettre un matériel en attente, effectuer une autre étape, revenir, sauter une étape, terminer partiellement. Vérifier que le bilan compte uniquement les actions validées.
6. Signaler une restriction puis une douleur résolue ; vérifier exclusion et réouverture. Pour un test logiciel de signal d’alerte, utiliser des données fictives ; aucune séance alternative ne doit être proposée.
7. Exporter JSON et CSV avec le sélecteur Android. Réinitialiser les données d’essai, restaurer le JSON puis comparer journal, objectifs, observations et recommandations. Essayer aussi un JSON corrompu sans perdre le journal courant.
8. Tester thèmes, grande police, contraste, clavier, rotation et navigation à une main. Vérifier l’absence de texte coupé et les cibles tactiles.
9. Charger un grand historique synthétique ; mesurer taille, démarrage, recherche, courbes et export sur le téléphone.
10. Avant usage durable, terminer les points ouverts de couverture, configurer la signature de production, conserver la clé et répéter la recette sur l’APK signé correspondant.
11. Mettre à jour 0.1, 0.2 ou 0.3 vers 0.4 sans désinstaller, après export du journal. Vérifier la séance en cours, les objectifs, mesures et restrictions déjà enregistrés.
12. Dans la séance, saisir une durée sans la valider, ouvrir une fiche via le petit bouton, faire défiler les explications, puis revenir. Vérifier la position et la valeur. Répéter dans l’aperçu et avec le bouton Retour Android.
13. Essayer des compteurs de 90 s et 240 s ; comparer avec un chronomètre indépendant. Suspendre seulement le minuteur, mettre ensuite la séance en pause puis la reprendre : le minuteur doit rester suspendu. Vérifier en arrière-plan et après redémarrage.
14. Pour la carte, choisir volontairement un départ, demander une distance puis une durée/allure, lire l’écart et changer de proposition. Tester route, chemins et relief. Vérifier les accès et le terrain sur place ; aucune sortie de test ne doit être enregistrée comme effectuée avant saisie explicite.
15. Enregistrer un parcours, exporter son GPX, fermer la carte puis le relire sans connexion. Couper le réseau pendant un nouveau calcul : afficher un échec sans effacer la séance ni fabriquer de tracé.

Résultat de ces essais physiques : **non exécutés ici**. Aucun accès au téléphone de l’utilisateur n’était disponible.

## Recette complémentaire de la v0.3

Contrôles automatisés ajoutés : GPX ouvert / plusieurs segments / plusieurs traces / route GPX 1.0, altitudes inconnues, refus DTD / XML invalide / fichier trop gros, réimport après export, fournisseur XML Android, remise au départ et backup, protection contre deux séances actives, correction d’exercice terminée, dépendances conservées, onglet Carte direct et annulation de validation dans l’interface. Les nombres exacts et résultats figurent dans `evidence/verification.json`.

À confirmer sur téléphone : importer un fichier depuis le sélecteur Android, conserver une trace, changer de fond IGN et réexporter ; agrandir et animer le croquis scapulaire ; annuler une validation puis reprendre ; remettre au départ une ancienne séance depuis Progrès → Journal. La recette SAF sur téléphone n’est pas exécutée ici.

## Lecture des résultats

Le nombre de contrôles effectivement exécutés figure dans `evidence/verification.json`. Il compte des méthodes de test, pas des appareils ni des validations de postures humaines. La revue graphique vérifie lisibilité, cohérence des positions clés et accès aux contrôles ; elle ne constitue pas une validation biomécanique individuelle.

## Recette complémentaire de la v0.4

Pincement à deux doigts dans un conteneur défilant : zoom avant, arrière et absence de sélection accidentelle du départ. Saisie séparée des allures course/marche et vitesse vélo. Requêtes de profil vélo sans recours au profil piéton ; lecture stricte d’une réponse publique BRouter, erreurs de profil et d’accès refusées. Cinq alternatives contrôlées et doublons supprimés. Recherche de lexique sans accents puis aller-retour vers une fiche en conservant la recherche. Couverture des 200 IDs du catalogue par leurs séquences illustrées et capture de chaque phase. Migrations 3/4/5 vers 6.

À vérifier sur téléphone : fluidité du pincement avec les tuiles chargées, appui au point choisi après un zoom, lecture des positions agrandies, import/export selon le mode sélectionné, mise à jour par-dessus 0.3. L’utilisateur a confirmé le fonctionnement de la carte de 0.3 ; ces ajouts restent à recetter sur son appareil.

## Recette complémentaire de la v0.4.1

- Cible vélo : 200 km accepté ; 200,001 km refusé. Conversion de 600 minutes à 20 km/h en 200 km, sans relever les limites course/marche.
- Réponse synthétique de 200 km, identifiée comme scénario logiciel : lecture complète, cohérence géométrique, estimation, journal exporté/restauré et GPX conservés. Elle n’est jamais présentée comme un parcours réel.
- Allures : 5 → 300 s/km ; 5,5 et 5.5 → 330 ; 6,25 → 375 ; 5:30 reste 330 ; 5,30 signifie 318. Valeurs invalides refusées, champs vides facultatifs conservés. Réouverture des anciennes préférences sans perte de seconde.
- Interface : conversion affichée sous le champ, conservation des saisies par mode, limite affichée de 200 km à vélo et 50 km à pied, préférences sauvegardées puis rouvertes.
- Erreur réseau après une première boucle : le tracé réellement reçu reste disponible et une note explique l’interruption de la recherche.

Essai réseau de cette livraison : timeout depuis cet environnement sur la requête longue et sur une boucle courte de contrôle au même lieu public. Une réponse actuelle de 200 km n’a donc pas pu être vérifiée en ligne ici ; cette vérification reste à faire sur appareil connecté. Les réponses BRouter publiques enregistrées et vérifiées dans la v0.4 restent identifiées comme preuves antérieures.
