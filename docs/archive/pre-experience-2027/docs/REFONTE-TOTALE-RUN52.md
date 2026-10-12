> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/REFONTE-TOTALE-RUN52.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `5128c943ff6bd965265d875063f3a18d86c8cff1`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/REFONTE-TOTALE-RUN52.md), pas depuis ce dossier d’archive.

---

> **SUPERSEDÉE POUR LA CIBLE VISUELLE/UX DEPUIS LE 7 OCTOBRE 2026.**
>
> Ce document reste obligatoire pour ses acquis fonctionnels, ses non-régressions, son architecture
> et ses missions historiques. Pour toute décision de direction produit, esthétique, interaction,
> profondeur de drill-down, cohérence globale, Maps, illustrations ou niveau de rupture, la référence
> prioritaire est désormais **[REFONTE-RADICALE-V2.md](REFONTE-RADICALE-V2.md)**.
>
> Les captures statiques de référence sont archivées sous **[design-v2/](design-v2/README.md)** ;
> aucun accès live à Figma n’est requis pour reprendre.



# REFONTE TOTALE PRODUIT — RUN52

## Mandat utilisateur — 4 octobre 2026

Run52 devient un **méga-cycle de refonte produit complète**. Il ne s'agit pas d'une micro-bêta ni
d'un simple reskin. La prochaine livraison utilisateur doit donner l'impression d'une application
profondément différente : plus lisible, plus cohérente, plus belle, plus rapide à comprendre et
beaucoup plus simple à utiliser, sans perdre les fonctions ni les données déjà acquises.

Le retour physique Run51 et les critiques antérieures de la bêta 0.43 restent des **exigences de
non-régression**. Les correctifs déjà poussés dans Run52 (Outdoor, Assistant, retrouvabilité Santé,
carte hors ligne) sont conservés et intégrés à cette refonte ; ils ne constituent pas à eux seuls
une livraison.

## 1. Principe produit

Le problème principal n'est plus seulement "que sait faire l'application ?", mais :
- où trouver la fonction ;
- comprendre immédiatement ce que l'écran raconte ;
- passer du résumé au détail sans mur de texte ;
- retrouver une donnée historique ;
- distinguer l'information utile de l'audit technique ;
- démarrer une action en peu de gestes ;
- comprendre l'état actuel et l'évolution ;
- garder les fonctions avancées accessibles sans les imposer.

Une fonction introuvable, un écran illisible ou un diagnostic mélangé au parcours principal n'est
pas considéré comme livré.

## 2. Benchmark UX/UI à utiliser

La refonte peut s'inspirer fortement des produits existants, en particulier pour les principes
d'organisation, les composants visuels et les parcours. L'application reste privée et
mono-utilisateur ; l'objectif est l'efficacité personnelle, pas la différenciation marketing.

### Samsung Health
À reprendre :
- dashboard par cartes avec une information principale immédiatement lisible ;
- familles Santé cohérentes ;
- score + statut + facteurs + tendance ;
- cartes compactes qui ouvrent un détail riche ;
- date/jour navigable ;
- codes couleur sémantiques ;
- graphiques, anneaux, radar, jauges et illustrations utilisés pour expliquer plutôt que décorer ;
- séparation entre aperçu quotidien et écrans de détail ;
- navigation par piliers Activité / Sommeil / Nutrition / Pleine conscience / Constantes.

### Apple Health / Fitness
À reprendre :
- Résumé personnalisable ;
- favoris/mesures épinglées ;
- Points clés et Tendances ;
- exploration par catégories et recherche ;
- progression du court terme vers l'historique ;
- fiches métriques avec explication, graphique et sources accessibles sans polluer le résumé ;
- cohérence très forte des graphes et contrôles de période.

### Google Health / Fitbit
À reprendre :
- navigation très simple autour de grands domaines ;
- Aujourd'hui comme synthèse ;
- Coach séparé de la lecture brute ;
- écrans Fitness, Sommeil et Santé compréhensibles sans connaître la provenance des données ;
- personnalisation des métriques visibles ;
- graphiques cohérents et pédagogiques ;
- explications sur les métriques et tendances directement dans les écrans.

### Huawei Health
À reprendre :
- cartes de fonctions réordonnables ;
- écrans de santé composés de modules clairs ;
- historique accessible depuis chaque famille ;
- distinction synthèse / détail / toutes les données.

### Garmin Connect
À reprendre :
- "At a glance" personnalisable ;
- périodes hebdomadaire / mensuelle / annuelle ;
- rapports et historiques sportifs riches ;
- densité importante mais structurée par cartes et sections.

### Oura / WHOOP
À reprendre :
- Today centré sur l'état du jour ;
- quelques scores dominants, puis facteurs explicatifs ;
- tendances longues séparées du tableau de bord du jour ;
- baseline/plage habituelle plutôt qu'une valeur isolée ;
- récupération / sommeil / charge reliés entre eux ;
- synthèse puis drill-down ;
- recommandations contextuelles plutôt que bavardage générique.

### Strava
À reprendre :
- filtres par sport très visibles ;
- progression 12 semaines / année ;
- temps, distance et dénivelé comme vues alternatives ;
- historique visuel compact ;
- accès direct aux itinéraires, segments, matériel et statistiques ;
- séparation claire entre activité, progrès et outils.

### Hevy / Strong / trackers musculation
À reprendre :
- historique par exercice ;
- "précédent" visible pendant une séance ;
- records personnels ;
- graphiques charge / reps / volume ;
- calendrier et historique rapidement explorables ;
- détail d'une séance accessible depuis un point du graphe.

### Komoot / AllTrails
À reprendre :
- planification de route comme tâche principale claire ;
- choix sport + départ + arrivée + étapes visibles ;
- carte et profil reliés ;
- waypoints réordonnables ;
- surface / type de chemin / dénivelé / difficulté ;
- hors ligne présenté comme un état de carte, pas comme de la plomberie technique ;
- erreurs et segments problématiques localisés.

### Technogym / BeStronger / Home Workouts
À reprendre avec discernement :
- cartes visuelles riches pour découvrir séances/exercices ;
- grandes actions évidentes ;
- catégories colorées et iconographie ;
- progression photo / mensurations / statistiques bien séparées ;
- équipement comme voie d'entrée vers l'entraînement.

## 3. Nouvelle architecture d'information cible

### Barre principale — 5 destinations maximum
1. **Aujourd'hui**
2. **Entraînement**
3. **Assistant**
4. **Santé**
5. **Progrès**

Les anciens écrans "Objectifs" et "Plus" ne doivent plus être des fourre-tout permanents.
Objectifs, programmes, bibliothèques, réglages, Outdoor et diagnostics sont replacés dans la
destination logique.

### Aujourd'hui
Un écran quotidien court et personnalisable :
- état du jour ;
- prochaine séance / trajectoire ;
- récupération et signaux utiles ;
- activité récente ;
- un ou deux points clés ;
- raccourcis contextuels.

Pas de catalogue ni d'audit ici.

### Entraînement
- prochaine séance ;
- trajectoire 4–5 séances ;
- objectifs ;
- programmes ;
- séance libre ;
- bibliothèque exercices ;
- historique entraînement ;
- Outdoor / itinéraires ;
- matériel.

### Assistant
Conversation normale par défaut.
- une question générale reçoit une réponse générale ;
- les données personnelles sont utilisées seulement lorsqu'elles sont pertinentes ;
- capacité réelle expliquée brièvement ;
- possibilité d'attacher explicitement un écran, une activité, un objectif ou une période ;
- aucune obsession automatique santé/programme ;
- aucune création/modification durable sans confirmation ;
- captures d'écran autorisées pour le fil ordinaire.

### Santé
Écran de consultation, jamais écran de plomberie.
Sous-familles dynamiques selon les données réellement disponibles :
- Vue d'ensemble
- Activité
- Sommeil
- Cardio
- Corps
- Récupération
- Nutrition / autres si réellement alimentées

Chaque famille :
1. état actuel ;
2. tendances ;
3. historique ;
4. événements/activités ;
5. explication ;
6. provenance et qualité en niveau secondaire ;
7. brut/diagnostic uniquement dans les outils avancés.

### Progrès
- objectifs et trajectoires ;
- endurance/course ;
- force ;
- composition corporelle ;
- mobilité si mesurée ;
- tests ;
- records ;
- charge/volume ;
- historique global ;
- graphiques comparables dans le temps.

## 4. Système de lecture des données santé

### Une métrique = une fiche canonique
Chaque métrique affiche :
- valeur actuelle et unité ;
- statut éventuel si déterministe et explicable ;
- variation vs période précédente ;
- graphique ;
- sélecteur de période : jour / semaine / mois / 3 mois / année / tout ;
- points tactiles ;
- vue tableau pour valeurs exactes ;
- événements corrélés pertinents ;
- provenance compacte ;
- date de dernière observation ;
- qualité/confiance ;
- lien "Toutes les données" ;
- lien "Sources et diagnostic".

Aucune liste de centaines d'IDs fournisseur dans le parcours normal.

### Recherche globale Santé
Recherche par :
- nom de métrique ;
- activité ;
- date/période ;
- source ;
- sport ;
- appareil ;
- mots-clés personnels indexables localement.

### Favoris / épingles
L'utilisateur peut épingler les métriques et cartes importantes et réordonner son aperçu.

## 5. Langage visuel

### Thème
- vrai mode sombre + mode clair système ;
- surfaces sombres profondes, cartes légèrement relevées ;
- accent principal chaud cohérent avec l'identité actuelle ;
- couleurs secondaires réservées à la sémantique ;
- gradients uniquement pour héro/états majeurs, pas partout.

### Cartes
Trois niveaux maximum :
- Hero card : information majeure ;
- Summary card : 1 métrique / 1 décision ;
- Detail row : information secondaire.

### Typographie
- grand nombre dominant ;
- label court ;
- unité visuellement secondaire ;
- aucune phrase importante noyée dans 8 paragraphes ;
- largeur de ligne bornée ;
- densité adaptée au smartphone.

### Animations
- transitions 200–350 ms ;
- interpolation des nombres ;
- tracé progressif des graphes ;
- expansion/réduction des cartes ;
- mouvement partagé lors du passage résumé → détail ;
- placeholders/shimmer uniquement pendant chargement réel ;
- option "réduire les animations" respectée.

## 6. Bibliothèque de graphiques commune

Créer/rationaliser des composants réutilisables :
- courbe ;
- aire ;
- barres ;
- jauge ;
- anneau ;
- radar ;
- heatmap calendrier ;
- distribution ;
- timeline ;
- zones/plages de référence ;
- comparaison actuel/cible ;
- vue table.

Tous doivent partager :
- contrôle de période ;
- tooltip ;
- sélection tactile ;
- labels ;
- unités ;
- accessibilité ;
- gestion des données manquantes ;
- états vide/chargement/erreur.

## 7. Outdoor — refonte de parcours

Dès l'entrée :
- **Boucle**
- **A → B**
- **Trek / multi-étapes**

Pour A→B/Trek :
- départ ;
- arrivée ;
- étapes intermédiaires ;
- ajout/recherche d'étape ;
- glisser-déposer ;
- inversion ;
- suppression ;
- sport/mode ;
- contraintes.

Le calcul doit être validé **segment par segment**. En cas d'échec :
- nommer le segment concerné ;
- conserver les segments valides ;
- proposer recalage/recherche alternative ;
- ne jamais inventer de liaison droite.

Les culs-de-sac et retracements automatiques sont fortement pénalisés. Afficher un indicateur de
retracement lorsque nécessaire. Un aller-retour volontaire reste autorisé.

La carte résultat privilégie :
- parcours ;
- profil ;
- distance ;
- dénivelé ;
- surfaces ;
- difficulté ;
- étapes ;
- hors ligne ;
- alertes utiles.

Les POI ne doivent jamais transformer la carte en nuage de libellés.

## 8. Assistant — refonte comportementale et visuelle

- répondre d'abord à la question posée ;
- ne pas proposer systématiquement un programme ;
- ne pas ramener une discussion ordinaire à la santé ;
- utiliser les données locales seulement lorsqu'elles apportent quelque chose ;
- expliciter quand une réponse utilise une donnée personnelle ;
- permettre des questions de capacité déterministes ;
- intégrer recherche Santé/Progrès/Entraînement via ports typés ;
- conserver la séparation lecture libre / écriture confirmée.

UI :
- fil conversationnel épuré ;
- actions contextuelles discrètes ;
- possibilité d'ouvrir la donnée citée ;
- statut local/confidentiel clair mais non envahissant ;
- copie, partage/capture ordinaire, reprise, recherche dans conversations.

## 9. Critères de non-régression hérités de Run51

Conserver obligatoirement :
- archives santé pluriannuelles ;
- pagination/fenêtrage ;
- SQLCipher et protections ;
- provenance brute ;
- audit technique ;
- dates source distinctes des dates d'import ;
- écran Assistant ordinaire capturable ;
- santé brute protégée ;
- reçus canoniques et objets retrouvables ;
- pause/reprise séance ;
- inspection tactile des courbes ;
- carte hors ligne réelle ;
- aucun téléchargement OSMF détourné ;
- aucune liaison fictive de route ;
- corrections utilisateur auditables.

## 10. Stratégie de développement

Run52 est un **méga-cycle** :
1. inventaire des écrans et flux ;
2. architecture d'information ;
3. design system et composants graphiques ;
4. shell/navigation ;
5. Santé ;
6. Entraînement/Progrès ;
7. Outdoor ;
8. Assistant ;
9. cohérence globale ;
10. tests ciblés par famille ;
11. gate transversal ;
12. une seule bêta substantielle quand le produit a réellement changé.

Pas de nouvelle version pour :
- une couleur ;
- un texte ;
- un écran isolé ;
- une correction déjà contenue dans le lot.

## 11. Critère de sortie

La prochaine bêta est justifiée seulement si :
- la navigation générale est transformée ;
- Santé est lisible sans connaître Samsung/Health Connect ;
- l'historique et la recherche sont utilisables ;
- Entraînement/Progrès ont une hiérarchie claire ;
- Outdoor expose réellement boucle/A→B/trek ;
- les cartes et graphiques sont cohérents ;
- l'Assistant se comporte comme un assistant normal et sait exploiter les données pertinentes ;
- les critiques physiques Run51 et les critiques héritées de 0.43 sont intégrées ;
- le test utilisateur peut se faire par quelques missions complètes, pas par 80 contrôles isolés.

## 12. Missions utilisateur de recette finale

1. "Que s'est-il passé dans mon activité cette semaine ?"
2. "Montre-moi mon sommeil sur 3 mois et explique la tendance."
3. "Retrouve une sortie vélo de mars."
4. "Compare mes performances de course récentes à mon meilleur historique."
5. "Prépare un trek Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne → Saint-Véran → Ceillac."
6. "Crée une boucle randonnée sans aller-retour artificiel."
7. "Montre-moi l'évolution d'un exercice de musculation."
8. "Pourquoi cette prochaine séance ?"
9. "As-tu accès à mes données Samsung ?"
10. Conversation générale de plusieurs messages sans dérive automatique vers santé/programme.

La réussite de ces missions vaut plus qu'un nombre de boutons ou d'écrans ajoutés.
