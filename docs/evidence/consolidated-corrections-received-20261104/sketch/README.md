# SketchCard — affinité explicite de la publication

Base8f6d13628da50a0b129f45f19571873b9b79cd1a.
Patch `sketch-main-publication.patch`, SHA256 `b789184eb7bf400c34de27a7ddfef99f364fca17249a6e1c1f8cfb137c45acdf`.
Un seul hunk dans ExerciseDetails.kt, producteur spec de SketchCard.

La publication précédente était syntaxiquement après withContext(Default), donc pas directement dans le bloc de calcul. Elle revenait toutefois au contexte hérité de produceState, sans affinité AndroidMain explicite. Le défaut réel Guide de cette famille montre que le contexte hôte peut reprendre sur un worker ; la protection retenue est la même qu’au Guide et au Coach.

L’enveloppe withContext(Main.immediate) possède la publication. La lecture/build de la spec reste exactement dans withContext(Default). Les clés exerciseId/figure2027, valeurs initiales/null, paramètres, thème, caches et calculs de dessin sont intacts. Aucun launch indépendant, aucune interception ou suppression d’annulation. Aucun changement de donnée ni de présentation voulu.

Régressions existantes :classe SketchFigure2027JourneyTest (3cas) :
- theSheetShowsThe2027FigureAndKeepsItsSteps : chemin authored et commandes de phases.
- anAdmittedLegacyExerciseKeepsItsOriginalDrawing : branche legacy.
- theFirstLotIsTheReviewedOneAndEveryFigureRenders : calcul/rendu/cache des figures.

Ces tests nécessitent Robolectric et le rendu natif ; ils n’ont pas été exécutés ici. Application à blanc réussie seulement. Aucun Gradle, modification centrale ou worktree complet. Les preuves RegionalMapCLI10PASS et CloudReceptionCLI13PASS restent inchangées dans leurs dossiers respectifs.
