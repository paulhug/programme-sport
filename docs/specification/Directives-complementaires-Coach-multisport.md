# Directives complémentaires pour Programme Sport

Confirmation utilisateur du 17 septembre 2026 : « Ceci n’annule pas les directives mais les complète ».

Le cahier des charges initial, ses annexes, les demandes antérieures et leurs critères de validation restent applicables. Cette extension s’ajoute au périmètre existant, sans recommencer l’application ni créer un second moteur. Elle ne réduit pas le périmètre de la V1.

Le report de l’intégration Google Calendar et Samsung Calendar, expressément indiqué dans le document, est limité à cette intégration. Il ne supprime aucune autre exigence. La trajectoire doit être présentée dans l’application sous forme des 4–5 prochains entraînements envisagés.

Les exigences comprennent un Coach analytique multisport fondé sur les données réelles, plusieurs objectifs fusionnés dans un programme commun, des priorités distinctes de l’intensité, des explications, une incertitude visible et des prescriptions complètes. Les contraintes de sécurité, de récupération, de provenance, de fonctionnement hors ligne et d’absence de dette restent applicables.

Le développement doit se faire en gros lots cohérents, avec validations et checkpoints internes, puis une bêta substantielle regroupée. Les décisions réversibles sont traitées sans interruption ; seules les décisions réellement bloquantes justifient une sollicitation.

Cette mise à jour consigne les exigences. Elle ne déclare pas l’extension entièrement développée ou validée. Le code reste celui du checkpoint interne 0.27.1 audité ; la dernière bêta distribuée reste 0.27.0. Les correctifs de l’audit et les écarts ouverts restent suivis dans la passation.

## Document source

Fichier transmis : Extension_Work_Coach_Analytique_Objectifs_Trajectoire_Grosses_Betas(2).docx. Le fichier est identique octet pour octet à la copie (1) disponible ; il confirme donc le même contenu, avec la précision utilisateur ci-dessus.

SHA-256 : `5f938680a4ef911cf55e4dd3883fbadd058e60ba9c3b2e2a7e5faf16710a975d`.

Le texte intégral ci-dessous est extrait des paragraphes du document transmis. Les exemples de performances constituent des exemples d’objectifs, jamais des résultats attribués à l’utilisateur.

## Texte intégral du complément

Extension fonctionnelle normative pour ChatGPT Work

Coach analytique multisport • Objectifs multiples • Trajectoire glissante • Priorités • Grosses bêtas

Cette demande complète le cahier des charges et le développement existant. Elle ne demande pas de recommencer l’application, de refaire l’architecture ou de créer un second moteur. Work doit inspecter l’existant et réutiliser au maximum les modules, modèles de données, écrans, composants et règles déjà présents.

Instruction structurante : cette extension doit s’intégrer au moteur adaptatif actuel, à engine-core, aux objectifs, aux matrices de transfert, aux horloges de qualités, à la gestion stimulation/fatigue, aux restrictions douleur/blessure, aux données avec provenance, au fonctionnement offline-first et aux règles de sécurité déjà définies.

1. Finalité générale de l’application

Le but premier de l’application est de rassembler les données de santé, de forme et de sport de l’utilisateur, de les analyser ensemble, de comprendre son état et son évolution, puis de créer et adapter continuellement un programme réellement personnalisé selon ses objectifs, son niveau, ses contraintes, son historique et les données disponibles.

Ajouter une véritable fonction « Coach analytique multisport ».

Le Coach analytique ne doit pas être un chatbot décoratif ou une simple page de statistiques. Il doit utiliser les données réelles de l’application et le moteur existant.

Il doit notamment pouvoir expliquer : où en est l’utilisateur ; ce qui progresse, stagne ou régresse ; les qualités insuffisamment travaillées ; les priorités actuelles ; les objectifs en avance ou en retard ; les conflits et synergies entre objectifs ; pourquoi telle séance est proposée ; pourquoi une charge, un volume, une allure ou un repos ont changé ; quelles données sont insuffisantes ; le niveau de confiance de l’analyse ; et la trajectoire vers les différents objectifs.

Ne jamais transformer une corrélation en causalité certaine.

Conserver les règles fondamentales : aucune donnée manquante inventée ; provenance conservée ; incertitude visible ; une donnée isolée ne doit pas bouleverser le programme.

2. Objectifs de course sur n’importe quelle distance

Ne pas limiter les objectifs de course à quelques presets.

Permettre notamment : 1 km, 3 km, 5 km, 10 km, semi-marathon, marathon, Cooper, Luc Léger/navette, autres distances prédéfinies, distance totalement libre saisie par l’utilisateur, et objectif général sans distance précise.

Exemples : 5 km en 18:00 avant le 15/03/2027 ; 12 km en moins de 55 minutes ; course de 17,4 km ; améliorer mon Cooper ; améliorer mon endurance sans compétition prévue.

Une distance personnalisée doit être traitée comme un véritable objectif et non comme une simple note.

Le moteur doit pouvoir déterminer le niveau de départ, la cible, l’échéance éventuelle, les qualités nécessaires, les entraînements appropriés, les allures nécessaires et la progression réelle.

Toute prescription de course doit toujours contenir une allure ou une plage d’allure chiffrée. FC, zones, RPE, cadence ou puissance éventuelle peuvent compléter la prescription mais ne remplacent pas systématiquement l’allure.

3. Objectifs force, musculation et capacités physiques

Le même moteur d’objectifs doit pouvoir gérer notamment : tractions, tractions lestées, pompes, pompes max, pompes 1 min / 2 min, dips, squat, développé couché, deadlift, trap-bar, rowing, grip, portage, ruck, endurance musculaire, force relative, tronc, mobilité, exercices présents dans le dictionnaire et exercices personnalisés compatibles avec l’architecture.

Les objectifs peuvent porter sur : nombre de répétitions ; charge ; répétitions avec une charge donnée ; durée ; distance ; densité ; performance chronométrée ; amélioration générale.

Exemples : 15 tractions strictes avant le 01/04/2027 ; 8 tractions strictes avec +20 kg ; 70 pompes en 2 minutes.

4. Prescriptions sportives toujours complètes

Toute séance créée par ce nouveau Coach doit respecter les invariants déjà définis.

Pour un exercice, afficher selon le cas : séries, répétitions, charge, repos, tempo, RIR/RPE, durée, distance, watts, cadence, côté, quantité par côté et consignes techniques pertinentes.

Tout exercice sans charge externe doit être clairement identifié comme « poids du corps ».

Conserver la convention : charge à la barre connue = charge totale, barre comprise.

Les échauffements doivent rester détaillés.

Les séries d’échauffement et de montée en charge restent distinctes des séries de travail.

Les blocs de mobilité, tronc, récupération et retour au calme ne doivent pas redevenir symboliques ou disparaître à cause de cette nouvelle logique.

5. Un seul Coach multisport

Ne pas créer plusieurs moteurs indépendants pour course, musculation, escalade, natation, etc.

Il doit exister un moteur multisport commun avec des modules ou règles spécialisées par activité.

Les sports externes continuent d’alimenter les qualités physiques. Exemples : escalade → grip + tirage + tronc ; natation → aérobie + haut du corps ; vélo → aérobie + jambes ; padel → déplacements + efforts intermittents + agilité ; combat → cardio + coordination + répétition d’efforts ; ruck → portage + jambes + tronc + aérobie.

Respecter néanmoins la spécificité : beaucoup de vélo ne doit pas supprimer indéfiniment la course lorsqu’un objectif 5 km est actif.

6. Plusieurs objectifs actifs simultanément

Permettre plusieurs objectifs simultanés, avec ou sans échéance.

Exemple : 5 km en 18:00 avant mars ; 15 tractions avant avril ; 70 pompes en 2 min ; améliorer le grip ; perdre du poids ; améliorer la mobilité.

Ne jamais empiler plusieurs programmes indépendants.

Le résultat attendu est UN PROGRAMME GLOBAL FUSIONNÉ.

Le moteur doit analyser simultanément : tous les objectifs actifs ; leur priorité ; leurs échéances ; le niveau actuel ; les qualités nécessaires ; les synergies ; les conflits ; la fatigue ; les restrictions ; le matériel ; les activités réellement réalisées ; la récupération ; la spécificité requise.

Une séance peut servir plusieurs objectifs. Exemple : tractions + farmer carry + tronc peut servir tractions + grip + force relative + tronc. Une séance de course peut servir 5 km + Cooper + aérobie, sans considérer ces objectifs comme totalement équivalents.

7. Gestion des échéances

Chaque objectif peut contenir : date de création ; niveau initial ; niveau actuel ; valeur cible ; date cible facultative ; priorité ; état ; tendance ; niveau de confiance ; historique.

États possibles : Actif, En pause, Atteint, Abandonné, Archivé.

À l’approche d’une échéance importante, le moteur peut augmenter progressivement la spécificité.

Une échéance ne crée jamais une dette de séances.

Si plusieurs entraînements sont manqués, ne pas essayer de tout comprimer.

Si deux objectifs deviennent réellement incompatibles malgré les arbitrages possibles, l’application peut demander à l’utilisateur lequel doit être prioritaire. Cela doit rester rare.

8. Priorité à trois niveaux

Créer une notion de priorité de programmation, totalement distincte de l’intensité physique.

Utiliser trois niveaux simples : HAUTE, MOYENNE, FAIBLE.

Cette priorité peut concerner un objectif, une qualité physique ou une séance candidate.

HAUTE : besoin à traiter relativement rapidement, par exemple échéance proche, objectif déclaré important, qualité insuffisamment travaillée, retard significatif, spécificité nécessaire ou garde-fou anti-oubli.

MOYENNE : important mais pouvant attendre une ou plusieurs séances.

FAIBLE : entretien, complément, objectif secondaire ou qualité actuellement suffisamment couverte.

9. Priorité ≠ intensité physique

Ne jamais confondre priorité de programmation et difficulté physiologique de la séance.

Une séance peut être Priorité HAUTE et Intensité FACILE, par exemple une séance de mobilité/récupération devenue nécessaire.

Une séance difficile peut également être de priorité moyenne.

Afficher ces informations séparément.

10. Intensité physique

La difficulté prévue peut utiliser Facile / Modérée / Difficile pour une lecture rapide.

Conserver les métriques sportives précises lorsqu’elles sont nécessaires : RPE, RIR, allure, zone, watts, % charge, durée, densité.

Le label « difficile » ne remplace jamais une vraie prescription.

11. Priorité utilisateur

Permettre à l’utilisateur de définir ou modifier lui-même la priorité d’un objectif.

Exemple : Tractions → priorité HAUTE.

Le moteur doit fortement prendre en compte cette volonté.

Mais elle ne permet jamais de contourner douleur, sécurité, récupération minimale, restriction médicale, matériel indisponible ou contrainte physiologique forte.

Priorité haute ne signifie pas entraîner cette qualité quotidiennement.

12. Suppression de l’intégration Google Calendar / Samsung Calendar

Ne pas développer d’intégration Google Calendar ou Samsung Calendar dans cette extension.

La demande précédente évoquant l’ajout automatique des séances dans ces calendriers est abandonnée pour l’instant.

Cette intégration pourra éventuellement exister plus tard comme module facultatif. Elle ne doit pas compliquer le développement actuel.

13. Remplacer le calendrier par une trajectoire glissante

Créer directement dans l’application une vue « TRAJECTOIRE ACTUELLE » et/ou « PROCHAINS ENTRAÎNEMENTS ».

Cette vue doit afficher les 4 à 5 prochains entraînements actuellement envisagés par le moteur.

Ne pas utiliser une organisation lundi / mardi / mercredi / semaine 1.

L’application ne devient pas un programme hebdomadaire fixe. Elle montre un horizon glissant de séances.

Exemple : 1 — Prochaine séance : course spécifique 5 km ; 2 — Ensuite : tirage + grip + tronc ; 3 — aérobie facile ; 4 — force jambes ; 5 — mobilité / récupération.

Après chaque événement important, cet horizon peut évoluer.

14. Niveau de confiance des prochaines séances

Les 4–5 prochaines séances n’ont pas toutes la même certitude.

Afficher un niveau de stabilité/confiance. Exemple : séance 1 = Ferme / confiance élevée ; séance 2 = Probable ; séance 3 = Probable ; séance 4 = Prévisionnelle ; séance 5 = Prévisionnelle.

Plus une séance est éloignée dans l’horizon, plus elle peut être modifiée.

La première séance doit être immédiatement exploitable. Les suivantes montrent la trajectoire actuelle, pas un engagement définitif.

15. Informations affichées sur chaque future séance

Chaque carte de séance devrait pouvoir montrer au minimum : titre ; ordre probable ; priorité ; intensité physique ; durée estimée ; objectifs servis ; qualités principalement travaillées ; matériel principal ; éventuelles restrictions ; confiance de prévision ; bouton « Pourquoi ? ».

Éviter néanmoins de surcharger visuellement l’écran. Prévoir une vue compacte et davantage de détails au toucher.

16. Bouton « Pourquoi ? »

Chaque séance importante doit pouvoir expliquer sa présence.

Exemple : Objectif 5 km dans 37 jours ; dernière séance spécifique il y a 6 jours ; VMA moins couverte actuellement ; jambes suffisamment récupérées ; aucune restriction active.

De même pour la priorité : afficher les principales raisons réelles utilisées par le moteur.

Ne pas afficher un score mystérieux du type priorité = 78,4.

17. Recalcul de la trajectoire

Les prochaines séances doivent pouvoir être recalculées après un événement réellement significatif : séance terminée ; séance refusée ; autre sport ; douleur ; nouvelle restriction ; test ; progression importante ; nouvel objectif ; modification d’objectif ; mise en pause ; interruption ; reprise ; import pertinent de nouvelles données.

Ne pas recalculer les cinq séances pour une variation triviale.

Conserver la règle : le moteur n’est pas récompensé pour changer constamment quelque chose.

18. Pas aujourd’hui

Depuis la trajectoire, permettre « Pas aujourd’hui ».

Ne surtout pas faire : séance d’aujourd’hui → automatiquement déplacée demain.

Le moteur recalcule les besoins.

La séance peut revenir, changer, fusionner, perdre en priorité, disparaître ou être remplacée.

Aucune dette artificielle.

19. Actions rapides

Prévoir depuis la vue principale ou la séance : Commencer ; Pas aujourd’hui ; Autre sport ; Sans matériel / ailleurs ; Douleur / restriction ; Matériel indisponible.

Si pertinent, permettre également « Je préfère cette séance ensuite » ou « Je préfère travailler cette qualité à la prochaine séance ».

Cette préférence utilisateur est prise en compte lorsqu’elle reste compatible avec les contraintes.

20. Sports spontanés

Si l’utilisateur choisit spontanément de faire piscine, escalade, vélo, padel, marche, randonnée, combat ou autre sport, l’activité est enregistrée/importée.

Le moteur met ensuite à jour les qualités et les 4–5 prochaines séances.

Exemple : escalade → gros stimulus grip/tirage → séance grip initialement prévue peut être déplacée ou modifiée.

Ne jamais supposer automatiquement qu’un sport externe remplace parfaitement une séance programmée.

21. Création naturelle d’objectifs

Prévoir éventuellement une interface permettant d’écrire : « Je veux faire 18 min au 5 km avant mars, 15 tractions avant avril et améliorer mes pompes. »

Le système peut proposer automatiquement la conversion en objectifs structurés : type, cible, échéance, métrique, priorité proposée.

Toujours demander confirmation avant activation.

Cette fonction ne doit pas rendre l’IA générative indispensable.

Le formulaire manuel reste disponible.

22. Coach analytique et progression

Pour chaque objectif, le Coach doit pouvoir afficher : point de départ ; état actuel ; meilleur historique ; meilleur récent ; évolution totale ; évolution récente ; tendance ; temps restant ; cible ; niveau de confiance ; principaux éléments observés.

23. Projections

Si suffisamment de données comparables existent, produire une projection prudente.

Exemple : 5 km — Départ 22:14 ; Actuel estimé 20:42 ; Cible 18:00 ; Échéance 142 jours ; Tendance positive ; Projection : incertaine mais compatible / actuellement insuffisante / progression trop lente actuellement ; Confiance moyenne.

Ne jamais promettre « tu atteindras 18:00 tel jour ».

Les projections doivent inclure une incertitude.

Si les données sont insuffisantes : « Données insuffisantes pour une projection fiable. »

24. Conflits entre objectifs

Le Coach doit pouvoir distinguer objectifs synergiques, globalement neutres et partiellement concurrents.

Il arbitre automatiquement lorsqu’une solution raisonnable existe.

Demander à l’utilisateur uniquement lorsqu’il faut réellement choisir entre deux objectifs non négociables incompatibles.

25. Architecture

Réutiliser obligatoirement autant que possible : engine-core ; système d’objectifs ; horloges ; matrices ; stimulation/fatigue ; gestion douleur ; provenance ; système de confiance ; profils matériel ; tests ; historiques ; analyses ; stockage local ; connecteurs existants.

Ne pas développer un second système de programmation en parallèle.

Flux attendu : Données → état utilisateur → objectifs → échéances → priorités → contraintes → besoins physiques → candidats → fusion → 4–5 prochaines séances → exécution → données réelles → adaptation.

26. Invariants obligatoires

Aucune semaine civile fixe.

Aucun 7/7 imposé.

Aucun streak.

Aucune dette de séance.

Plusieurs objectifs donnent un programme global et non plusieurs programmes empilés.

Une séance peut répondre à plusieurs objectifs.

Priorité différente de l’intensité physique.

Une donnée inconnue reste inconnue.

Aucune course sans allure chiffrée.

Aucune prescription de force incomplète.

Échauffement/mobilité/tronc/récupération restent des composants de premier rang.

Sport externe pris en compte.

Spécificité des objectifs conservée.

Adaptations importantes explicables.

Fonctionnement offline conservé.

Aucune dépendance obligatoire à une IA générative.

Aucune intégration Google/Samsung Calendar requise dans cette extension.

27. Critères d’acceptation fonctionnels

Créer une course sur une distance libre.

Créer plusieurs objectifs de nature différente.

Leur donner des échéances différentes.

Modifier leur priorité.

Les mettre en pause et les réactiver.

Voir un seul programme global fusionné.

Voir les 4–5 prochaines séances.

Distinguer priorité et intensité.

Voir la confiance de chaque prévision.

Comprendre quels objectifs sont servis.

Ouvrir « Pourquoi ? ».

Déclarer « Pas aujourd’hui » sans simple décalage automatique.

Faire un sport différent et voir la trajectoire évoluer.

Modifier un objectif sans repartir de zéro.

Voir des analyses et graphiques correspondant aux objectifs.

Obtenir une projection prudente lorsque suffisamment de données existent.

Utiliser toutes ces fonctions sans calendrier Google/Samsung.

28. Politique de développement : gros lots et bêtas substantielles

Cette règle est très importante pour la manière de travailler avec moi.

Je ne veux plus du cycle : une petite fonctionnalité → une bêta → je teste → trois corrections → nouvelle bêta → quatre fonctions → nouvelle bêta.

Mon temps de test doit réellement valoir le coup.

Je ne dois pas passer mes journées devant le PC à tester chaque micro-évolution.

L’objectif est presque que je puisse lancer la tâche, laisser Work travailler longtemps de manière autonome, continuer mes activités, presque oublier que le développement tourne, puis revenir pour tester une bêta ayant profondément évolué.

29. Construire de très gros lots

Regrouper autant que raisonnablement possible les développements en gros blocs cohérents.

Pour cette extension, ne pas me livrer séparément : bêta A priorité ; bêta B objectifs multiples ; bêta C distance libre ; bêta D horizon 5 séances ; bêta E Coach ; bêta F projections.

Au contraire, intégrer autant de ces composants que possible avant une nouvelle bêta utilisateur.

Créer en interne autant de commits, branches, builds, tests, checkpoints et sous-lots que nécessaire.

Mais ne pas me demander de tester chacun d’eux.

30. Critère réel de sortie d’une bêta

Le critère n’est pas « j’ai terminé un lot technique ».

Le critère est : « le produit a suffisamment changé pour que le temps passé par l’utilisateur à effectuer une session complète de test soit rentable ».

Chaque nouvelle bêta doit produire une différence nette, importante et facilement perceptible par rapport à la précédente.

Idéalement elle doit réunir plusieurs nouvelles fonctions importantes, plusieurs améliorations ergonomiques, les corrections des problèmes précédemment signalés, des améliorations moteur, éventuellement des analyses supplémentaires et une stabilisation générale.

Je veux pouvoir ouvrir une nouvelle bêta et réellement avoir l’impression : « l’application a beaucoup progressé depuis la dernière fois ».

Pas : « ils ont ajouté trois boutons et corrigé deux textes ».

31. Work doit tester entre les bêtas à ma place autant que possible

Pendant ces gros lots, Work doit compiler régulièrement, exécuter les tests unitaires, les tests du moteur, les tests de base de données, vérifier les migrations, tester les cas limites, vérifier les régressions, utiliser les fixtures/mocks, inspecter les écrans, tester les parcours principaux et corriger les erreurs évidentes.

Ne pas utiliser l’utilisateur final comme système de tests automatisés.

Je suis le testeur des comportements réels et de l’ergonomie finale, pas le remplaçant d’une suite de tests.

32. Ne revenir vers moi avant la grosse bêta que pour un vrai blocage

Work peut me solliciter avant la prochaine bêta uniquement si une décision est réellement irréversible ; deux exigences normatives se contredisent réellement ; un choix utilisateur est indispensable ; un problème de sécurité exige une décision ; une API impose une limitation qui change substantiellement le produit ; ou le développement ne peut objectivement plus progresser sans ma réponse.

Ne pas m’interrompre pour une couleur secondaire, un nom interne, une petite décision d’interface réversible, une organisation de fichier, un choix technique mineur ou un détail pouvant être raisonnablement déduit.

Dans ces cas : choisir l’option la plus cohérente, sûre, testable et réversible, la documenter et avancer.

33. Avant chaque bêta utilisateur

Avant de revenir vers moi, Work doit vérifier au minimum que le build fonctionne ; les principaux parcours ne crashent pas ; les fonctions ajoutées fonctionnent ensemble ; les anciennes fonctions majeures fonctionnent toujours ; les problèmes signalés précédemment ont été traités ; les données existantes sont préservées ; les migrations éventuelles sont validées ; les mocks ne sont pas présentés comme de vraies intégrations ; les limitations restantes sont documentées.

34. À chaque grosse bêta

Fournir un changelog réellement utile contenant : Nouveautés majeures ; Améliorations ; Corrections ; Tests effectués ; Éléments restant à tester sur appareil réel ; Limitations connues ; Ce que je dois tester en priorité.

Ne pas me demander de tester 80 détails indépendamment.

Regrouper les tests en parcours complets à forte valeur.

35. Objectif de cadence utilisateur

Maximiser le ratio : valeur fonctionnelle nouvelle / temps de test utilisateur.

Je préfère attendre davantage entre deux versions et recevoir une bêta transformée, plutôt que multiplier les petites versions.

Sauf problème critique : travaille longtemps, accumule les améliorations, teste en interne et reviens avec une grosse bêta.

INSTRUCTION FINALE À WORK

Commence par analyser l’état actuel du projet et identifier tout ce qui existe déjà afin de ne rien réécrire inutilement.

Cette demande remplace l’idée précédente d’intégrer Google Calendar ou Samsung Calendar : la trajectoire future est désormais visualisée directement dans l’application sous forme d’un horizon glissant des 4–5 prochains entraînements.

Construis cette extension en réutilisant le moteur et les données existants. N’introduis pas de semaine fixe. Ne crée pas plusieurs programmes concurrents. Plusieurs objectifs doivent être fusionnés dans une trajectoire unique.

Développe en gros lots. N’interromps pas régulièrement le travail pour me remettre des micro-bêtas. Mon temps de test doit être rentable. Reviens vers moi seulement lorsque l’application a suffisamment évolué pour qu’une nouvelle session de test utilisateur soit réellement justifiée, sauf blocage critique nécessitant impérativement ma décision.

Le résultat attendu de la prochaine grosse bêta doit représenter un changement substantiel du produit, et non une accumulation de quelques modifications mineures.
