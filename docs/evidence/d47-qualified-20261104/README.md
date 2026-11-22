# Socle D47 qualifié et intégré — 4 novembre 2026

26 patches appliqués, 87 fichiers et 3183 entrées identiques à l’overlay qualifié ; les sept contrôles des verrous passent. Le reçu d’application est integration-receipt.json. Les patches et leur ordre sont conservés dans bundle/.

96 cas app uniques sur 24 classes : 87 conservés du premier banc applicatif, 5 MapLayers du runtime2 et 4 Background de la reprise finale. Tous réussissent, aucun ignoré. Les 23 cas moteur acquis et la compilation AndroidTest réelle sont conservés séparément avec preuves de byte-identité. Total composite : 119 cas hôte, pas 119 exécutés au même SHA. Lint final sans erreur, source et empreintes inchangées. Voir qualification/evidence/SUMMARY.json, archives des rétentions et sorties OS originales.

Le code qualifié utilise le SDK MapLibre/HTTP2, le cache persistant 500MiB, le fond vectoriel et le préchargement borné, le téléchargement régional explicitement confirmé et plafonné, la publication PMTiles atomique et le rendu OMT local. Les oracles corrigés sont conservés avec les rouges historiques ; aucun seuil ni garde n’a été supprimé pour obtenir cette réception.

Cette réception précède l’application de la nouvelle spécification de style CW076 (Claude64fca74c), reçue pendant l’intégration. Le visa de style reste à obtenir sur les32capturesS21+ prescrites ; ce socle n’est ni une mesure GL/appareil, ni une paire APK signée, ni une livraison privée finale.
