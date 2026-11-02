# Qualification du correctif technique de packaging

Source de code qualifiée : `b8b8aebe8e375321500a5a165c81737864645c47`, base `0dea7886f`.

- 20 déplacements de ressources à octets/blobs Git identiques ; aucun texte, croquis ou golden réenregistré.
- Deux contre-épreuves Python vertes : conservation SHA-256/blobs, puis acceptation du contrat de ressources et refus du retour de ressources hors admissions par le checker inchangé. Le ZIP de ces contre-épreuves est synthétique et ne qualifie aucun APK.
- Assemblage réel Debug + instrumentation et `:exercise-visual-2027:processTestResources` : succès strict hors ligne, un worker, SDK Samsung officiel 1.1.0 ; 135 tâches, 19 exécutées, durée 2 min 19 s. Clé Android Debug préexistante réutilisée, aucune nouvelle clé.
- Le checker original `tools/check_samsung_recipe_apk.py` passe sur l’APK réel : classes DEX Samsung et transport, MapLibre arm64 et ressources exactes. Rapport détaillé : `APK-CHECK.json`.
- Les 20 fichiers archivés restent accessibles à l’octet près dans `exercise-visual-2027/build/resources/test` pour les fixtures historiques ; aucun n’est dans les ressources de production.

Les 191 fiches essentielles, l’index, les onze guides admis et leurs registres d’admission sont inchangés. Le pack existant compte 203 exercices ; les quatre ajouts C5 exigent une réception pédagogique distincte (relais `C5-PEDAGOGY-COVERAGE-20261102.md`).

Cette qualification de packaging ne prouve ni signature Samsung autorisée, ni lecture Samsung, ni fluidité ou rendu Galaxy. Aucun APK propriétaire, Preview, Release ou fusion main n’est publié. Les essais natifs en cours et leur test non qualifié restent hors de ce lot.
