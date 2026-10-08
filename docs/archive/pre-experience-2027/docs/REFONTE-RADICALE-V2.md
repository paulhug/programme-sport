> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/REFONTE-RADICALE-V2.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `a3a13fc8f41af5d0f4bb1fadd44cf5ebd522957b`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/REFONTE-RADICALE-V2.md), pas depuis ce dossier d’archive.

---

# PROGRAMME SPORT — DIRECTIVE MAÎTRE V2
## Refonte radicale / Ultra / interactive / premium — saut générationnel 2008 → 2027

### Statut

Cette directive devient la **référence produit/UX/UI prioritaire** pour la suite du méga-cycle.
Elle supersède la cible visuelle de Run52 sans annuler ses acquis fonctionnels, ses données, ses
tests, sa sécurité, ses règles métier ni ses exigences de non-régression.

Elle ne demande pas un reskin, ni une nouvelle série de petites retouches. Elle demande une
**reconstruction profonde de l’expérience complète de Programme Sport**, sans angle mort.

La cible mentale est volontairement extrême :

> passer d’un très vieux téléphone tactile de 2008 à un flagship 2027, type Galaxy Ultra/Z Fold
> ou autre appareil au meilleur niveau du marché, avec des technologies et interactions qui
> donnent une sensation de rupture générationnelle.

Le résultat doit être techniquement riche **dessous**, mais simple, beau, fluide et évident
**dessus**.

---

## 1. Point de reprise et mémoire permanente

Branche de travail actuelle : **chatgpt/samsung-health-android-043**.

Avant toute modification future du produit :
- vérifier le HEAD GitHub réellement présent ;
- lire AGENTS.md ;
- lire intégralement PROJECT-LAWS.md ;
- lire HANDOFF.md ;
- lire DECISIONS.md ;
- lire KNOWN_ISSUES.md ;
- lire cette directive ;
- lire docs/REFONTE-TOTALE-RUN52.md et docs/REFONTE-RUN52-IMPLEMENTATION.md pour les acquis,
  preuves et non-régressions ;
- examiner le code réel avant de décider qu’une fonction manque ou doit être réécrite.

Les exécutions Work précédentes ont montré qu’un runtime, une conversation ou un accès externe
peut disparaître. **GitHub est la mémoire permanente.**

Conséquence :
- pousser un premier checkpoint GitHub substantiel assez tôt ;
- continuer avec des checkpoints cohérents au fil du méga-cycle ;
- ne jamais attendre plusieurs heures avant toute persistance ;
- un checkpoint n’est pas une micro-bêta ;
- ne pas produire d’APK signé pour un simple checkpoint.

---

## 2. Pourquoi la refonte précédente reste insuffisante

Programme Sport possède déjà beaucoup de fonctions. Le problème principal est désormais la façon
dont elles sont présentées et reliées.

L’application a encore trop souvent une sensation de :
- bêta technique ;
- outil développeur ;
- vieux site mobile statique ;
- empilement de panneaux ;
- écrans construits fonction par fonction ;
- complexité interne exposée directement ;
- design trop prudent ;
- manque de mouvement, de profondeur, de chaleur et d’interactivité.

Principe fondamental :

> **Technique dans ce que l’application propose ; extrêmement simple dans ce qu’elle montre.**

L’utilisateur doit pouvoir profiter d’un moteur complexe sans devoir comprendre Samsung Health,
Health Connect, les IDs fournisseurs, le stockage, les pages d’import ou l’architecture interne.

---

## 3. Portée : aucune zone exclue

La mission concerne **toute l’application**, pas uniquement l’accueil et Santé.

Tout doit être re-questionné, y compris les fonctions rarement citées ou secondaires :
- Aujourd’hui / accueil ;
- Santé ;
- sommeil ;
- cardio ;
- composition corporelle ;
- récupération ;
- activité ;
- Entraînement ;
- programmes ;
- objectifs ;
- séances libres ;
- bibliothèque d’exercices ;
- fiches exercice ;
- historique d’exercice ;
- Assistant ;
- Progrès ;
- statistiques ;
- calendrier ;
- Outdoor ;
- cartes / maps ;
- itinéraires ;
- cartes hors ligne ;
- carte du corps humain ;
- douleurs / blessures / zones musculaires ;
- croquis d’exercices ;
- illustrations ;
- vidéos ou aperçus pédagogiques ;
- matériel ;
- profil ;
- paramètres ;
- synchronisation ;
- sources ;
- diagnostics ;
- formulaires ;
- champs de saisie ;
- filtres ;
- bottom sheets ;
- modales ;
- dialogues ;
- états vides ;
- états de chargement ;
- états d’erreur ;
- onboarding ;
- écrans secondaires ;
- détails profonds ;
- transitions entre écrans.

**Aucun vestige disgracieux de l’ancienne version ne doit survivre simplement parce qu’il fonctionne.**

Un accueil superbe suivi d’un écran secondaire pauvre, d’un bonhomme bâton ou d’une carte brute
est considéré comme un échec de cohérence.

---

## 4. Ce qui est sacré et ce qui ne l’est pas

### À conserver absolument
- données et archives ;
- SQLCipher et protections ;
- provenance ;
- dates source distinctes des dates d’import ;
- Samsung Health et Health Connect ;
- logique de rapprochement multi-sources ;
- moteurs d’entraînement ;
- programmes et objectifs ;
- logique Outdoor qui refuse les liaisons inventées ;
- historique ;
- moteurs déterministes ;
- confirmations d’écriture ;
- objets canoniques ;
- sécurité ;
- tests métier ;
- non-régressions Run51/Run52/0.43 ;
- règles sportives du projet.

### À ne pas préserver par inertie
- l’ancienne peau UI ;
- les anciens composants visuels ;
- les anciennes compositions ;
- les anciennes cartes si elles limitent la qualité ;
- les anciens écrans si leur structure est mauvaise ;
- l’ancienne navigation interne si elle est moins bonne.

Il est explicitement autorisé de construire une UI V2 séparée branchée sur les mêmes moteurs,
puis de remplacer progressivement l’ancienne couche.

---

## 5. Références visuelles permanentes : captures statiques, pas dépendance Figma

Figma a servi à explorer plusieurs directions et à définir une identité Programme Sport V2.
Cependant **aucun futur Work ne doit dépendre d’un lien Figma, du MCP Figma, d’un quota ou d’un
navigateur Figma**.

Les captures archivées dans docs/design-v2/ deviennent la référence durable.

### Rôle des captures Programme Sport / Figma
Elles sont **normatives pour l’identité propre Programme Sport** :
- sensation Ultra ;
- rupture structurelle ;
- premium ;
- profondeur ;
- lumière ;
- pastel ;
- gradients ;
- grandes formes ;
- objets visuels vivants ;
- synthèses expressives ;
- détails analytiques plus calmes ;
- densité maîtrisée ;
- hiérarchie ;
- modernité 2027.

Elles définissent un **langage**, pas un template à recopier pixel par pixel.

Les défauts de maquette visibles sur une capture (par exemple un chevauchement de texte) ne sont
évidemment pas des exigences produit.

---

## 6. Références Samsung Health : profondeur ET élégance

Les captures Samsung Health archivées ne sont pas seulement une référence fonctionnelle.

Elles montrent aussi :
- élégance ;
- continuité esthétique ;
- cohérence entre accueil, résumé, détail, sous-détail et historique ;
- hiérarchie claire entre valeur majeure, graphe, texte secondaire et action ;
- couleurs par domaine sans rupture d’identité ;
- écrans riches qui restent lisibles ;
- transitions mentales naturelles entre donnée résumée et donnée détaillée.

Programme Sport ne doit pas copier Samsung Health visuellement, mais doit atteindre au minimum
ce niveau de continuité et de finition, avec une identité propre plus radicale.

### Référence fonctionnelle Samsung
Les captures illustrent notamment :
- fréquence cardiaque : heures/jours/semaines/mois, plage, dernière mesure, graphe, mesures exactes,
  données liées ;
- indice de forme : score global, radar, sous-scores, objectif, progression ;
- composition corporelle : poids, muscle, graisse, eau, plages/références ;
- sommeil : score, durée réelle, phases, mouvements, facteurs ;
- santé nocturne : SpO2, température cutanée par rapport à une baseline, FC, fréquence respiratoire ;
- score d’énergie : score global et facteurs explicatifs ;
- dashboard : résumé riche et personnalisable.

---

## 7. Benchmark concurrentiel : aucune doctrine de copie ou d’invention

La règle est **le cas par cas**.

Pour chaque fonction, poser les questions suivantes :
1. Un produit tiers fait-il déjà cela exceptionnellement bien ?
2. Cette solution convient-elle réellement à Programme Sport ?
3. Peut-elle être améliorée ?
4. Faut-il la combiner avec une autre idée ?
5. Aucune solution existante n’est-elle satisfaisante, auquel cas il faut inventer ?

Le critère n’est ni :
- “est-ce original ?”
- ni “est-ce que Samsung le fait ?”

Le critère est :

> **Est-ce la meilleure solution possible pour cette fonction dans Programme Sport ?**

### Philosophie
- ne pas copier pour copier ;
- ne pas inventer pour inventer ;
- conserver ce qui est déjà optimal ;
- améliorer ce qui peut l’être ;
- combiner des idées issues de plusieurs produits ;
- créer ce qui manque ;
- garantir une cohérence totale du résultat.

### Innovation par synthèse
Le benchmark est une bibliothèque d’idées :
Samsung Health, Apple Health/Fitness, Fitbit/Google Health, Huawei Health, Garmin Connect, Oura,
WHOOP, Strava, Hevy, Strong, Technogym, BeStronger/Home Workouts, Komoot, AllTrails et toute autre
référence pertinente.

Programme Sport peut :
- reprendre un principe excellent ;
- améliorer une interaction ;
- fusionner plusieurs idées ;
- inventer une interaction nouvelle rendue possible par le fait qu’il réunit santé, entraînement,
  progression, Assistant et Outdoor.

Question de référence :

> **Si cette fonction était inventée aujourd’hui pour un flagship 2027, quelle serait la meilleure
> façon possible de la construire ?**

---

## 8. Limites propriété intellectuelle / concurrence

Le statut privé et non commercial du projet ne supprime pas les droits de propriété intellectuelle.

Il est encouragé d’étudier très fortement les produits concurrents et de reprendre :
- idées ;
- concepts fonctionnels ;
- patterns UX ;
- structures d’information ;
- mécaniques d’interaction ;
- principes de présentation.

Mais ne pas franchir les lignes rouges :
- ne pas copier du code propriétaire ;
- ne pas réutiliser des assets protégés ;
- ne pas récupérer des illustrations/animations/icônes propriétaires ;
- ne pas reproduire servilement un écran distinctif pixel par pixel ;
- ne pas contourner délibérément une protection ou une licence.

La contrainte juridique ne doit pas conduire à une prudence esthétique excessive.

Principe :

> **Benchmark agressif, réinterprétation intelligente, cohérence Programme Sport.**

---

## 9. Identité cible : “Ultra”

L’application doit paraître :
- haut de gamme ;
- sportive ;
- technologique ;
- chaleureuse ;
- fluide ;
- vivante ;
- ambitieuse ;
- moderne ;
- cohérente ;
- immédiatement utilisable.

Pas “premium” seulement parce que le fond est noir.

Le langage peut utiliser :
- pastels ;
- accents saturés ;
- surfaces profondes ;
- ombres ;
- lumière ;
- gradients ;
- transparences ;
- formes organiques ;
- halos ;
- illustrations ;
- grands chiffres ;
- objets de données vivants.

---

## 10. Principe 80 / 15 / 5

Repère de conception :

### 80 % — simplicité
Comprendre, lire, agir.

### 15 % — identité
Programme Sport doit être reconnaissable : couleurs, formes, typographie, profondeur, rythme.

### 5 % — moments “wow”
Exemples :
- ouverture de la journée ;
- nouveau record ;
- objectif atteint ;
- fin de séance ;
- synchronisation majeure ;
- génération d’itinéraire ;
- découverte d’une tendance significative.

Tout ne doit pas bouger tout le temps.

---

## 11. Synthèse expressive, détails calmes

### Écrans synthétiques
Ils peuvent être très expressifs :
- Aujourd’hui ;
- état du jour ;
- prochaine séance ;
- résumé Progrès ;
- réussite ;
- fin de séance.

Ils peuvent utiliser :
- grandes formes ;
- gradients ;
- profondeur ;
- animation ;
- objets de données vivants.

### Écrans analytiques
Ils doivent devenir plus calmes :
- fréquence cardiaque détaillée ;
- sommeil historique ;
- composition corporelle ;
- archive ;
- comparaison ;
- provenance ;
- diagnostics.

La donnée devient prioritaire sans perdre l’élégance.

---

## 12. Navigation principale

Cible conservée :
1. Aujourd’hui
2. Entraînement
3. Assistant
4. Santé
5. Progrès

Objectifs et Plus ne redeviennent pas des fourre-tout.

Outdoor est un univers fort accessible depuis Entraînement et depuis les raccourcis contextuels,
sans nécessairement devenir un sixième onglet permanent.

---

## 13. Aujourd’hui : vraie signature Programme Sport

Aujourd’hui doit répondre en quelques secondes :
- comment je vais ;
- ce qui compte ;
- ce que je dois faire.

Il peut comporter :
- un objet central vivant représentant l’état du jour ;
- un score/état seulement s’il est honnêtement calculable ;
- quelques signaux satellites pertinents ;
- prochaine séance ;
- explication courte ;
- activité récente ;
- rythme de la semaine ;
- raccourcis contextuels.

Éviter le catalogue de quinze cartes équivalentes.

L’objet central vivant/biométrique est encouragé comme signature, sans obligation de reproduire
exactement la maquette.

---

## 14. Drill-down universel : aucune donnée résumée ne doit devenir une impasse

Toute donnée importante doit être ouvrable si un détail utile existe.

### Exemple : fréquence cardiaque
Lorsqu’elles sont calculables depuis les données réellement présentes :
- dernière valeur ;
- heure/date ;
- min ;
- max ;
- moyenne ;
- repos ;
- activité ;
- course ;
- autres sports ;
- pics ;
- zones ;
- plage habituelle ;
- tendance ;
- historique ;
- graphiques interactifs ;
- périodes ;
- valeurs exactes ;
- événements/activités liés ;
- provenance ;
- qualité.

Exemple conceptuel seulement :
- max 180 ;
- min 40 ;
- moyenne course 120 ;
- moyenne repos 80.

**Aucune valeur ne doit jamais être inventée.**

---

## 15. Une métrique = un espace riche

La même profondeur doit pouvoir exister pour :
- fréquence cardiaque ;
- sommeil ;
- poids ;
- masse grasse ;
- masse musculaire ;
- masse maigre ;
- eau corporelle ;
- hydratation ;
- SpO2 ;
- stress ;
- pas ;
- distance ;
- calories ;
- charge ;
- récupération ;
- énergie ;
- fréquence respiratoire ;
- température ;
- VFC ;
- cadence ;
- puissance ;
- vitesse ;
- allure ;
- dénivelé ;
- volume musculation ;
- records ;
- objectifs ;
- force ;
- endurance ;
- souplesse ;
- cardio ;
- composition corporelle ;
- toute future métrique pertinente.

---

## 16. Fiche métrique canonique

Selon les données disponibles :
- valeur actuelle ;
- unité ;
- date/heure ;
- statut explicable ;
- baseline/plage habituelle ;
- variation ;
- comparaison période précédente ;
- graphe ;
- sélecteur de période ;
- interaction tactile ;
- point sélectionné ;
- valeur exacte ;
- table ;
- min/max/moyenne pertinents ;
- contexte activité/sommeil/repos ;
- événements liés ;
- explication ;
- tendance ;
- source/appareil ;
- qualité ;
- dernier relevé ;
- accès “Toutes les données” ;
- accès “Sources et diagnostic”.

Périodes possibles :
- heures ;
- jour ;
- semaine ;
- mois ;
- 3 mois ;
- année ;
- tout.

---

## 17. Bibliothèque graphique commune

Créer/rationaliser :
- ligne ;
- aire ;
- barres ;
- histogramme ;
- anneau ;
- jauge ;
- radar ;
- heatmap ;
- calendrier ;
- timeline ;
- distribution ;
- plage de référence ;
- comparatif ;
- actuel vs objectif ;
- profil altimétrique.

Contrat commun :
- style cohérent ;
- interaction tactile ;
- crosshair / tooltip ;
- valeurs exactes ;
- animation ;
- période ;
- accessibilité ;
- données manquantes visibles ;
- états vide/chargement/erreur.

La simplification de rendu ne modifie jamais les observations canoniques utilisées pour les calculs.

---

## 18. Santé : lecture avant plomberie

Familles dynamiques selon données présentes :
- Vue d’ensemble ;
- Activité ;
- Sommeil ;
- Cardio ;
- Corps ;
- Récupération ;
- Nutrition ;
- autres.

Progression :
résumé → tendance → historique → événements → détail → source → diagnostic.

Les informations techniques ne dominent jamais le premier niveau.

---

## 19. Synchronisation Samsung : construire la confiance

Problème critique :
l’utilisateur ne sait pas encore si ses données Samsung sont réellement présentes.

Créer un espace clair de type **État de mes données**.

Pour chaque source :
- dernière lecture ;
- dernière synchronisation ;
- fenêtre demandée ;
- période réellement couverte ;
- nombre d’éléments ;
- catégories ;
- erreurs ;
- trous ;
- état ;
- éventuelle ambiguïté.

Sources possibles :
- Samsung Health direct ;
- Samsung via Health Connect ;
- Health Connect autres apps ;
- Garmin ;
- Strava ;
- Technogym ;
- Programme Sport ;
- saisie utilisateur ;
- autres.

Statuts honnêtes :
- lecture complète de la fenêtre demandée ;
- à jour selon la source ;
- partiel ;
- trous détectés ;
- aucune donnée reçue ;
- erreur ;
- exhaustivité non vérifiable.

Ne jamais afficher “100 % synchronisé” si le protocole ne permet pas réellement de le prouver.

---

## 20. Couverture temporelle Samsung

Créer une représentation visuelle de couverture :
- mois ;
- jours ;
- catégories ;
- trous ;
- activité ;
- sommeil ;
- cardio, etc.

Une heatmap/calendrier est recommandée.

Exemple attendu :
“Mai : 28/31 jours, 11 activités, X mesures cardio, sommeil absent les 14/15/16.”

L’utilisateur doit pouvoir comparer l’archive avec sa mémoire réelle.

---

## 21. Sources et diagnostic

Conserver la plomberie, mais en second niveau :
- IDs ;
- pages ;
- curseurs ;
- versions ;
- observations ;
- événements fusionnés ;
- appareils ;
- timestamps ;
- JSON brut ;
- audit.

Ne pas supprimer les outils techniques.
Les cacher intelligemment.

---

## 22. Continuité résumé → détail

Le passage résumé → détail doit être fluide.

Exemple :
toucher “Sommeil 7 h 42” peut faire évoluer naturellement l’élément vers la page Sommeil.

Éviter :
clic → écran étranger → rupture complète → nouveau rectangle.

Les shared transitions, expansions et changements d’état naturels sont encouragés.

---

## 23. Motion

Jetpack Compose doit être utilisé comme véritable moteur d’interface.

À utiliser avec discernement :
- spring ;
- interpolation ;
- shared transitions ;
- compteurs ;
- barres ;
- anneaux ;
- graphes progressifs ;
- expansion ;
- morphing léger ;
- interactions tactiles ;
- caméra de carte animée.

Durées typiques :
200–350 ms pour interactions courantes.

Respecter le réglage système de réduction des animations.

---

## 24. Haptique

Retour haptique léger pour :
- point de graphe ;
- sélection ;
- PR ;
- objectif ;
- étape d’itinéraire ;
- confirmation importante.

Aucune vibration décorative permanente.

---

## 25. Animations illustrées

Lottie ou Rive peuvent être évalués pour :
- synchronisation ;
- succès ;
- objectif ;
- fin de séance ;
- états vides ;
- moments spéciaux.

Ne pas ajouter une dépendance sans gain mesurable.

---

## 26. Illustration et iconographie : aucun bonhomme bâton

La qualité doit s’étendre aux visuels spécialisés.

### Carte du corps humain
Pour douleurs, blessures, tensions, zones musculaires :
- silhouette crédible ;
- anatomie stylisée mais sérieuse ;
- face/dos si nécessaire ;
- zones sélectionnables précises ;
- dessin élégant ;
- qualité digne d’un produit premium.

Pas de tronc grossier avec quatre traits.

### Croquis / illustrations d’exercices
Ils doivent montrer :
- posture ;
- amplitude ;
- alignement ;
- trajectoire ;
- points de vigilance ;
- muscles ciblés si utile ;
- erreurs fréquentes si utile.

Pas de bonhommes bâtons ni de dessins enfantins.

### Vidéos / aperçus
La présentation des vidéos et médias d’exercice doit elle aussi être repensée :
- preview élégante ;
- accès clair ;
- continuité avec la fiche exercice ;
- chargement/état vide propres.

Si une bibliothèque d’assets doit être créée, utiliser un style homogène et juridiquement exploitable.

---

## 27. Entraînement : une vraie app sport dans l’app

Regrouper clairement :
- prochaine séance ;
- pourquoi cette séance ;
- trajectoire 4–5 séances ;
- programmes ;
- objectifs ;
- séance libre ;
- bibliothèque d’exercices ;
- historique ;
- Outdoor ;
- matériel ;
- progression.

Les prescriptions doivent conserver les règles du projet :
- charges clairement spécifiées ;
- poids du corps explicitement indiqué ;
- tempo/repos ;
- RPE/RIR si applicable ;
- allure numérique pour chaque course.

---

## 28. Programmes

La façon de présenter les programmes doit être revue de fond en comble :
- découverte ;
- objectifs ;
- structure ;
- prochaines séances ;
- progression ;
- calendrier ;
- modification ;
- suppression ;
- relation avec les données réelles.

Pas une simple liste technique de programmes.

---

## 29. Exercices et historique musculation

Chaque exercice peut ouvrir :
- dernier résultat ;
- précédent ;
- PR ;
- meilleur poids ;
- meilleures reps ;
- volume ;
- charge ;
- graphique ;
- calendrier ;
- séances liées ;
- technique ;
- illustration/vidéo ;
- muscles ciblés.

Référence fonctionnelle : profondeur Strong/Hevy, réinterprétée Programme Sport.

---

## 30. Progrès

Répondre à :
- qu’est-ce qui progresse ;
- qu’est-ce qui stagne ;
- qu’est-ce qui régresse ;
- où en sont les objectifs ;
- quelle trajectoire.

Inclure selon données :
- endurance ;
- course ;
- force ;
- corps ;
- composition ;
- souplesse ;
- tests ;
- records ;
- volume ;
- charge ;
- calendrier ;
- objectifs.

---

## 31. Indice de forme

Le concept Samsung est une référence fonctionnelle intéressante :
- score global ;
- radar ;
- composition corporelle ;
- cardio ;
- force ;
- endurance ;
- souplesse ;
- objectif ;
- progression.

Chaque axe doit être ouvrable.
Aucune visualisation ne doit être pure décoration.

---

## 32. Outdoor : produit spécialisé à part entière

Entrée explicite :
- **Boucle**
- **A → B**
- **Trek / multi-étapes**

Ces trois intentions sont visibles immédiatement.

---

## 33. Trek

Pour Trek :
- départ ;
- arrivée ;
- étapes ;
- ajout ;
- recherche ;
- drag & drop ;
- inversion ;
- suppression ;
- sport ;
- contraintes.

Calcul :
**segment par segment**.

En cas d’échec :
- nommer le segment ;
- conserver les segments valides ;
- expliquer ;
- proposer recalage/alternative ;
- ne jamais fabriquer un segment direct.

---

## 34. Boucles

Les boucles automatiques ne doivent plus :
- entrer dans une impasse inutile ;
- créer un demi-tour artificiel ;
- retracer sans justification.

Pénaliser :
- dead-end ;
- retracement ;
- branche aller-retour involontaire.

Un aller-retour volontaire reste possible.

---

## 35. Maps : refonte esthétique totale

La carte actuelle ne doit plus donner une sensation :
“open-source brute / prototype / bêta”.

Les données peuvent rester IGN/open-source.
Le rendu doit devenir premium :
- fonds plus chaleureux ;
- forêt sauge ;
- eau lisible ;
- relief ombré ;
- routes sobres ;
- sentiers clairs ;
- courbes de niveau douces ;
- tracé avec halo ;
- étapes lisibles ;
- POI hiérarchisés.

Aucun nuage de libellés.

---

## 36. Maps : refonte interaction et fluidité

L’expérience doit viser :
- pan/zoom fluide ;
- caméra animée ;
- rotation/inclinaison si utile ;
- contrôles non intrusifs ;
- bottom sheet ;
- profil ;
- hors ligne compréhensible ;
- feedback de chargement ;
- transitions naturelles.

---

## 37. MapLibre à évaluer sérieusement

Le rendu Canvas Compose maison ne doit pas être conservé par inertie.

Évaluer prioritairement **MapLibre Native / MapLibre Compose** pour :
- moteur cartographique spécialisé ;
- GPU ;
- styles déclaratifs ;
- couches ;
- labels ;
- caméra ;
- offline ;
- meilleure fluidité.

Si un blocage concret empêche son adoption, le documenter.
Ne pas forcer la migration si les contraintes réelles la rendent mauvaise.

---

## 38. Carte plein écran et profil synchronisé

Outdoor peut adopter une grammaire propre :
- carte quasi plein écran ;
- UI flottante ;
- chips ;
- bottom sheet ;
- profil altimétrique ;
- distance ;
- D+ ;
- surface ;
- difficulté ;
- étapes ;
- offline.

Le curseur du profil peut déplacer un point sur le trajet et inversement.

---

## 39. Assistant

L’Assistant reste généraliste.

Il ne doit pas :
- ramener les questions ordinaires à la santé ;
- proposer systématiquement un programme ;
- produire une réponse longue à une simple question de capacité.

Il doit :
- répondre d’abord à la question ;
- utiliser les données seulement si pertinent ;
- pouvoir citer/ouvrir la donnée utilisée ;
- permettre contexte explicite ;
- garder lecture libre / écriture confirmée.

Le fil ordinaire reste capturable.
Les écrans sensibles peuvent conserver leur protection.

---

## 40. Paramètres, profil, onboarding, états secondaires

Ces zones font partie de la refonte.

Elles doivent bénéficier du même niveau de :
- typographie ;
- espacements ;
- interaction ;
- transitions ;
- clarté ;
- continuité graphique.

Aucun “écran utilitaire moche” n’est accepté au motif qu’il est secondaire.

---

## 41. Stack technique

Ne pas changer de langage pour résoudre un problème d’UX.

Kotlin + Jetpack Compose restent adaptés.

Pas de migration gratuite vers :
- Flutter ;
- React Native ;
- WebView ;
- autre framework.

Un changement majeur exige un blocage mesuré et documenté.

---

## 42. Cloud / AWS / plugins

Ne pas ajouter AWS ou autre infrastructure uniquement parce qu’elle est puissante.

AWS pourra être utile plus tard pour :
- backend ;
- cloud ;
- multi-device ;
- calcul ;
- sauvegarde.

Pas comme réponse automatique au problème visuel.

À l’inverse, une dépendance spécialisée mature est acceptable si elle :
- remplace du code artisanal ;
- améliore réellement qualité/performance/maintenance ;
- a une licence compatible ;
- respecte la confidentialité.

---

## 43. Figma n’est plus un prérequis

Ne plus bloquer Work sur Figma.

Les captures statiques de docs/design-v2/ sont suffisantes comme source normative.

Aucun futur agent ne doit perdre du temps à contourner un quota Figma pour comprendre la direction.

---

## 44. Cohérence totale / test “vestiges V1”

Chaque surface reconstruite doit être évaluée contre :
- Run52 actuel ;
- références V2 ;
- objectif Ultra 2027.

Si une zone conserve essentiellement :
“Panel + texte + bouton + Panel + texte + bouton”
ou un asset très simpliste, il faut la reconsidérer.

La nouvelle app ne doit pas avoir :
- un accueil premium et des paramètres anciens ;
- des graphes modernes et une carte du corps enfantine ;
- une carte superbe et des exercices en bonhommes bâtons ;
- un Assistant moderne et des programmes façon prototype.

---

## 45. Pas de validation écran par écran

L’utilisateur ne veut pas valider :
- chaque frame ;
- chaque bouton ;
- chaque onglet ;
- chaque illustration.

Work prend les décisions raisonnables, réversibles et cohérentes de manière autonome.

Interrompre seulement pour les cas réellement prévus par PROJECT-LAWS :
autorisation externe, paiement, secret, suppression irréversible, changement de clé, juridique,
force-push destructif, information détenue uniquement par l’utilisateur, etc.

---

## 46. Checkpoints GitHub

L’autonomie ne signifie pas plusieurs heures sans sauvegarde.

Créer des checkpoints substantiels par exemple après :
- directive/design system ;
- shell V2 ;
- Santé V2 ;
- Entraînement/Progrès ;
- Outdoor ;
- cohérence finale.

Pas un commit par couleur.
Pas attendre la fin pour le premier push.

---

## 47. Bêta

Aucune micro-bêta.

Ne pas produire une bêta parce que :
- un écran est joli ;
- Santé est terminée ;
- MapLibre fonctionne ;
- une animation est ajoutée.

La prochaine bêta doit traverser assez de surfaces pour donner immédiatement :

> **“Ce n’est plus la même app.”**

---

## 48. Tests et gate

Stratégie :
tests locaux rapides → tests ciblés → corrections groupées → checkpoint substantiel →
gate transversal → unique bêta signée.

Vérifier notamment :
- données ;
- gros volumes ;
- navigation ;
- UI ;
- graphiques ;
- Assistant ;
- Outdoor ;
- accessibilité ;
- réduit-motion ;
- reprise/process death ;
- historique ;
- filtres ;
- cartes offline ;
- source/provenance.

Éviter les Actions redondantes conformément à PROJECT-LAWS.

---

## 49. Non-régressions absolues

Conserver :
- archives pluriannuelles ;
- pagination/lazy loading ;
- SQLCipher ;
- provenance ;
- audit ;
- date source ≠ date import ;
- gros volumes sans crash ;
- Samsung/HC ;
- corrections utilisateur ;
- pause/reprise ;
- prescriptions complètes ;
- sauvegarde ;
- sécurité ;
- routes réelles ;
- aucune liaison fictive ;
- offline autorisé ;
- valeurs exactes ;
- confirmations d’écriture ;
- Assistant ordinaire capturable.

---

## 50. Critères d’échec

La refonte est ratée si :
- elle ressemble encore fortement à Run52 ;
- elle est principalement recolorée ;
- elle reste dominée par des panneaux techniques ;
- Santé exige de comprendre Samsung/HC ;
- BPM n’a pas de vrai détail ;
- l’exhaustivité Samsung reste impossible à évaluer ;
- Outdoor ressemble encore à une carte bêta ;
- les cartes restent peu fluides ;
- les graphes sont statiques ;
- la carte du corps reste grossière ;
- les croquis restent enfantins ;
- les programmes/exercices/paramètres semblent appartenir à l’ancienne app ;
- l’Assistant dérive toujours hors sujet ;
- l’utilisateur doit connaître l’architecture interne.

---

## 51. Critères de réussite

À l’ouverture :
> impression immédiate flagship 2027 / Ultra / nouvelle génération.

Après quelques minutes :
> simplicité malgré la profondeur.

Après exploration :
> beaucoup de fonctions disponibles sans sensation d’usine à gaz.

À travers toute l’application :
> continuité esthétique et interaction cohérente, sans vestiges V1.

---

## 52. Missions finales de recette

La bêta doit permettre notamment :
1. comprendre son état du jour en quelques secondes ;
2. ouvrir BPM et explorer toute la fréquence cardiaque ;
3. passer heures → jour → semaine → mois ;
4. inspecter un point précis ;
5. voir le contexte de cette mesure ;
6. consulter le sommeil sur trois mois ;
7. comprendre la tendance ;
8. retrouver une activité historique ;
9. comparer une performance récente au meilleur historique ;
10. ouvrir l’indice de forme et chaque sous-score ;
11. voir l’évolution d’un exercice ;
12. comprendre la couverture Samsung ;
13. identifier les périodes manquantes ;
14. distinguer Samsung direct / HC / autres sources ;
15. préparer un trek multi-étapes ;
16. générer une boucle sans demi-tour artificiel ;
17. utiliser carte + profil ensemble ;
18. utiliser une carte agréable et fluide ;
19. comprendre pourquoi une séance est proposée ;
20. voir une carte du corps crédible ;
21. comprendre un exercice grâce à une illustration/vidéo de qualité ;
22. naviguer programmes, paramètres et écrans secondaires sans rupture de qualité ;
23. discuter plusieurs messages avec l’Assistant sans dérive automatique santé/programme.

---

## 53. Livrable final

Ne revenir vers l’utilisateur que lorsque :
- la transformation est globale ;
- le visuel est radicalement différent ;
- les principaux drill-downs fonctionnent ;
- Samsung est compréhensible ;
- Outdoor est réellement amélioré ;
- cartes/illustrations/corps/exercices ont été élevés au même niveau ;
- motion et interactions sont intégrées ;
- continuité esthétique obtenue ;
- non-régressions conservées ;
- gate transversal satisfaisant ;
- une vraie bêta mérite une recette physique Galaxy.

---

## 54. Résumé de décision produit

Pour chaque fonction :

> **Approche au cas par cas. Utiliser la meilleure solution disponible, qu’elle soit inspirée
> d’un produit existant, adaptée, combinée ou totalement nouvelle. Ne jamais copier pour copier.
> Ne jamais inventer pour inventer. Conserver ce qui est déjà optimal, améliorer ce qui peut
> l’être, créer ce qui manque, et garantir une cohérence totale à l’échelle de Programme Sport.**

La refonte doit être pensée comme un **saut de 2008 à 2027**, pas comme un lifting.
