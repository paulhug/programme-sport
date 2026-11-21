# Inspiration Samsung Health : comparatif honnête (S21+, 21/11/2026)

Observation seulement, aucun code modifié. Samsung Health (version installée sur le S21+ de test) avec les données fictives de la [passe 2](REPORT-DEVICE.md#passe-2--21112026-nuit), contre Programme Sport `b27dd12fb`.

- Captures Samsung (45) : [`device-captures/samsung/`](device-captures/samsung/) ; les nôtres : [`device-captures/nous/`](device-captures/nous/) et [`device-captures/passe2/`](device-captures/passe2/).
- **Limites de l'observation.** Les séances Samsung sont saisies à la main : pas de carte, pas d'allure par km, pas de FC par zones, pas de courbe à toucher. Ces écrans n'existent que s'il y a une montre ou un GPS réel. Le mode sombre n'a pas été capturé : il faut changer un réglage système, ce qui est hors de mon champ. Les animations sont décrites de mémoire visuelle, pas mesurées. Chez nous, Le Fil, Corps, Santé et Progrès sortent noirs dès qu'il y a des données santé (protection de capture voulue) ; je les décris d'après le texte à l'écran.

Légende des idées : **Impact** (I) et **Effort** (E), notés de 1 à 3. Classement par I÷E décroissant.

---

## 1. Accueil

Samsung : `01-accueil-haut` → `04-accueil-fin`, `31-personnaliser-accueil*`. Nous : `nous/01-jour-*`.

**Samsung fait mieux**
- **Grille de tuiles à deux colonnes** : sans défiler, on voit 1 bannière, le score d'énergie et 2 tuiles (Activité, Sommeil). Chaque tuile a sa couleur et une illustration 3D. On identifie un domaine en moins d'une seconde.
- **Chiffre héros dans la tuile** (« 72,4 kg +7,4 » avec jauge verte) : la tendance se lit sans ouvrir l'écran.
- **Personnalisation directe** : bouton « Modification de la page d'accueil » en bas, chaque tuile reçoit un « – » rouge pour la retirer, et « + » en haut pour en ajouter. Raccourcis Marche, Course, Vélo et Plus dans la tuile Exercice.
- Barre de navigation flottante (Accueil, Partage, Fitness) plus bouton « + » d'ajout rapide séparé : saisie manuelle en 1 toucher.

**Nous faisons mieux**
- **Une seule chose à faire aujourd'hui** : « Prochaine séance » occupe tout le premier écran (titre, 27 min, intensité, frise Échauffement / Principal / Gainage / Retour, muscles travaillés). Samsung n'a aucune notion de « séance du jour ».
- Pas de publicité : la première tuile Samsung est une promo de montre (« 15 % de remise… Galaxy Watch9 »), un cas d'école d'anti-confiance.
- Bouton Play central toujours accessible.

**Idées**
1. **Chiffre héros dans les cartes de l'accueil** (dernier poids, nuit, km de la semaine, avec une flèche de tendance). I3 / E1.
2. **« Le cap » en tuiles à deux colonnes** au lieu d'une liste : un objectif = une tuile colorée et sa jauge. I2 / E1.
3. **Mode « modifier l'accueil »** (retirer, ordonner des blocs) avec un « – » sur chaque bloc. I2 / E2.

## 2. Une séance de course (résumé)

Samsung : `06-course-resume-*`, `07-marche-existante-haut`, `05-journal-exercices`, `23-exercice-*`. Nous : pas de résumé de sortie disponible (aucune sortie au journal, voir F-P2).

**Samsung fait mieux**
- **En-tête photo plein cadre** (chaussure sur gazon), distance énorme (« 10,00 km »), date à droite. Effet « trophée » immédiat.
- **Grille 2×3 de cartes bordées** : Durée, Rythme moyen 05'12"/km, Calories, Vitesse 11,5 km/h… Chaque étiquette a une couleur par famille (bleu pour le temps, violet pour l'énergie).
- **Journal hebdomadaire** : en-tête « 16–22 nov. », 1:42:00, 14,20 km, 886 kcal, 2 sessions, graphique en barres glissable semaine par semaine, liste des séances en dessous. Le filtre « Tout » par type est en haut.
- Actions en haut : partager, renommer, menu (supprimer).

**Nous faisons mieux** (en théorie, sur ce qu'on a vu ailleurs)
- Contexte pédagogique (« Comprendre cette séance », sollicitation par muscle) et lien avec un objectif : Samsung affiche des chiffres sans dire ce qu'ils signifient.

**Idées**
1. **Grille 2×3 de cartes métriques à étiquette colorée** pour le résumé de sortie. I3 / E1.
2. **En-tête « trophée »** : distance en très grand sur un fond propre au sport (photo ou dégradé). I2 / E1.
3. **Bandeau hebdomadaire** total temps, km, séances au-dessus de la liste du Fil, glissable par semaine. I2 / E2.

## 3. Tendances : sommeil, poids, FC au repos

Samsung : `08-sommeil*`, `20-sommeil-*`, `09-poids*`, `21-poids-*`, `10-fc-heures|semaines|mois`. Nous : Corps > Santé et Progrès (captures noires, texte relevé).

**Samsung fait mieux, lecture en 2 secondes**
- **Onglets Heures / Jours / Semaines / Mois identiques partout**, en pilule grise sur l'onglet actif.
- **Valeur héros plus libellé « Moyenne »** (« 72,4 kg ») au-dessus du graphique, et la dernière valeur en couleur (orange) sur la courbe.
- **Échelle à droite, discrète** (69,1 / 70,6 / 72,0 / 73,4), aujourd'hui en gras, dimanche en rouge.
- Sommeil : barres verticales dégradées violettes avec un objectif pointillé (7 h). FC : points rouges par semaine, plage « 58-82 bpm » en gros, moyenne « 69 bpm » en gras.
- « Comparaison des données » (+ IMC) et « Autres données de cette période » (Nourriture, Pas, Exercice…) en bas : on passe d'un indicateur à l'autre sans revenir.

**Nous faisons mieux**
- **Honnêteté du statut** : « Lecture partielle… », « estimé d'après tes séries, pas une mesure », « Non reçu » plutôt qu'un zéro. Samsung affiche « -- h -- min » sans dire pourquoi.
- Calendrier de 90 jours en petites cases « rien d'enregistré » dans Progrès, plus le texte qui explique les absences.

**Idées**
1. **Même composant de tendance partout** : onglets J / S / M, valeur héros plus « Moyenne », dernière valeur colorée, échelle à droite. I3 / E2.
2. **Ligne d'objectif pointillée** (sommeil 7 h, km de la semaine) sur les barres. I2 / E1.
3. **Rangée « Autres données de cette période »** en bas de chaque tendance. I1 / E1.

## 4. Lancer un exercice

Samsung : `13-activite-boutons-demarrer`, `14-course-avant-depart`, `25-objectif-seance`, `26-guide-audio`, `27-options-course`, `15-course-pendant`, `16-course-fin`. Nous : `nous/05-entrainer`, `nous/06-seance-apercu`.

**Comptage des gestes**
- Samsung : appli ouverte, puis onglet Activité, défilement, « Démarrer l'activité Course », puis « Démarrer » : **3 touchers et 1 défilement**. Une fenêtre de consentement météo s'ajoute la première fois (refusée).
- Nous : appli ouverte, puis Play central, puis « Commencer cette séance » : **2 touchers**, avec une séance déjà préparée.

**Samsung fait mieux**
- **Écran avant départ minimal** : illustration, état GPS (« Pas en cours d'utilisation »), sélecteur d'objectif (Aucun / Distance / Durée / Calories) et un seul bouton.
- **Pendant l'effort** : 4 grandes cartes (Durée 00:07, Distance, Rythme, Cadence), pagination par points, cadenas pour verrouiller l'écran, Pause au centre et réglages. **Pause automatique** (« Mis en pause auto. »).
- **Fin** : bascule directe vers le résumé.

**Nous faisons mieux**
- **Moins de gestes** et une séance **structurée** (frise Échauffement 10 min / Principal 28 min / Retour 8 min, navigation « Série suivante › »). Samsung ne propose qu'un chronomètre libre.

**Idées**
1. **Bouton cadenas pendant l'effort** (anti-toucher en poche) et **pause automatique**. I3 / E2.
2. **4 grandes cartes métriques paginées** pendant l'effort. I2 / E2.
3. **Sélecteur d'objectif rapide** (distance ou durée) pour la sortie libre. I2 / E1.

## 5. Ce qui fait « premium »

**Samsung**
- **Fonds en dégradé pastel** (lavande vers pêche) derrière les cartes blanches à grands rayons (environ 28 dp) : profondeur sans ombres lourdes.
- **Illustrations 3D par domaine** (flamme, cœur, lune, cellule) : chaque tuile a une identité.
- **Typographie** : Samsung Sans, chiffres héros très gras (environ 60 sp), libellés fins gris. Grosse marge latérale (environ 24 dp), beaucoup de blanc.
- **Couleur porteuse de sens** : orange pour la dernière valeur, rouge pour dimanche et la FC, violet pour le sommeil, vert pour la jauge OK.
- Barre de navigation flottante translucide.

**Nous**
- Carte « Prochaine séance » en dégradé pêche-lavande déjà très proche de ce niveau (`nous/01-jour-1`). Écran séance bleu plein, frise colorée : fort et lisible.
- À l'inverse, Santé et Progrès sont **très textuels** (phrases d'avertissement longues) : sérieux, mais moins « premium ».

**Idées**
1. **Une illustration par domaine** (Corps, Santé, Progrès, Explorer) dans les en-têtes. I2 / E2.
2. **Texte d'honnêteté replié** derrière un « i » ou un « Comment c'est calculé », la valeur restant en avant. I3 / E1.
3. **Échelle typographique des chiffres héros unifiée** (une taille et une graisse pour toutes les valeurs principales). I2 / E1.

---

## Top 5 transverse (I÷E)

| # | Idée | I | E |
|---|---|---|---|
| 1 | Chiffre héros plus tendance dans les cartes de l'accueil | 3 | 1 |
| 2 | Grille 2×3 de cartes métriques colorées pour le résumé de sortie | 3 | 1 |
| 3 | Replier les avertissements d'honnêteté derrière un « i » | 3 | 1 |
| 4 | Composant de tendance unique J / S / M (valeur héros, échelle à droite) | 3 | 2 |
| 5 | Cadenas et pause automatique pendant l'effort | 3 | 2 |

Ce que Samsung ne fait pas et qu'il faut garder : la séance du jour prête, la pédagogie, l'honnêteté sur les données manquantes, l'absence de publicité.
