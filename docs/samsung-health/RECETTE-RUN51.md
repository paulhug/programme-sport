# Recette Galaxy du lot Run51 — 0.44.0 / code 54

Cette recette décrit les contrôles matériels restant à faire ; elle ne prétend pas les avoir
exécutés. L’identité exacte du seul APK signé figurera dans HANDOFF après vérification des
octets. Installer en mise à jour de la Preview existante, sans désinstallation ni effacement.
Les tests de restauration destructifs restent réservés à une installation de test distincte.

## 1. Archive existante et dates, avant tout nouvel import

Plus → Santé ouvre les sources déjà conservées. Garder les années importées ; parcourir mars
puis octobre avec la date et les boutons 1/7/28 jours. L’index de navigation peut se préparer
à la première ouverture. Sur une période dense, passer à 1 h ou 15 min et avancer : une limite
doit rester explicite et les boutons utilisables, sans total partiel présenté comme complet.

Ouvrir une activité réellement ancienne reçue le 4 octobre. Dans la fiche puis la source,
comparer début/fin de réalisation, dates des sessions Samsung, import et dernière modification.
Mars doit rester mars si c’est la date source. Une contradiction doit être signalée, jamais
corrigée en devinant. Vérifier une activité, une nuit et une famille HC disponibles. Les dates
privées n’ont pas à être transmises pour signaler un problème.

Dans un épisode dense, choisir 15 min puis Détail suivant. Toucher un point de courbe et vérifier
sa valeur/date/provenance. Dans la source technique, un JSON trop volumineux doit inviter à
revenir aux champs paginés. Quitter/revenir et recréer l’écran : filtre et accès aux sources
doivent rester cohérents. Ne relancer un import que si l’on souhaite réellement de nouvelles
données ; ouvrir Santé seul ne doit ni demander HC ni déclencher son import automatique.

## 2. Assistant local et objets retrouvables

L’accès santé se contrôle dans les réglages Assistant. Essayer les cinq demandes :

- « combien ai-je couru en septembre ? » ; vérifier période, distance et sources dans Voir pourquoi ;
- « montre-moi mes dernières sorties vélo » ; contrôler dates de réalisation et provenance ;
- « comment a évolué ma FC au repos ? » ; une FC quelconque ne doit pas devenir FC au repos ;
- « compare mes deux derniers 5 km » ; vérifier distances, durée et limites de comparaison ;
- « pourquoi cette séance semble avoir été plus difficile ? » ; préciser la séance si demandé,
  puis distinguer observations, comparaison et incertitudes, sans causalité inventée.

Une information manquante doit être nommée, une période limitée également. Désactiver l’accès
local santé puis réessayer : aucune lecture de cette archive n’est attendue. Ce lot n’ajoute
pas d’envoi des données santé à un service distant.

Créer puis confirmer volontairement un programme de test : « Programme enregistré » et « Voir
le programme » doivent ouvrir le même objet, immédiatement retrouvable dans Programmes.
Revenir au fil après fermeture. Pour une séance ponctuelle enregistrée, ouvrir son reçu puis
le journal ; une séance prévue est aussi visible dans Programmes. Aucun enregistrement ne
doit recréer un doublon au second affichage du fil.

## 3. Étapes et recherche Outdoor

Plus → Outdoor → Parcours (écran Carte et parcours). Chercher Ceillac, Lac Sainte-Anne et Lac Miroir ; lire les
communes et coordonnées avant de sélectionner un homonyme. Construire Ceillac → Sainte-Anne →
Miroir → Ceillac en circuit. Réordonner par appui long puis par les boutons, supprimer et insérer
une étape ; l’ordre écrit doit être celui demandé au calcul. Passer ensuite à un parcours
ordonné Ceillac → Sainte-Anne seulement : l’arrivée ne doit pas revenir au départ.

Essayer un aller-retour explicite et un circuit avec un retour différent. Un passage commun
justifié reste permis ; une branche suivie d’un demi-tour inutile doit être refusée. Si le
point recherché est au milieu d’un lac ou hors du réseau, lire la distance d’approche annoncée :
aucun trait ne doit inventer un passage. Profil, surfaces, ponts/gués/barrières sont des données
cartographiques disponibles, sans garantie d’accès ou de sécurité. Le point tactile du profil
doit rester inspectable, comme validé physiquement sur Run50.

## 4. Zone hors ligne, fermeture et mode avion

Sur le circuit choisi, sélectionner une marge puis Estimer la zone à télécharger. Lire tailles
de transfert et de stockage, couches et couverture. Télécharger et attendre « Zone téléchargée ».
Le paquet comprend un rectangle autour de tout le tracé, pas seulement une bande étroite.

Fermer complètement l’application, activer le mode avion, puis rouvrir Outdoor → Mes zones
enregistrées. Ouvrir la zone, zoomer jusqu’aux détails autour de Sainte-Anne et de Miroir, déplacer
la carte de part et d’autre de la trace, inspecter courbes, eau, chemins et lieux. Le fond doit
rester détaillé dans la couverture téléchargée ; une vue générale trop dense invite à zoomer.
Sortir de la bordure doit montrer une absence de couverture, pas une carte prétendument complète.

La trace, les altitudes déjà présentes dans son profil, les courbes et les objets WFS sont
conservés. Relief ombré, grille d’altitude et calcul/recalcul de routage hors ligne ne sont pas
inclus. Une couche vide ne prouve pas l’absence réelle d’eau ou de refuge. Un remplacement
interrompu doit conserver l’ancien paquet complet. Supprimer une zone seulement par choix
explicite : la trace reste dans Mes parcours.

## 5. Non-régression et retour utile

Sur une séance de test, mettre en pause, quitter puis reprendre plus tard : conserver le
comportement validé sur Run50. Vérifier aussi un accès depuis Aujourd’hui, Programmes, Progrès,
Santé et les paramètres de données, sans objet enregistré devenu introuvable.

En cas de défaut, relever l’identité du build, l’écran/action, le code borné et le comportement
observé. Pour une fermeture inattendue, préciser si elle survient dans la liste, le détail,
une courbe ou les champs bruts et si une fenêtre plus petite reste navigable. Ne transmettre
ni base privée, ni phrase de sauvegarde, ni jeton, ni journal SDK contenant des données santé.
