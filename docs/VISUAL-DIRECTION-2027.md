# Visual Direction 2027 — intentions d’une interface vivante

> **Kit de transmission pour les autres agents** (jetons, composants, modèles d'écrans, inventaire des 16 familles, délégation, critères) : [DESIGN-UX-HANDOFF-2027](design-system/DESIGN-UX-HANDOFF-2027.md).

Canonique, 8 octobre 2026. Cette direction traduit les références Figma/Samsung déjà documentées en intentions produit durables. Elle accompagne [EXPERIENCE](EXPERIENCE-2027.md) et respecte [BOUNDARIES](BOUNDARIES-2027.md). Elle ne prétend pas avoir inspecté de nouvelles images : les pièces jointes indiquées sont absentes du runtime, et les binaires `design-v2` ont une corruption/troncature historique connue. **Aucun accès Figma requis, aucune nouvelle copie de média concurrent.**

## Transformer les références en intentions

| Référence / idée documentée | Intention durable | Liberté de conception et preuve attendue |
| --- | --- | --- |
| Figma Programme Sport : grandes formes, lumière, pastels/gradients, matière, objets vivants | Un objet a une présence, un état et une action, avec hiérarchie immédiate | Matières/couleurs/composition libres ; une ouverture réelle, lisible, fluide et continue vaut plus qu’une copie du hero |
| Figma : synthèse expressive, détails calmes | Comprendre vite puis explorer avec précision sans perdre son repère | Aucune règle de taille/ratio/carte ; mesurer accès/action/retour et grand texte |
| Samsung : accueil → résumé → détail → sous-détail/historique | Chaque information majeure se retrouve et s’explique | Parcours/IA propres ; source et date exactes restent disponibles, sans plomberie au premier plan |
| Samsung : FC, phases sommeil, composition, énergie et facteurs | Une visualisation correspond à une donnée et à son degré de connaissance | Score/phase/baseline uniquement si fourni ou calcul explicite ; aucune imitation d’une valeur absente |
| Samsung : couleur par domaine et continuité de finition | Univers reconnaissables mais application cohérente | Identités différentes, comportements de navigation/retour/focus cohérents ; pas même skin partout |
| Saut 2008 → 2027 | Manipulation, mouvement utile, profondeur et plaisir perceptible | Aucune fidélité aux mannequins géométriques, cinq onglets, surfaces Signature V2 ou animations historiques |

Une frame montre un instant. Concevoir les instants **avant, pendant et après l’action**, y compris annulation, reprise, erreur, donnée absente, clavier, soleil, grand texte et réduction des animations. Chaque élément ci-dessous reçoit la grille complète ; une modalité sans utilité est **sans effet volontaire**, pas un geste caché supposé.

## Grille de manipulation par élément

T = tap, S = swipe, P = pinch, D = drag, Sc = scroll, E = expansion, Tr = transition, H = haptique, A = état actif, R = réduction des animations. Ces propositions sont des intentions à prototyper, pas un nouveau gel de gestes ou de widgets.

| Élément / résultat utilisateur | T / S / P / D / Sc | E / Tr / H / A / R |
| --- | --- | --- |
| **Aujourd’hui / objet d’action personnel** : lire ce qui compte et agir | T ouvre action/donnée réelle ; S traverse contexte/jour si pertinent ; P sans fonction nécessaire ; D personnalise ordre seulement si utile ; Sc calme, garde action primaire | E relie raisons/détail sans mur de cartes ; Tr objet choisi garde son repère ; H confirmation durable ; A jour/action/absence identifiables ; R état final immédiat, même hiérarchie |
| **FC/SpO₂/VFC et séries** : comprendre tendance/valeur/source | T sélectionne original ; S/scrub parcourt sans inventer points ; P zoom temporel si résolution le justifie ; D déplace curseur/intervalle ; Sc parent seulement hors zone de manipulation | E ouvre fenêtre/source/lacunes ; Tr préserve date sélectionnée/résolution ; H changement discret utile, pas chaque pixel ; A valeur+unité+instant+source ; R curseur/valeur aussi exacts sans tween |
| **Sommeil / nuits / phases** : distinguer durée et enveloppe | T inspecte nuit/phase reçue ; S nuit précédente/suivante ; P détail temporel si phases disponibles ; D plage d’observation, jamais modification de source implicite ; Sc historique sans chargement complet | E facteurs/sources réellement présents ; Tr nuit→chronologie avec ancre ; H sélection sobre ; A nuit/période et manque de phases explicites ; R vue fixe informative, aucune phase créée |
| **Composition corporelle / mesures** : comparer sans confondre unités | T ouvre mesure/correction ; S période ; P temps, pas fusion d’échelles ; D sélection compare ; Sc valeurs/histoire virtualisées | E mesures alternatives/provenance ; Tr série choisie reste identifiable ; H validation explicite ; A unité/source/récence/confiance ; R labels/écarts lisibles immédiatement |
| **Couverture Samsung/HC / confiance** : savoir ce qui est reçu | T famille/jour ouvre bilan/source ; S période/source si compréhensible ; P zoom période facultatif ; D sélection d’intervalle, jamais import tacite ; Sc continuité sans réinitialiser sélection | E technique après verdict humain ; Tr bilan→archive même scope ; H seulement succès stockage ; A demandé/reçu/partiel/erreur séparés ; R progression vraie sans animation de faux 100 % |
| **Entraînement / séance vivante** : dose et contrôle d’exécution | T démarrer volontairement/pause/reprendre ; S prochaine étape si sans validation tacite ; P facultatif détail ; D ajustement borné confirmé, pas dose inventée ; Sc ne perturbe pas timer/input | E pourquoi/dose/matériel ; Tr changement d’étape conserve temps/ID/réalisé ; H pause/reprise/confirmation utile ; A exercice/état pause/restriction clair ; R chronomètre et protections identiques sans animation |
| **Programmes/objectifs / reçus** : retrouver et comprendre l’objet enregistré | T ouvre ID canonique ; S trajectoire si utile ; P chronologie facultative ; D réorganisation de brouillon validée ; Sc recherche/histoire sans perdre la place | E dose/histoire/comparabilité ; Tr reçu→objet→retour continu ; H après transaction ; A prévu/réalisé/estimé séparés ; R aucun reçu de succès anticipé |
| **Anatomie/corps** : sélectionner zone et comprendre rôles/douleur | T structure identifiable ; S face/dos si découvrable ; P zoom contrôlé ; D pan de corps zoomé sans changer douleur ; Sc détail distinct des gestes du modèle | E couches/muscles/articulations/intensité/lexique ; Tr sélection→détail conserve zone ; H sélection/confirmation distinctes ; A rôle sélectionné vs douleur/restriction sans confusion ; R figure statique exacte, alternative textuelle |
| **Exercice / média pédagogique** : comprendre posture/matériel/amplitude | T phase/détail ; S étapes/médias disponibles ; P agrandit si utile ; D scrub mouvement à phases honnêtes ; Sc consigne sans animation autonome gênante | E équipement/muscles/erreurs fréquentes ; Tr figure et instruction synchronisées ; H phase discrète facultative ; A phase/rôle/source synthétique identifiables ; R image fixe et phases accessibles, pas perte de consigne |
| **Outdoor / carte** : explorer la vraie géométrie et se repérer | T inspecte/choisit selon mode annoncé ; S pan plutôt que scroll parent ; **P zoom deux sens à restaurer sur renderer natif réel** ; D pan/point sous mode explicite ; Sc extérieur ne vole pas les deux doigts, inertie réglée | E plein écran/profil/couches ; Tr centre/zoom/sélection/consentement conservés ; H pick confirmé, jamais chaque pan ; A mode de sélection/GPS/offline clair ; R caméra instantanée sans saut de données, zoom pleinement fonctionnel |
| **Outdoor / étapes** : modifier, supprimer, réordonner | T edit/supprimer accessibles ; S action possible avec alternative visible ; P sans action ; D reorder avec accroche/alternative boutons ; Sc auto-scroll borné durant drag | E détail géocodage/point/ordre ; Tr élément garde ID, recalcul et résultat périmé visibles ; H accroche/dépôt, pas par frame ; A étape/suppression/undo/brouillon clairs ; R déplacement immédiat, ordre identique |
| **Outdoor / profil et terrain** : relier carte, altitude et praticabilité | T point source/segment ; S scrub ; P fenêtre profil si utile ; D curseur partagé sans interpoler une mesure exacte ; Sc panneau sans déplacer carte involontairement | E preuves d’accès/terrain/source/récence/inconnu ; Tr même point/scope entre carte et profil ; H sélection discrète ; A géométrie ≠ verdict sécurité ; R liaison identique sans animation, gaps jamais reliés |
| **Outdoor / zone offline et export** : connaître le fond disponible | T ouvre zone/partage volontaire ; S parcours zones facultatif ; P zoom réel offline ; D cadrage choix zone ; Sc liste couverture/taille sans réseau tacite | E manque de données/licences/limites ; Tr réouverture garde fond et route ; H succès après sauvegarde/export réel ; A zone prête/partielle/absente ; R état exact instantané, pas progression fictive |
| **Assistant / fil et contexte** : converser librement, reprendre après jours | T message/source/objet/reprendre ; S conversations ou reply si utile ; P taille texte facultative ; D sélection/copie sans faux click ; Sc historique stable, nouveau message ne vole pas lecture | E contexte pertinent sourcé/actions confirmées ; Tr retour/cold start garde fil et rafraîchit temporalité ; H succès d’action, pas chaque token ; A génération/échec/contexte joint explicites ; R streaming lisible sans apparition forcée ; capture selon politique auditée |
| **Progrès / comparaisons** : comprendre évolution fiable | T domaine/protocole/source ; S périodes comparables ; P temps si utile ; D intervalle/curseur ; Sc détail sans radar décoratif obligatoire | E confiance/cause de comparabilité/limites ; Tr axe→observations sans inventer causalité ; H sélection sobre ; A observé/calcul/estimation distingués ; R courbe/écarts identiques, aucun record sans fait |
| **Réglages / dialogues / état secondaire** : contrôler sans perdre le travail | T action explicite ; S retour/fermeture avec règle brouillon ; P sans besoin ; D contrôle uniquement si approprié et alternative ; Sc borné, clavier/grand texte compatibles | E explication avant technique ; Tr focus/retour restaurés ; H effet durable/signal erreur si utile ; A enabled/busy/error/locked accessibles ; R état final immédiat, champs persistés selon politique annoncée |

## Composition, rythme et profondeur

Définir par univers un rythme propre : calme analytique Santé, effort Entraînement, espace Outdoor, lecture conversationnelle Assistant, trajectoire Progrès. L’identité commune vient des relations entre objets, de la qualité typographique et des comportements, pas d’un wrapper unique. Garder les sous-détails aussi soignés que l’accueil. Les anciens empilements de cartes, listes techniques initiales et labels bruts ne bénéficient d’aucun droit de survie.

Lumière/matière/élévation signalent état actif et profondeur d’action. Prévoir contraste et visibilité avant blur/parallax. Animation et haptique accompagnent la manipulation et une conséquence vraie ; les moments « wow » possibles sont entrée, record réel, fin de séance, exploration d’une tendance ou itinéraire réellement calculé. Aucun mouvement permanent ni victoire sur données absentes.

Durées : langage humain global, contextualisé (`1 h 05 min`, `45 s`, `5:30/km`), temps source et précision conservés en stockage/détail. Absence affichée comme absence. Auditer toutes surfaces, pas remplacer une seule chaîne.

## Grand texte et petit écran (banc 360 dp, police 200 %)

Constat du banc de bureau (2026-10-11, **pas une mesure Galaxy**) : la composition « étiquette + date, valeur ou
bouton » sur une rangée réduisait l'étiquette à une colonne de lettres ; un titre coupait ses mots ; la seconde
action d'une paire « précédent / suivant » s'effondrait en colonne invisible ; l'en-tête de séance et le rail
occupaient tout l'écran et la série n'avait plus de place. Règles retenues, partagées par tous les univers
(`LargeText2027.kt`) :

- **Côte à côte seulement si l'étiquette garde sa place** (`LabelAndTrailing`) : sinon le compagnon passe dessous,
  pleine largeur. `SectionHeader` l'applique partout.
- **Les paires d'actions passent à la ligne** (`ActionPair`) ; les rangées de phases et de puces aussi (`FlowRow`).
- **Aucun mot de titre coupé** (`FitText`) : la taille ne baisse que si le plus long mot ne tient pas (titre de page,
  séance, parcours, objectif, historique). Le haut d'Aujourd'hui n'est pas modifié.
- **Texte agrandi (≥ 130 %)** : la séance en cours fait défiler en-tête et rail avec le contenu (seule l'action reste
  fixe) ; la barre de reprise garde où en est la séance et le repos ; le geste du jour pose le croquis au-dessus ;
  les vues 3D passent en deux lignes de deux.
- **Graphes** : marges et bandes d'étiquettes mesurées sur le texte réel ; une date ou une phase qui chevaucherait
  la précédente est omise (son trait reste), jamais superposée ; la colonne lue garde toujours la sienne. Santé :
  la bande des dates fait une fois et demie la hauteur d'une étiquette (la dernière valeur, centrée sur le bas du
  tracé, ne touche plus la date), le graphe grandit d'autant et garde sa zone tracée ; l'hypnogramme mesure ses
  couloirs et sa marge sur le nom des phases, la régularité ses heures ; le profil Outdoor allonge son pied (ruban,
  distances) et garde ses altitudes dans le cadre. À 100 %, rien ne bouge. Nombre et unité restent insécables.
- **Mouvement d'une métrique** (avant → après) : à 200 %, le libellé passe au-dessus et les deux valeurs gardent
  leurs bords.
- **Tables libellé / valeur** (synchronisation, étapes du modèle) : le libellé passe au-dessus de sa valeur ; les
  minuteurs restent dans leur anneau (chiffres réduits, anneau légèrement agrandi).

Les rendus `tools/v2/compose-check/desk/*` acceptent `DESK_WIDTH_DP=360 DESK_FONT_SCALE=2` ; les longues pages
s'allongent avec la police (`DeskWindow.canvas`), les écrans de téléphone gardent 932 dp (`DeskWindow.size`).

## États d'attente (une grammaire pour tous les univers)

`States2027.kt` (règle tirée de Santé) : **une lecture en cours** = une barre indéterminée et la phrase de ce qui se lit
(« Lecture du journal et des tests… », « Préparation de la figure… »), annoncée une fois par TalkBack ; jamais un cercle
muet au milieu d'une page. **Un calcul qui n'aboutit pas** = ce qui reste vrai (« Vos données sont conservées ») et
« Réessayer » qui relance réellement le calcul ; pas la couleur d'erreur, rien n'est perdu ; jamais un message
d'exception. Une figure en préparation garde sa place (même cadre, même arrondi) pour que rien ne saute à son
arrivée. Appliqué : Programmes, Progrès (accueil et détail), Santé, explorateur d'exercice, bibliothèque de phrases ;
Aujourd'hui (héros en calcul / en échec) et l'historique Santé suivaient déjà cette règle.

**Passages dans un univers** (`depthTransition`) : un lieu plus précis entre par la droite, le retour par la gauche, un
dixième de largeur et un fondu ; mouvement réduit : rien. Santé et Progrès partagent la même définition ; au retour,
l'accueil retrouve sa position de défilement (état sauvegardé par lieu).

## Ce que la recette 0.46 change maintenant

Pinch et scroll sont des problèmes d’interaction prioritaires, pas de décoration. Les étapes ont besoin d’un cycle complet edit/delete/reorder. L’Assistant doit se réouvrir après plusieurs jours et traiter des sujets ordinaires sans biais sportif. La lenteur Santé exige profilage d’archive et pipeline rendu/IO, sans amputation des données. La portée `FLAG_SECURE` se décide selon confidentialité réelle, verrou et transitions ; ne pas promettre des captures libres avant cet audit.

La proximité visuelle avec l’ancienne UI et le manque de profondeur/interactivité/motion sont des constats du propriétaire. La réponse est une reconstruction de l’expérience, pas un « reskin » ni un ajustement de tests pour déclarer le premium. [Registre P46](../KNOWN_ISSUES.md) : aucune correction revendiquée par ce document.

## Preuve d’une direction réussie

Comparer un parcours vivant complet : synthèse→détail→source→action→retour, geste annulé, erreur/absence, reprise et grand texte. Évaluer compréhension/trouvabilité/manipulation, temps d’ouverture, stabilité de scroll/carte, frames et mémoire sur renderer réel. Mesure JVM/preview ne prouve pas Galaxy.

Les invariants survivent ; snapshots/locators/styles de la présentation ancienne se réécrivent. Sans mouvement, les mêmes données/actions/résultats restent accessibles. Le prototype vivant doit montrer les transitions et états, puis le produit doit les réaliser ; aucun lien Figma, capture statique ou score heuristique n’est un plafond de qualité.
