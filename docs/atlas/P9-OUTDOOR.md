# Atlas sur l'Explorer — delta pour Codex (#209)

Branche : `grok/atlas-outdoor-20261027`.
Base : `codex/integration-experience-190-20261027` (`3de7db8bd963ffc20a98abb7da77ba23105b644d`).
Moteur reçu tel quel depuis #213 (`818afd184b1f10fa95d1af81c688c8476d538ebb`), sans reprendre `RouteService` de cette branche.

## Ce qui est branché

- `AtlasJourneyBinding` ne reconstruit plus le ruban. Il appelle `AtlasJourneyReading`, qui appelle `AtlasRibbonFeed`.
- Le ruban dessiné reste `TerrainRibbon2027` / `AtlasReading`. Aucun second plan.
- `RoutePlanner` passe la publication si le parcours affiché en fait partie, et distingue **retenu**, **aperçu** et **reçu**.
- Un toucher (`RouteController.select`) fixe le parcours de la carte et de la sortie. Sans toucher, un `selectedId` publié par l'analyse devient le parcours affiché. Un toucher déjà fait n'est pas remplacé.
- `AtlasEffortBinding` ne transmet une altitude que si `AtlasProvenance.establishes` la reconnaît. La note exacte `IgnRelief.PROFILE_NOTE_FR` suffit ; un nom de fichier non.
- `RouteService` écrit cette note via la constante, après un profil IGN réellement lu. Le reste du service Codex (variantes, messages) n'est pas repris depuis #213.

## Parcours

Explorer → intention (`RouteController.inquire`) → propositions reçues → choix explicite → carte existante → départ Outdoor (`OutingMetadata.routeId`) → trace canonique relue par `atlasTraces` → ruban (suivi, temps actif, fantôme si l'ancienne sortie est le même itinéraire) → historique déjà porté par l'enregistreur.

Une trace dont `routeId` n'est pas celui du parcours n'entre pas dans le ruban. Un aperçu n'est pas libellé comme un itinéraire retenu. `geometryInvented` et `writesJournal` restent faux.

## Fichiers

Moteur #213 : `AtlasProvenance`, `AtlasRibbonFeed`, `AtlasRun.reliefPhrase`, `AtlasSegmentEffort`, `AtlasSpatial`, `IgnRelief`, tests associés.
`IgnRelief` garde `package com.programmesport` : le fichier de #213 omettait cette ligne, et le type n'était plus visible.

Raccord : `AtlasJourneyReading`, `AtlasJourneyBinding`, `RoutePlanner`, `RouteController`, `ConvergenceBindings` (`AtlasEffortBinding`), `RouteService` (une constante), `AtlasJourneyReadingTest`.

Non touchés : écrans Claude, `TerrainRibbon2027`, permissions, clé, APK, `main`.

## Limites

- Hôte `hds-go16nxlonnpe`, 2026-10-27, pas un Galaxy. Moteur : 90 tests, 0 échec. Fantôme hors chemin 37 ms. Ruban 20 000 points : 741 ms puis 612 ms, 120 tronçons, même géométrie. `AtlasJourneyReadingTest` : 4 tests, 0 échec.
- `AtlasActivityJourneyTest` et le reste d'Android n'ont pas été exécutés : `ANDROID_HOME` est vide, et les workflows ne partent que sur `codex/beta-convergence-20261019`.
- Le ruban ne montre que cinq notes. Le panneau « Choix Atlas » garde les refus et la phrase de fin de recherche.
