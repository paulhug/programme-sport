# Backend C5 D35 — deltas qualifiés seulement

La base est `c6657019cce6f6cf1c438c86dddcffccc14d9f14` (#285). Le core hip `5f98959ae` est déjà reçu via #291 ; ce lot ajoute uniquement les deltas source `4ae2a414` et `b8192f977`, reçus sans conflit en `154570279` et `4f9ac1fe1`. Aucun code hôte, Repository, UI, codec C7 ou futur développement n’est inclus. Le pack et son empreinte sont inchangés.

## Comportement reçu

- Raccords D35 exacts : cinq séances de zones Léger, Coach sur planche/pompes MAX ou 120 s/tractions verticales/dips, et FirstAssessment pour la première traction seulement. Les plans du solveur restent inchangés ; les sources réelles des doses sont conservées. Cooper reste une mesure sans conversion qualifiée en zones, pushup_submax reste exclu, aucune force relative n’est déduite. La performance Léger est mesurée ; les zones dérivées restent des estimations.
- Descente RUN : segment initial de 10 min compris dans la sortie EASY directe, jamais un ajout de volume ; pente déclarée au plus 10 %, non technique. Espacement de sept jours sur les expositions réellement enregistrées et les intentions PLANNED à la date effective. +5 min jusqu’à 30 seulement avec réalisation et J2 admissible ≤3/10 ; >5/10 impose une pause. Marche hors champ.
- J2 : Observation volontaire MANUAL + HEALTH, métrique downhill_soreness_j2, unité score_0_10, Source.recordId lié à l’activité canonique. Le jour civil +2, le fuseau et les révisions sont vérifiés. HealthGate est appelé avant lecture du score ; aucun grant n’est créé. J2 absent/retenu/non vérifiable signifie courbatures inconnues et aucune progression. AmbitionAdoption.facts conserve son grant absent : le raccord de saisie et d’autorisation locale reste un lot applicatif explicite. Consentement en ligne distinct, aucun raccord UI annoncé.

## Preuve persistée et portée

Une unique passe ciblée a qualifié le raccord de base réellement changé : **71 tests distincts verts sur l’assemblage c665 + les deux deltas**. Les cinq XML, le journal brut et le script réellement utilisés sont dans `assembled/`. `RESULTAT.json` fixe la source testée, la commande, les résultats, le pack et les commits ; `SOURCE-SHA256SUMS` fixe les dix fichiers source du delta. Aucune suite générale, aucun APK et aucun appel IA.

Les résultats historiques des deux lots (65 tests puis 23) avaient été observés dans les sorties des outils. Les XML complets et leurs journaux texte n’avaient pas été archivés et ont été écrasés par les runs ciblés suivants : ils ne sont ni reconstruits ni présentés comme fichiers disponibles. Seul le dernier XML historique Downhill de six tests est encore disponible et copié intact dans `historical/` ; il n’est pas additionné aux 71 tests assemblés. Le complément final de Kdoc ne change aucun comportement testé.

Les quatre illustrations du premier lot de contenu restent absentes. Ce lot ne les remplace pas et ne lève pas le gate de packaging. HYROX, Brick et natation déclaratifs ne sont pas implémentés ici.
