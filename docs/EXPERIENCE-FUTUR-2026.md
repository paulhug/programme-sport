# Programme Sport — l'instrument vivant (refonte du 26 octobre 2026)

Mandat du propriétaire, 26/10 : « passer de la calèche à la voiture du futur ». Il donne carte blanche totale sur l'expérience. Les lois, les HANDOFF et les gels d'écran antérieurs ne bornent plus la présentation. **Restent sacrés :** les données, les garanties de vérité, la sécurité, le schéma et le format de sauvegarde.

Branche `claude/ux-entrainement-20261026`, PR brouillon paulhug/programme-sport#165. Ce document est la direction de l'expérience. Il prime sur les directives d'écran antérieures. En cas de doute pour un autre agent, ce sont les règles de vérité ci-dessous qui tranchent, jamais une préférence esthétique.

**Suite :** les [plans directeurs](PLANS-INSTRUMENT-VIVANT.md) fixent la suite (Copilote partout, Fil du temps, simulateur, Corps numérique, Atlas) et la gouvernance : Claude décide, Work répartit et contrôle.

## Le concept

L'application n'est plus une liste d'écrans. C'est un **instrument** qui lit le corps, guide l'effort et garde la trace de ce qui a vraiment été fait.

1. **Le Corps vivant**
   - **Ce que c'est :** à l'ouverture de Jour, et en tête de l'espace Corps, le corps entier apparaît, face et dos.
   - **Ce qu'il montre :** les muscles s'allument de l'or à la braise selon les séries **réellement enregistrées** ces 7 derniers jours.
   - **Animation :** un balayage lumineux parcourt la figure.
   - **Interaction :** le toucher ouvre le détail muscle par muscle.
   - **Sans série :** « Corps au repos ».
2. **Le cockpit de la semaine :** deux anneaux concentriques donnent les jours actifs sur 7 et les minutes vérifiées. Ces minutes sont rapportées au repère public de l'OMS (150 min), présenté comme un repère et jamais comme un objectif.
3. **L'arène**
   - **Le cadre :** la séance se joue toujours sur une scène sombre, sans navigation, sous une lumière braise.
   - **La scène de l'effort :** le geste dessiné, et la dose en chiffre géant (Barlow Condensed, lisible à deux mètres).
   - **Le minuteur :** un anneau de 256 dp avec un halo qui respire.
   - **Le compteur :** il défile comme un odomètre.
   - **La validation :** une onde de confirmation.
4. **Le métronome de tempo :** quand chaque phase du tempo est chiffrée, un point lumineux tourne au rythme prescrit, nomme la phase et vibre à chaque changement. Il se lance à la demande, n'enregistre rien et n'est jamais proposé sans durées.
5. **La signature de la séance :** chaque bilan clos porte une œuvre générative.
   - Un rayon par exercice, à la couleur de son bloc.
   - Une perle par série réalisée.
   - Un fil pointillé pour ce qui n'a pas été fait.
   - L'identifiant de la séance fixe l'orientation.
6. **L'orbe :**
   - **Toucher :** lance ou reprend la séance.
   - **Appui long :** les actions rapides jaillissent en arc (séance du jour, activité libre, douleur, Assistant). TalkBack les reçoit comme actions personnalisées.
7. **L'orbe de l'Assistant :** une sphère de lumière liquide qui respire au repos et s'emballe quand il prépare une réponse.
8. **La pile des séances suivantes :** on chasse les cartes du pouce et la suivante monte. TalkBack dispose des actions « suivante » et « précédente ».
9. **Identité :**
   - **Polices (OFL, licences dans `docs/licenses/fonts`) :** Space Grotesk pour les titres et actions, Barlow Condensed pour les chiffres, la police système pour la lecture.
   - **Univers colorés :** braise pour Entraîner, sarcelle pour Corps, vert pour Explorer, indigo pour l'Assistant, aurore pour Jour.

10. **Le Fil du temps (P5)** : dans Jour, l'onglet « Le Fil » déroule une rivière de toute la vie sportive. Les faits y sont pleins, les intentions en contour, et le brouillard commence au-delà du planning. Une lentille ouvre chaque évènement à sa source. Détails : [FIL-DU-TEMPS-P5](FIL-DU-TEMPS-P5.md).

11. **L'intelligence incarnée (P1/P2)** : un appui long sur tout objet ouvre sa lentille (ce que l'app sait, ce qu'elle ignore, comprendre · expliquer · préparer, réponse du moteur en carte vivante) ; le brief du matin compose ce qui mérite l'attention ; l'orbe dit ce qui est réellement prêt. Détails : [INTELLIGENCE-INCARNEE-P1-P2](INTELLIGENCE-INCARNEE-P1-P2.md).

12. **Le Corps numérique (P7)** : sollicitation (estimée, hachurée), charges (déclarées), mobilité (pratique, jamais mesurée sans test), douleurs (déclarées) ; une fenêtre de temps qu'on remonte et compare ; chaque région raconte son histoire et chaque écran ouvert y ramène. Détails : [CORPS-NUMERIQUE-P7-ET-SURFACES](CORPS-NUMERIQUE-P7-ET-SURFACES.md).
13. **Les Chapitres (P10)** : chaque année est une couverture avec le relief de ses mois, chaque mois un chapitre de vrais moments (premières fois, records qui battent tout l'antérieur du journal, reprises, objectifs atteints), avec son corps estimé et ses signatures ; « Ce jour-là » rappelle le même jour un mois ou des années plus tôt ; la Galerie est le mur de toutes les signatures ; le Coup d'œil est le widget d'écran d'accueil, sans santé ni douleur. Détails : [CHAPITRES-GALERIE-COUP-D-OEIL-P10](CHAPITRES-GALERIE-COUP-D-OEIL-P10.md).

## Règles de vérité (non négociables)

- Une couleur, un anneau ou un chiffre ne s'allume que sur un fait du journal.
- Corps vivant :
  - un exercice sans fiche anatomique ne colore rien et ne compte pas ;
  - la pondération est principal 1, secondaire ½, stabilisateur ¼ ;
  - c'est une estimation de sollicitation, pas une mesure de fatigue, et l'écran le dit.
- Une durée inconnue n'est jamais un zéro, et elle n'est jamais additionnée.
- Le métronome et le compteur de répétitions qu'il affiche sont des guides : rien n'est écrit.
- Toute animation se fige si les animations sont réduites. Toute information visuelle a sa phrase pour TalkBack.

## Ce que la refonte n'a pas changé

Les réducteurs, `ActiveSessionRuntime`, le journal, la sauvegarde, les permissions, la santé et la sécurité ne changent pas. Seuls la présentation, la navigation et les tests de présentation sont réécrits.

## Pour Work

Relais `docs/contracts/CLAUDE-WORK-RELAYS.md` §8 :
- CW-UX27-001 : coque, tags et mesures de coût Galaxy, dont le Corps vivant compilé hors fil principal, l'orbe et le fond animé ;
- CW-UX27-002 : course pause → reprise, présente sur la base.
