# Experience 2027 — doctrine de reconstruction

Canonique depuis le 8 octobre 2026, mandat du propriétaire. [Lois](../PROJECT-LAWS.md) et [BOUNDARIES](BOUNDARIES-2027.md) fixent ce qui survit. [VISUAL-DIRECTION](VISUAL-DIRECTION-2027.md) traduit cette doctrine en intentions et interactions. **La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est explicitement réécrivable.**

## Droit de supprimer, reconstruire, expérimenter

L’agent peut supprimer un écran, layout, composant, wrapper, flow, navigation, animation, renderer ou architecture interne si une solution meilleure rend les mêmes capacités accessibles. Les anciennes classes/moteurs ne sont pas intouchables ; leurs contrats de données, de dose, de sécurité et de compatibilité le sont. Il justifie le gain, la conséquence et les garanties dans le lot, sans demander au propriétaire quel écran doit survivre.

La reconstruction peut modifier profondément hiérarchie, parcours, ownership de l’état, modèle de navigation et couches de rendu. Aucun ancien écran ne doit rester par simple inertie. Une bonne solution existante peut être conservée si elle gagne la comparaison. Garder Work, prendre Claude, combiner ou inventer sont des décisions de qualité, pas de loyauté envers un auteur.

Les expérimentations réversibles, prototypes vivants et interrupteurs internes temporaires sont autorisés. Ils doivent déboucher sur une expérience cohérente ; une deuxième UI permanente n’est pas une fin en soi. Ne pas soumettre des micro-bêtas au propriétaire pour transférer les arbitrages de conception. Pas de suppression irréversible de données ni de nouvel envoi sensible sous couvert d’expérimentation.

## Interaction avant décoration

Concevoir d’abord ce que la personne **comprend, touche, transforme et retrouve**. Décrire l’action primaire, les gestes secondaires, le retour, la persistance, l’annulation et l’échec. Une carte brillante sans action ou un scroll spectaculaire qui empêche de sélectionner échoue. La décoration sert la lecture, la manipulation et le sens de l’état.

Chaque surface importante possède un état actif explicite, un détail accessible, une transition avec origine/destination, et des états loading/empty/error cohérents. Une valeur absente ne se transforme pas en zéro pour remplir le visuel. Une action confirmée n’est animée comme réussie qu’après son effet durable.

Les gestes sont conçus ensemble : scroll parent, pan carte, pinch, scrub graphe, drag étape, swipe retour ne doivent pas se voler les événements. Prévoir une alternative visible et accessible à toute fonction essentielle cachée dans un geste. L’utilisateur peut revenir sans perdre le contexte, un brouillon ou sa place selon la politique annoncée.

## Mouvement, haptique, profondeur

Le mouvement explique un changement : une carte s’ouvre depuis l’objet choisi, un curseur lie graphique et détail, un élément réordonné garde son identité, la transition conserve le repère temporel. Pas de collection d’animations indépendantes. Vitesse et amplitude dépendent de l’usage/latence réelle ; l’ancien repère 200–350 ms n’est pas une loi.

Haptique sobre aux moments de manipulation/confirmation : accroche drag, changement discret de sélection, limite atteinte, succès durable. Respecter réglages/appareil, pas de vibration par pixel ni d’information transmise uniquement par haptique. La réduction des animations conserve résultat, focus et compréhension ; aucun délai artificiel, boucle ou parallax imposé. Le retour peut être immédiat ou une transition sobre sans perte d’information.

Profondeur : couches, lumière, occlusion, élévation et relations spatiales révèlent le niveau d’action et l’état. Les overlays/blur/halos restent lisibles et performants ; ce sont des choix libres, pas des signatures obligatoires. En soleil, thème sombre et grand texte, la valeur et l’action priment. « Premium » ne se mesure ni au noir, ni au nombre d’ombres.

## Une visualisation par nature de donnée

FC/SpO₂/VFC : série temporelle avec lacunes, résolution réelle et inspection originale. Sommeil : épisodes et phases réellement reçues, navigation entre nuits, durée fournie distincte de la fenêtre. Composition : plusieurs séries avec unités séparées, comparaison contextualisée et historique. Couverture Samsung : périodes réellement reçues/par famille/source, inconnues et erreurs visibles. Entraînement : prévu/réalisé, dose et repos, progression comparable. Outdoor : topologie/segments/profil/terrain, carte manipulable. Progrès : axes/domaines et incertitude, score seulement si réellement fourni/calcul défini.

Des primitives et conventions partagées peuvent assurer cohérence. Aucune obligation d’utiliser le même chart, radar, moyenne, onglet de période ou fiche canonique partout. Une courbe lissée ne doit jamais masquer des lacunes ni se faire passer pour une mesure exacte. Zoom/décimation ne modifient pas les observations.

## Univers distincts, transitions continues

Santé évoque précision et calme ; Entraînement effort et contrôle ; Outdoor espace, terrain et manipulation ; Assistant conversation et mémoire ; Progrès compréhension de trajectoire ; Aujourd’hui une synthèse/action personnelle. Ce sont des intentions, pas des palettes prescrites. Typographie, accessibilité, comportement des objets et continuité donnent l’identité commune sans imposer des cartes identiques.

Préserver les liens résumé → donnée → source et action → reçu → objet ; la structure du parcours peut changer complètement. Les transitions peuvent prendre une forme différente selon l’univers, mais leurs états et le retour restent prévisibles. L’Assistant peut parler de tout sans panneau sportif obligatoire et sans exiger un contexte sélectionné pour une conversation ordinaire.

## Inspirations sans plafond

Figma explore lumière, matière, grandes formes et objets vivants. Samsung inspire profondeur, exactitude lisible, transitions mentales résumé/détail et finition. Une maquette statique est une **frame d’une interface vivante**, pas une specification complète. Chaque frame appelle états actifs, gestes, expansion, transition, haptique et repli sans animation.

Ni fidélité pixel, ni cinq onglets, ni ratio 80/15/5, ni renderer géométrique ne constituent une cible finale. Le saut 2008 → 2027 se juge par utilisation et qualité perceptible. Respecter licences/attributions ; aucun asset/code propriétaire récupéré. Les intentions durables restent exploitables sans accès Figma et malgré les références binaires historiquement tronquées.

## Tests réécrivables et preuve de qualité

Les tests UI qui codifient seulement l’ancienne présentation sont réécrivables avec le produit : labels, tags, nombre/ordre de cartes, dimensions/couleurs, snapshots, noms de wrappers/classes/routes et timings. Ils ne sont pas un veto contre une architecture meilleure. Réécrire leur preuve du scénario, plutôt que supprimer une capacité parce que son ancien locator disparaît.

Restent obligatoires : faits exacts/sources/IDs, sauvegarde/migration, consentement/crypto, actions réelles, annulation/échec, accès aux capacités, pause/reprise, archives volumineuses, aucun faux raccord Outdoor, accessibilité et mouvement réduit. Les contrôles statiques heuristiques évoluent avec les primitives ; ils ne valident pas l’esthétique, la pédagogie ni le GPU.

Un lot produit est jugé sur parcours bout en bout et non écran isolé : temps pour trouver/comprendre/agir, erreurs, précision, fluidité, mémoire, persistance/reprise, cohérence dans les états difficiles. Les retours [P46-01 à P46-10](../KNOWN_ISSUES.md) sont le premier cahier de défauts à traiter. Les hypothèses et causes restent distinctes des observations. Les effets « wow » accompagnent une interaction ou un fait réel, jamais une métrique fabriquée.

## Sortie d’un lot

Checkpoints GitHub substantiels, suites locales/ciblées sur code modifié, preuve CI quand utile et gate final sur une candidate réellement consolidée. Pas de rebuild Run57 pour cette doctrine documentaire. Avant future candidate : lecture seule des rapports/checkpoints Claude réels, intégration sélective justifiée, garanties historiques maintenues. Retour au propriétaire seulement pour décision réservée, action extérieure indispensable, ou bêta valant une vraie recette Galaxy.
