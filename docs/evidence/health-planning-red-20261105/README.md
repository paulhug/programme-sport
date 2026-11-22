# Contre-épreuve Health / Planning — RED original

Source `8d3d5b98bff9e708934f78e60b6f0fe96bce0834`, arbre `1fa27cbeee460cebd758a43a7688a480901f11a2` : tests ajoutés seuls, production originale.

Sortie OS réelle 1, clôture 2026-11-05T01:59:13 UTC : **5 cas frais, 3 FAIL / 2 PASS / 0 ERROR / 0 SKIP**. `expectedRedPatternConfirmed=true` confirme seulement les identités et assertions causales attendues ; **gatePassed=false** reste intact.

Deux refus de cache Santé sur index dérivé et une fermeture du nouveau brouillon Planning échouent ; les deux contrôles Santé réussissent. Originaux JSON, XML, observer, logs, invocation, sources et empreintes des helpers sont archivés byte-exacts. L'observer original et ses verdicts négatifs sont conservés ; aucun ancien rapport Lint n'est importé : `NOT_SELECTED`, `inheritedReportIgnored=true`.

Archive de fichiers réguliers triés, membres et empreintes vérifiés après écriture. Aucune exécution GREEN dans ce reçu, aucune somme composite, aucun contrôle appareil/GL ou visa privé déduit. Les chemins d'origine du manifeste documentent la provenance ; l'archive permet la reprise sans ces chemins.
