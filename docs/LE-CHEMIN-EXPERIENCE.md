# Le Chemin — spécification de l'expérience

Auteur et autorité : Claude, directeur de la conception, de l'expérience et de l'esthétique. 28/10/2026.
Compagnon de [LE-CHEMIN-PLAN-DIRECTEUR](LE-CHEMIN-PLAN-DIRECTEUR.md), qui dit *quoi* et *pourquoi* ; ce document dit *comment la personne le vit*.

Il s'inscrit dans le langage existant et ne le remplace pas. **[DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) prime** : typographie (Space Grotesk, Barlow Condensed), couleurs exactes des univers et de l'instrument, formes, mouvement, composants du §3 et grille de réception du §5.
- [PLANS-INSTRUMENT-VIVANT](PLANS-INSTRUMENT-VIVANT.md) : orbe, Copilote, Corps, Fil, refus du score opaque ;
- [INTELLIGENCE-INCARNEE-P1-P2](INTELLIGENCE-INCARNEE-P1-P2.md) : lentille, cartes vivantes, brief, états de l'orbe ;
- [FIL-DU-TEMPS-P5](FIL-DU-TEMPS-P5.md) et [CORPS-NUMERIQUE-P7-ET-SURFACES](CORPS-NUMERIQUE-P7-ET-SURFACES.md) : rivière, brouillard, couches, carte d'action P4, avenirs comparés ;
- [EXPERIENCE-2027](EXPERIENCE-2027.md), [VISUAL-DIRECTION-2027](VISUAL-DIRECTION-2027.md), [DESIGN-UX-HANDOFF-2027](design/DESIGN-UX-HANDOFF-2027.md) : grille de manipulation, grand texte, jetons, composants.

**Tout ce qui existe déjà est réutilisé.** Une surface du Chemin qui recrée une lentille, une rivière, une carte vivante ou une carte d'action au lieu de réutiliser l'existante est un défaut.

---

## 0. Cinq principes d'expérience

1. **Une phrase suffit pour commencer.** Jamais de formulaire en plusieurs écrans. La personne écrit ; l'instrument construit sous ses yeux.
2. **L'instrument montre son raisonnement.** Compris → exigé → connu → chemin. Chaque étape se voit, se touche et se corrige.
3. **L'honnêteté est un élément visuel**, pas une note de bas de page : mesuré plein, estimé hachuré, inconnu en contour, au-delà du planning dans le brouillard, couverture scellée.
4. **Jamais de pourcentage de préparation, jamais d'alarme.** Un écart se dit en mots calmes avec ses leviers. Le rouge reste réservé aux erreurs du système et aux signaux de douleur.
5. **Rien ne s'écrit sans la carte d'action P4.** Adopter, réviser, mettre en pause, abandonner : toujours avant → après, Valider, Annuler 8 s.

---

## 1. Où vit le Chemin

| Lieu | Ce qui s'y trouve | Entrée |
| --- | --- | --- |
| **L'Atelier** (feuille plein écran) | La naissance d'une ambition, en quatre temps (§2) | Orbe → appui long → « Nouvelle ambition » ; Copilote quand une phrase est reconnue comme une ambition ; premier lancement ; bouton « + » du Cap |
| **Le Cap** (bande dans Jour, sous le brief) | Une ligne par ambition active, trois au plus visibles, le reste compté | Toujours présent dès qu'une ambition existe ; absent sinon (aucune bande vide) |
| **La page Ambition** (espace Entraîner, sous-onglet Programmes renommé **Ambitions**) | Destination, cap, preuves, chemin, révisions (§4) | Ligne du Cap ; drapeau du Fil ; région du Corps ; lentille d'un objectif rattaché ; recherche globale |
| **Le Fil** | Chapitres et jalons de chaque ambition sur le futur (§6) | Existant |
| **Le Corps numérique** | Couche « Exigences » (§7) | Existant |
| **L'orbe et le brief** | Décisions de révision, prochaine séance du chemin (§8) | Existant |

Le sous-onglet `space-tab-*` « Programmes » devient « Ambitions » et liste les ambitions ; il remplace l'écran « Programmes (objectifs en trajectoire) » que DIRECTION-CLAUDE §4.1 laissait à repenser. Un objectif isolé reste possible : c'est une ambition à un seul jalon, avec la même page.

---

## 2. L'Atelier — la naissance d'une ambition

### 2.1 Forme générale

- **Une seule feuille plein écran, un seul défilement vertical.** Les quatre temps s'empilent ; chaque temps validé se replie en une ligne résumé que l'on touche pour la rouvrir. Pas d'écrans successifs, pas de bouton « Suivant » qui cache ce qui précède.
- **En haut** : la phrase de la personne, citée, en typographie éditoriale. Elle reste visible tout le long. La toucher permet de la reformuler ; l'Atelier recalcule et garde ce qui a déjà été corrigé à la main.
- **Un repère à quatre points** sous la phrase : Compris · Exigé · Connu · Chemin. Le point actif est or, les points validés or plein, les suivants en contour.
- **Ce n'est pas un chat.** Aucune bulle. Le Copilote parle dans une seule ligne d'introduction par temps (« Voici ce que j'ai compris. »), le reste est instrument.
- **Abandonner** : glisser vers le bas ou Retour. Le brouillon est conservé avec son temps courant et réapparaît dans le Cap en contour pointillé : « Ambition en cours de création · reprendre ». Supprimable d'un geste.

### 2.2 Temps 1 — « Voici ce que j'ai compris »

Contenu, de haut en bas :
- **Le défi** en titre (« Terminer la Diagonale des Fous »).
- **Des puces corrigeables** : Résultat visé (Terminer / Chrono / Classement / Seuil / Habitude / Composition) · Échéance · Cible (si dite) · Contraintes déclarées.
- **Les puces « à préciser »** : contour pointillé ambre, libellé de ce qui manque (« Échéance ? »). Elles ne bloquent pas : seule l'absence de défi bloque.
- **Ce que je n'ai pas rangé** : le contenu de `unmapped`, en italique, avec « C'est important ? » → l'ajouter en contrainte ou l'ignorer.
- **Événement inconnu** : « Je ne connais pas cet événement. » + deux champs (distance, dénivelé, ou autre grandeur pertinente) + « Je ne sais pas » toujours valable. Les valeurs saisies sont marquées *Déclaré*.
- Action primaire : **« C'est ça »**.

Gestes : toucher une puce ouvre son éditeur en place (date, valeur + unité, choix). Appui long sur une puce → lentille « Pourquoi as-tu compris cela ? » (la règle ou le modèle, et le passage de la phrase concerné).

Sans modèle installé ou s'il dépasse 2 s : l'analyseur déterministe remplit ce qu'il peut immédiatement ; si rien n'est reconnu, le temps 1 propose « Ce qui s'en rapproche » (archétypes en puces, plus « Autre chose »). L'orbe en indigo pendant une génération réelle, annulable ; jamais de faux avancement.

### 2.3 Temps 2 — « Ce que ce défi demande »

**Une liste d'exigences, pas un radar.** Trois à huit lignes. Chaque ligne :
- un **filet à gauche** dont l'épaisseur dit l'importance : Déterminante (épais) · Importante (moyen) · Utile (fin) — avec le mot, jamais la seule épaisseur ;
- le **nom de la capacité** (« Tolérance en descente ») ;
- **ce qu'elle demande, en une phrase concrète** (« Enchaîner de longues descentes sans douleur ni perte de contrôle ») et, si une fiche défi la chiffre, le chiffre en Barlow avec sa source ;
- **l'icône de région** si elle est corporelle.

Sous la liste : **la source de la carte**, toujours : « Fiche défi · Diagonale des Fous · vérifiée le 12/10/2026 » ou « Archétype ultra-trail de montagne · exigences générales, non propres à cet événement ».

Gestes : toucher une ligne → lentille de la capacité (pourquoi le défi l'exige, comment on la mesure, quelles méthodes l'application connaît, sceau). Appui long → Demander. « Voir sur le corps » → le Corps en couche Exigences, filtré sur cette ambition, en feuille, retour à l'Atelier au même endroit.

La personne peut retirer une exigence (« Je n'en ai pas besoin ») : elle passe barrée, en bas, avec la conséquence dite (« Le chemin ne la préparera pas »).

### 2.4 Temps 3 — « Où tu en es »

Les mêmes lignes, enrichies de l'état connu. Le langage visuel est celui du Corps numérique :

| Nature | Pastille | Texte |
| --- | --- | --- |
| Mesuré | Disque or **plein** | La valeur en Barlow, la date, la source (« Test Cooper · 2 680 m · 3 sept. ») |
| Estimé | Disque **hachuré** | « Estimé depuis… » + la base de l'estimation |
| Déclaré | Disque **contour plein** | « Déclaré le… » |
| Inconnu | Cercle **pointillé** et « ? » | « Je ne le sais pas encore » |

À droite de chaque ligne, **l'écart en un mot**, jamais en nombre : *Démontré* · *Proche* · *À construire* · *Grand écart* · *Inconnu*. Un écart n'est jamais rouge.

**Les questions** (trois au plus) apparaissent intercalées sous la ligne qu'elles concernent, en cartes légères :
- la question, courte ;
- « Pourquoi je te le demande » replié (ce que la réponse change dans le chemin) ;
- des réponses en puces, plus deux réponses toujours présentes : **« Je ne sais pas »** (le chemin part de l'hypothèse prudente, dite) et, quand un test du pack existe, **« Le mesurer plutôt »** (le test devient la première séance du chemin).

Si une mesure récente existe, aucune question n'est posée pour cette capacité ; la ligne montre la mesure. Journal vide : la plupart des lignes sont « Inconnu » et le temps 4 commence par une **semaine de découverte** (les tests utiles, et rien d'autre).

### 2.5 Temps 4 — « Le chemin »

De haut en bas :

1. **Le sceau de couverture** de l'ambition (§3), en grand, avec sa phrase.
2. **La rivière du chemin** : un extrait du Fil réutilisé tel quel, de maintenant jusqu'à l'échéance. Les chapitres sont des **bandes** sous la rivière, chacune titrée ; les jalons des **petits drapeaux or** ; l'événement un **grand drapeau or** nommé. Au-delà de l'horizon du planning, bandes et jalons sont dans le **brouillard** : plus loin, plus abstrait. Pincement et curseur comme dans le Fil.
3. **Le chapitre 1**, en carte : but, durée en plage (« 6 à 9 semaines »), familles de séances, **critère de sortie mesurable** (« Courir 2 h en endurance sans douleur, deux fois »).
4. **Les prochaines séances** : 4 à 5, la confiance décroissant visiblement (la première pleine, les suivantes de plus en plus en pointillé). Chacune s'ouvre sur l'aperçu de séance existant.
5. **Les répétitions générales** prévues (sortie de nuit, matériel, ravitaillement, enchaînement en conditions de course), avec leur chapitre.
6. **Ce que le chemin ne prépare pas**, s'il y a lieu (capacités Hors champ ou Accompagnées), avec le relais proposé.
7. **La négociation**, si la trajectoire connue n'atteint pas la cible (§5).
8. **Si une autre ambition est active** : « Partage de ta semaine » — minutes par ambition avant → après, tensions en mots (« Deux préparations d'endurance longue se disputent tes week-ends »), ordre de priorité réordonnable par glisser, avec boutons ↑ ↓ en alternative.
9. **La carte d'action P4** « Adopter cette ambition » : avant → après (Ambition : — → créée ; Jalons : 4 objectifs créés ; Semaine : 3 séances proposées ajoutées). Valider / Pas maintenant. Après validation : or plein, reçu, Annuler 8 s, puis ouverture de la page Ambition.

---

## 3. Le sceau de couverture

Un sceau se lit **par sa forme et son mot**, la couleur ne fait que renforcer (lisible en niveaux de gris et sous TalkBack).

| Sceau | Forme | Phrase type |
| --- | --- | --- |
| **Construit** | Disque or plein | « Je sais préparer cela avec des méthodes sourcées. » |
| **Adapté** | Disque or demi-plein (moitié hachurée) | « Je compose à partir de méthodes générales ; la spécificité de ton défi est approchée. » |
| **Accompagné** | Double anneau | « Je prépare ton corps et je suis ta pratique ; l'apprentissage et la sécurité demandent un encadrement. » |
| **Hors champ** | Cercle barré, neutre | « Je ne sais pas préparer cela de façon fiable. Voici ce que je peux faire. » |

L'ambition porte le sceau de sa capacité déterminante la moins couverte. **Le sceau est calculé depuis les registres de couverture, jamais déclaré par un document ni par le modèle** (décision D-06, [DECISION-CLAUDE-C0-C1](le-chemin/DECISION-CLAUDE-C0-C1.md) §3). Toucher le sceau → feuille listant chaque exigence avec son propre sceau et ce qui manque. Le sceau apparaît partout où l'ambition est nommée en grand : Atelier, page Ambition, ligne du Cap (en petit).

### Le refus motivé

Ce n'est pas une erreur : c'est une carte calme, cadre neutre, jamais rouge.
- Titre : « Je ne vais pas te préparer de cette façon. »
- La raison, en une ou deux phrases, avec la source.
- **« Ce que je te propose à la place »** : la voie sûre, sous forme d'ambition alternative que l'on peut ouvrir dans l'Atelier d'un toucher.
- « En savoir plus » → fiche de la bibliothèque.

Exemple apnée : refus de l'hyperventilation et de l'apnée seul dans l'eau ; proposition d'une ambition « Apnée statique à sec, encadrée » (Accompagné) et du contact d'un club.

---

## 4. La page Ambition

Une page de l'espace Entraîner (univers braise), sa propre pile de lieux, retour à la même position. Un seul héros : l'en-tête.

**En-tête**
- Nom de l'ambition (`FitText`, aucun mot coupé), sceau à droite.
- Destination : l'échéance en durée humaine (« dans 1 an et 8 mois ») et la date ; sans échéance, « sans échéance ».

**Cap** — la section la plus haute, toujours visible sans défiler à 360 dp en texte normal :
- Chapitre courant (« Chapitre 2 · Construire le volume ») et sa position (« semaine 3 sur 6 à 9 ») ;
- Prochain jalon et son critère ;
- **Trajectoire en mots** : *En avance* · *Conforme* · *Marge faible* · *Trajectoire actuellement insuffisante* · *Données insuffisantes*. Toucher → pourquoi (facteurs, preuves).
- Prochaine séance du chemin : un bouton qui lance l'aperçu.

**Preuves** — le mur des exigences : chaque exigence avec sa pastille de nature et son état. Une exigence démontrée montre sa preuve datée (« Descente 1 000 m D− sans douleur · démontrée le 12 mai »). Une preuve nouvelle arrive avec une célébration sobre (onde or, haptique de succès), seulement si elle est réelle.

**Chemin** — la rivière du chemin (comme au temps 4), avec les chapitres passés pleins.

**Révisions** — chronologie des changements du chemin, du plus récent au plus ancien : date, ce qui a changé, **la cause en une phrase**, la décision (adoptée / gardée l'ancienne). Toucher → avenirs comparés de cette révision.

**Ce que je ne sais pas** — inconnues restantes, avec leur remède (test, question).

**Actions** (bas de page, rangée qui passe à la ligne en grand texte) : Simuler (P6 sur l'ambition entière) · Modifier la destination (rouvre l'Atelier au temps 1) · Mettre en pause · Terminer ou abandonner. Toutes passent par P4.

Appui long sur n'importe quel élément → lentille. Le Copilote ouvert depuis la page reçoit l'ambition jointe (bandeau « À propos de · Ambition · … »).

---

## 5. La négociation

Quand le compositeur établit que le chemin connu n'atteint pas la cible à l'échéance, une carte apparaît (temps 4, page Ambition, ou révision) :

- Titre calme : « À cette échéance, mon chemin n'atteint pas ta cible. »
- Pourquoi, en une à trois causes, chacune ouvrant sa preuve.
- **Trois leviers de poids visuel égal**, chacun avec sa conséquence calculée par simulation, jamais devinée :
  - « Repousser à … » ;
  - « Viser … » ;
  - « Garder ta cible et ton échéance » (le chemin reste le meilleur possible, l'écart est dit).
- Aucun levier n'est présélectionné. Le choix passe par P4.

---

## 6. Le Fil

- Les **chapitres** de chaque ambition sont des bandes fines sous la rivière, sur le futur ; les **jalons** des petits drapeaux or ; l'**événement** un grand drapeau or nommé.
- Chaque ambition porte sa **teinte d'ambition** (DIRECTION-CLAUDE §2.2, décision D-02) : sarcelle, vert, bleu, rose, dans l'ordre de création, stable. La bande porte aussi le **nom** de l'ambition ; les bandes sont rangées par priorité (la plus prioritaire en haut). Au-delà de quatre ambitions actives, les suivantes sont neutres. *La version précédente de ce paragraphe, qui imposait des bandes neutres, est SUPERSEDED.*
- Dans le **brouillard** (au-delà du planning), les bandes restent visibles mais atténuées : un chapitre est une intention de plan, pas une séance.
- La lentille d'une période mentionne le chapitre de chaque ambition actif à cette date.
- Une révision en attente se lit comme les avenirs comparés existants : actuel en contour, proposé en fantôme violet de balayage.

---

## 7. Le Corps numérique — couche « Exigences »

Cinquième couche, à côté de Sollicitation, Charges, Mobilité, Douleurs.
- **Ce qu'elle montre** : les régions que les ambitions actives exigent ; l'intensité du remplissage dit l'importance (Déterminante, Importante, Utile).
- **Superposition de l'état** : démontré (or plein), estimé (hachuré), inconnu (contour pointillé).
- **Nature dite** dans l'en-tête de l'instrument : « Exigences de tes ambitions · ce n'est pas une mesure de ton corps ».
- **Filtre** par ambition (puces à la teinte de chaque ambition), « Toutes » par défaut.
- L'histoire d'une région reçoit une section « **Ce que tes ambitions lui demandent** » : chaque exigence, son ambition, son état.

---

## 8. Jour, l'orbe et le brief

**Le Cap** (bande sous le brief) : une ligne par ambition — pastille de sa teinte, nom, sceau en petit, chapitre courant, prochain jalon, trajectoire en mots. Toucher → page Ambition. Le « + » en fin de bande ouvre l'Atelier.

**Le brief** gagne deux natures, avec les glyphes existants :
- *Décision en attente* (losange ambre) : « Ton chemin vers la Diagonale peut évoluer » → carte de révision ;
- *Arrivé* (disque or) : « Nouvelle preuve : … ».

**L'orbe** : la révision en attente est une *décision en attente* (halo ambre) dans la priorité existante — séance en cours > décision > séance proposée > calme. La séance proposée est désormais celle du chemin de l'ambition prioritaire.

**La révision** elle-même est une carte P4 : avant → après sur les chapitres et les prochaines séances, deux rivières superposées (actuelle / proposée), la cause en une phrase avec ses preuves. « Garder le chemin actuel » a le même poids visuel que « Valider ». Jamais appliquée seule, sauf niveau d'autonomie accordé par la personne pour cette famille (P8), et alors toujours annulable et inscrite dans « Ce que l'IA a fait ».

---

## 9. Langage et ton

- Tutoiement, comme le reste de l'application.
- **Vocabulaire du Chemin** : ambition, chemin, chapitre, jalon, exigence, preuve, répétition générale, cap, sceau.
- **Interdits** : « programme IA », « personnalisé par l'IA », « % prêt », « score », « garanti », « tu vas réussir », « échec », toute promesse de résultat.
- Chiffres en Barlow, durées humaines (`HumanDuration`), unités toujours dites.
- Un écart se dit sans reproche ; une longue absence aussi (règle du brief existante).

---

## 10. Mouvement, haptique, accessibilité

**Mouvement** (expliquer un changement, rien de décoratif) :
- chaque temps de l'Atelier naît du précédent : la ligne validée se replie, le temps suivant s'ouvre depuis elle ;
- au temps 4, les bandes de chapitres se posent sur la rivière de gauche à droite, une fois ;
- une preuve nouvelle : onde or depuis l'exigence.

**Haptique** : léger à la validation de la compréhension ; motif de succès **après** l'écriture effective d'une adoption ou d'une révision ; motif record pour une preuve nouvelle. Rien d'autre.

**Mouvement réduit** : états finaux immédiats, mêmes informations, même hiérarchie.

**TalkBack** :
- chaque ligne d'exigence est une phrase complète (« Tolérance en descente, déterminante, estimée depuis tes sorties de septembre, écart : à construire ») ;
- actions personnalisées : « Demander à propos de… », « Voir sur le corps », « Rouvrir ce temps » ;
- le sceau est lu par son mot.

**Grand texte (200 %) et 360 dp** : règles de `LargeText2027.kt` (étiquette au-dessus de sa valeur quand elle manque de place, paires d'actions à la ligne, `FitText` sur les titres) ; la rivière garde des étiquettes de dessin fixes et la lecture agrandie passe par la lentille.

---

## 11. Jetons, scènes et contrats pour l'implémentation

**Jetons** : uniquement les valeurs de DIRECTION-CLAUDE §2 (`Universe2027.kt`, instrument `0C0810`, or `E9B865`, ambre `FF9446`, braise `FF5A3F`, balayage violet `8C7BFF`) et `MaterialTheme.colorScheme.*`, plus les **quatre teintes d'ambition** de §2.2 (décision D-02). **Aucune autre couleur, ni police, ni rayon.** Le sceau, les pastilles de nature et les bandes se construisent avec ces seules valeurs, la forme portant le sens.

**Scènes pures** dans `experience-2027/.../ambition/` (aucune règle métier, testables en JVM), suivant la convention du kit :
- `AmbitionAtelierScene` (phrase, temps courant, `UnderstandingScene`, `DemandsScene`, `StateScene`, `PathScene`) ;
- `CoverageSeal` (CONSTRUIT, ADAPTE, ACCOMPAGNE, HORS_CHAMP) et `RefusalScene` ;
- `DemandRow` (capacité, importance, phrase, chiffre sourcé, nature de l'état, écart en mot, région) ;
- `ChapterBand`, `Milestone`, `Rehearsal` ;
- `AmbitionPageScene`, `CapScene`, `ProofRow`, `RevisionEntry` ;
- `NegotiationScene` (trois leviers et leurs conséquences simulées) ;
- `WeekShareScene` (partage entre ambitions).

Hôtes Compose dans `app-ui/.../adaptive/Ambition2027.kt`, `AmbitionAtelier2027.kt`. `testTag` préfixés `ambition-` en kebab-case. Les surfaces consomment les contrats C2–C7 du plan directeur ; tant qu'un moteur n'est pas relié, l'écran le dit en toutes lettres (comme le Fil avec P6) et les captures utilisent des fixtures **marquées SYNTHÉTIQUE**.

---

## 12. États difficiles (à couvrir tous)

| Situation | Comportement attendu |
| --- | --- |
| Modèle absent | Analyseur déterministe ; sinon « Ce qui s'en rapproche » ; tout le reste de l'Atelier fonctionne |
| Modèle lent (> 2 s) | Première compréhension déterministe affichée, affinée ensuite si la personne n'a encore rien corrigé ; orbe indigo annulable |
| Journal vide | Temps 3 majoritairement « Inconnu » ; chemin ouvert par une semaine de découverte |
| Événement inconnu | Champs déclarés, sceau au mieux Adapté, source « Déclaré par toi » |
| Demande dangereuse | Refus motivé et voie sûre (§3) |
| Discipline inconnue | Exigences générales, sceau Accompagné, pratique suivie en activité déclarée |
| Ambition proche d'une existante | « Tu as déjà une ambition proche : la compléter ? » — compléter ou créer à part |
| Douleur active touchant une exigence | Ligne marquée de la restriction en mots ; chemin composé autour ; brief en décision si conflit |
| Interruption, mort du processus | Brouillon et temps courant restaurés à l'identique |
| Composition impossible (aucun créneau, aucune méthode) | Refus typés du moteur en mots (`PlanningRefusals`), jamais une phrase inventée |

---

## 13. Ce que Work doit refuser

- Un assistant de création en plusieurs écrans avec « Suivant ».
- Des bulles de conversation dans l'Atelier.
- Un radar, une jauge, un anneau de pourcentage, un « score de préparation ».
- Du rouge pour un écart ou une trajectoire insuffisante.
- Une boîte de dialogue Material pour adopter, réviser ou refuser.
- Une lentille, une rivière, une carte vivante ou une carte d'action recréées au lieu d'être réutilisées.
- Une couleur, une police ou un rayon absents de DIRECTION-CLAUDE §2 (teintes d'ambition comprises).
- Un chiffre d'événement sans source datée.

---

## 14. Réception de C6

Reçue selon la grille de DIRECTION-CLAUDE §5, plus :
- 360 dp, clair, sombre, 200 %, mouvement réduit, TalkBack ;
- parcours bout en bout des **cinq ambitions** du plan directeur (marathon chrono, grand écart, Diagonale des Fous, apnée, kitesurf), sans modèle puis avec modèle ;
- temps mesurés sur S21+ : phrase → temps 1 affiché < 300 ms en déterministe, < 2 s avec modèle ; adoption → page Ambition < 500 ms après l'écriture ;
- reprise d'un brouillon après mort du processus ;
- révision : arrivée dans le brief, orbe ambre, carte P4, adoption, Annuler 8 s, entrée dans Révisions ;
- revue esthétique par Claude avant réception, comme pour les familles du kit.
