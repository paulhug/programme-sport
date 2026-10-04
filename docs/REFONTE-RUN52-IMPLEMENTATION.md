# Run52 — matrice de reprise de l’implémentation

Base : 423b173409707cc6c32c4d508a598319fb060755. Mandat inchangé :
[REFONTE-TOTALE-RUN52](REFONTE-TOTALE-RUN52.md). Ce document décrit un checkpoint de travail,
jamais une déclaration de bêta prête. Aucun changement de version, aucun dispatch.

## État des surfaces

| Surface | Code repris ou ajouté | Prochaine preuve / travail |
|---|---|---|
| Navigation | Cinq entrées ; recherche globale et paramètres ; anciens objets conservés | Compiler, migration des gestes des tests, retour système et rotation |
| Aujourd’hui | Semaine sans durée inventée, séance moteur existante, récent, objectifs ; choix persistés | Lisibilité 360/411 dp, sombre/clair/grands caractères, actualisation aux changements de jour |
| Entraînement | Prochaine séance, explication, quatre suivantes, programmes, exercices, activité libre, historique, matériel, Outdoor | Parcours réel séance → pause/reprise et retours ; aucune cible calculée par UI |
| Santé | Jour/semaine/mois/3 mois/an/tout, familles réellement alimentées, mesures par source/appareil/unité, favoris/ordre chiffrés, épisodes, source brute | Compiler et tester SQLCipher/migration ; recherche globale avec date/sport/appareil ; compléter les familles disponibles |
| Détail mesure | Dernière valeur datée, écart à précédente observation, courbe/table exactes, source | Ajouter comparaison de périodes séparée, source du point choisi, graphiques bornés sans masquer les pics ni les lacunes |
| Progrès | Écrans existants préservés | Nouvelle synthèse, objectifs/records/endurance/force/corps/historique ; conserver corrections/reprise |
| Outdoor | Tous les correctifs présents à 423b173 conservés | Trois modes Boucle/A→B/Trek, résultats intermédiaires par segment, trek réel et boucles sans branches artificielles |
| Assistant | Correctifs Run52 capture/capacité/contexte conservés | Attachement explicite, recherche/reprise des conversations, citations navigables ; conversation générale multitour sans dérive |
| Design | Héros, résumés, lignes compactes ; période et graphique tactile avec tableau | Rendus réels, autres types de graphes, transitions et mouvement réduit, accessibilité |

## Conservation et limites

- Aucun octet d’archive brute n’est remplacé ; `health-browse-3` est une projection dérivée.
  `prepareDashboardIndex` remet uniquement les pages périmées dans une file ; chaque page
  est indexée transactionnellement et la lecture est annulable entre pages.
- Un plafond de records/valeurs/événements produit un état de lecture limitée sans résultat
  partiel rassurant. Les originaux restent accessibles dans Toutes mes données.
- Le sommeil scalaire utilise DURATION du fournisseur ; jamais la durée coucher-réveil.
- Unités, canal, application et identité de l’appareil séparent les courbes. Aucune moyenne
  multisource n’est produite. Les dates d’import n’entrent pas dans les abscisses.
- Les exclusions de points utilisent les mêmes empreintes que les écrans détaillés existants.
- La recherche du premier socle porte sur la période affichée. Elle ne remplit pas encore
  l’exigence finale de recherche dans tout l’historique : ne pas annoncer cette mission validée.
- La courbe du premier socle n’a pas encore de réduction déterministe pour les longues séries.
  Ce point et les rendus Android sont obligatoires avant tout gate complet / build signé.

## Prochaines vérifications utiles

1. Compilation Android avec Samsung ; test `HealthDashboardStoreTest` (ancien index → nouvelles
   mesures corporelles, page brute conservée, index à chaud sans réindexation).
2. Nouveaux parcours Aujourd’hui/Entraînement/Santé ; migration des tests de navigation existants,
   notamment ceux qui utilisent `nav-more`, `nav-objectifs` et « À votre rythme ».
3. Couverture des dix missions de la directive, grands volumes et antécédents physiques.
4. Gate transversal unique une fois le produit substantiellement transformé, signature et
   contrôles source/octets/certificat/composants selon le protocole de livraison du dépôt.

Le blocage local de licence SDK et les commandes/outils repris sont consignés en tête de HANDOFF.
