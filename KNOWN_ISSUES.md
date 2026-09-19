# Limites et essais ouverts

Dernière bêta publiée : **0.32.0/code42**. Le cycle **`cycle/mega-beta-90`** intègre les correctifs critiques issus des retours physiques de la 0.32 : stabilisation du runtime local, feuille de route adaptative universelle et centre de synchronisation unifié. `release_go=false` tant que la recette physique Galaxy n'est pas rejouée et validée.

## Assistant local et mémoire

- **Runtime local LiteRT-LM stabilisé** :
  - Mise en cache du moteur natif (`cachedEngine`) sous verrou `Mutex` pour éviter les cycles d'allocations/désallocations répétées qui saturaient la mémoire Galaxy ;
  - Réduction de la fenêtre de contexte maximale (`maxNumTokens = 2048` au lieu de 8192) pour diviser par 4 la consommation mémoire du KV-cache natif ;
  - Reçu cryptographique d'intégrité persistant (`.receipt`) évitant de recalculer l'empreinte SHA-256 en flux sur 3,66 Go à chaque requête conversationnelle ;
  - Encadrement de l'inférence par un `timeout` strict de 25 secondes avec annulation active ;
  - Interception des alertes système de mémoire basse via `onTrimMemory(TRIM_MEMORY_RUNNING_LOW)` et libération immédiate du moteur natif ;
  - Fallback déterministe immédiat (`AssistantIntake.parse`) : aucune exception, OOM ou timeout ne peut faire fermer l'application.
- **Gestionnaire du modèle local** :
  - Affichage de l'espace disque disponible et requis avant et pendant le téléchargement ;
  - Contrôles de pause, reprise, annulation avec nettoyage de fichier partiel, et suppression du modèle installé ;
  - Progression en pourcentage et mégaoctets lisible sans déformation de mise en page.

## Synchronisation et connecteurs

- **Centre de synchronisation (Sync Hub)** :
  - Accès direct 1-tap depuis la barre supérieure et les raccourcis d'accueil ;
  - Déclenchement explicite (« Synchroniser maintenant ») avec état d'avancement et traçabilité de la dernière synchro ;
  - Répartition par source (Health Connect, fichiers GPX/FIT, observations manuelles) et affichage des éventuelles erreurs sans bloquer les autres sources ;
  - Local-first et confidentialité : aucune donnée santé ou sportive n'est envoyée vers un serveur externe lors de la synchronisation.
- **Cloud IA : désactivé par défaut**, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle étanches.
- **Samsung direct & Strava OAuth** : SDK officiel Samsung Health et clés Strava non embarqués ; Health Connect et imports GPX/FIT/TCX restent les voies physiques réelles.

## Feuille de route adaptative universelle

- Moteur universel `AdaptiveRoadmapEngine` et interface `AdaptiveRoadmapScreen` couvrant tous les sports et objectifs (course, force, répétitions, masse corporelle, etc.) ;
- Trajectoire explicable sans pourcentage pseudo-précis : *en avance*, *conforme*, *marge faible*, *trajectoire actuellement insuffisante*, *données insuffisantes* ;
- Détection des blocages actifs (douleurs déclarées, charges anatomiques élevées) et suivi de l'état des qualités physiques (en progrès, stagnante, limitante) ;
- Avancement anticipé de jalons lorsque la trajectoire est en avance ;
- Projection des 4 à 5 prochaines séances probables avec indice de confiance décroissant.

## Limites sportives et physiques ouvertes

- Les tests JVM et unitaires Kotlin/Python sont validés à 100%. La validation finale sur matériel réel (Galaxy, Health Connect Android 14, Doze mode) doit être rejouée après le build CI pour confirmer la résolution définitive des freezes constatés en 0.32.
- Le cycle de stabilisation post-0.32 est entièrement validé par le gate complet CI (run 35453160115, 807 tests) et l'APK signé Preview est assemblé (run 35453952990, SHA-256 `919126b08e59b3654743d9b576224deb5c633950c9d3a6ded97baa593f8516a4`).

Références : `HANDOFF.md`, `DECISIONS.md`, `CHANGELOG.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`.
