# Continuité Five : admission du namespace privé

- Base : `169c8ca9452bbe0e8ec80eb5662827cca408484a` ; défaut natif source12 `7450307f`, commentaire #285 `6607469730`, consolidé `6607546825`.
- Refus réel avant vault, mutation et READY : comparaison chemin absolu/canonique ; aucun force-stop ni reader qualifié.
- L'origine exacte des deux chemins Java sur S21+ n'est pas connue. Le cas parent lexical non canonique reproduit le refus sur l'hôte.
- La fixture construit désormais son enfant depuis le parent canonique fourni par Context. L'enfant doit rester canonique, directement sous ce parent, non symbolique et absent ou répertoire.
- Les refus portent les chemins absolu/canonique du namespace synthétique ; aucune lecture de journal ni clé pour ce diagnostic.
- Contrôle renouvelé avant lectures, écritures et suppression du checkpoint ; seuls les trois fichiers attendus, réguliers sans suivre les liens et canoniques, sont admis. Aucun changement des gardes source, UID, sélection, hors ligne, propriété ou authentification.
- Kotlin 2.4.20 / JVM 21 : 24 cas sélectionnés, 20 PASS, 0 FAILED, 4 SKIP (création de symlinks interdite par cet hôte Windows). Les quatre cas restent exécutables sur un hôte autorisant les liens.
- La contre-épreuve réelle couvre le parent lexical, le refus de traversée, les parents absents et les fichiers à la place d'un répertoire, sans écriture d'admission.
- Compilation ciblée du test Android réel et du helper : PASS, dépendances Android compilées de source11 réutilisées, aucun appareil exécuté.
- Logs bruts `.txt`, résultats hôtes et empreintes des sources ci-joints. Commandes locales : `mandate-continuity-evidence/qualify.ps1`, puis `-Native`.
- Prochaine action banc : nouvelle paire D20, run neuf writer/reader via le pilote existant, sans nouvel effacement ; conserver tout refus descriptif. Aucune prétention de mort/reprise PASS.
- AppModel 1/1 et Five 8/8 source12 restent acquis séparément ; pas de rejeu général requis par ce correctif du harnais.
