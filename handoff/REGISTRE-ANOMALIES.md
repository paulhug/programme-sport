# Registre des anomalies ouvertes

12 octobre 2026. Une anomalie citée ici reste ouverte. Ce document n'en clôt aucune. « L'auteur annonce un correctif » n'est pas une clôture. Une clôture demande un verdict d'audit sur le SHA corrigé, dans `handoff/audit/validations/`.

## Produit et laboratoire

| ID | Gravité connue | Sujet | SHA où c'est encore le cas | Responsable | Preuve |
| --- | --- | --- | --- | --- | --- |
| SPORT-S-01 | bloquant pour l'adoption | Digest : le séparateur `§` (`U+00A7`) collisionne un id et un nom | lab `881530f`, encore cité dans le durcissement audité | Mistral Lab | `docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md`, `docs/cursor/ASSEMBLAGE-2027.md` sur la branche Cursor |
| SPORT-S-02 | bloquant pour l'adoption | `ExerciseGoalSpec.load` 60 kg et 65 kg, même digest | même source | Mistral Lab | même preuve |
| GEO-S-01 | réserve, pas un trou à « réparer » en remplaçant le verrou | Un `.lock` qui est un lien crée sa cible extérieure via `RandomAccessFile`. Même inode requis. Pas une fuite de donnée personnelle | lab `0a588e9` ; texte sur la branche Cursor, absent de `main` | Grok pour le moteur. Cursor ne le retire pas du registre | `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` |
| MA4-06 | P3 | L'audit cycle 4 n'a pas retrouvé le texte de GEO-S-01 | registre, 12 octobre 2026 | Cursor l'a localisé au chemin ci-dessus. L'anomalie GEO-S-01, elle, reste ouverte | cycle 4, `409077c7` |
| Localisation Outdoor | rouge en instrumentation | 0 position reçue sur la campagne citée par l'assemblage | lab `0a588e9` | Grok | `docs/cursor/ASSEMBLAGE-2027.md` |
| MA4-01 | P2 | `MapStyleTest` non déterministe (1/263) | audité à lab `31be421` | Grok | cycle 4. Le commit `bb26a071` annonce un test déterministe. Non réaudité, donc l'anomalie n'est pas close |
| MA4-02 | P3 | Mémoire multi-années et charge concurrente du journal non mesurées | lab `31be421` | recette, propriétaire | cycle 4 |
| MA4-04 | P2 | 10 tests instrumentés Outdoor compilés, non lancés | app `c25aff04`, toujours vrai après `b51a5998` | Cursor | émulateur hors ligne le 12 octobre 2026 |
| MA4-05 | P2 à l'audit | Rendus 360 dp × 200 % et sombre absents au moment de l'audit | `c25aff04` | Claude pour la revue. Les PNG sont sur la branche Cursor depuis `b51a5998` | `docs/cursor/revue-outdoor-r10-r12/` |
| MA-09 | P2/P3 | Jaws/Hooper, The Wire, chemins `/tmp`, contestations | audité à ed `395d849` | Grok | cycle 4. Le commit `5df238e3` annonce un delta. Non réaudité |
| MA3, lab UI | P1 à l'audit | Compilation et 30 échecs au SHA audité | lab `325a322` | Mistral Lab a publié `1dcf7cdc` ensuite | cycle 3. Le nouveau SHA n'est pas qualifié |
| SEC-O2 | décision ouverte | Purge sans trace, ou résurrection par un ancien export | produit Work | propriétaire | handoff Work |
| G46-MAP-01 | P0 physique | Parcours adaptés aux chemins de montagne, non clos sur Galaxy | recette 0.46.0 | Grok pour le moteur, recette pour la mesure | `KNOWN_ISSUES.md` |
| G46-MAP-02 | P0 physique | Écart de position apparent, non mesuré sur Galaxy | même | Grok / recette | `KNOWN_ISSUES.md` |
| G46-MAP-05 | ouvert | Blancs et cache GPU des tuiles | même | Grok / recette | `KNOWN_ISSUES.md` |
| HEALTH-01 | ouvert | Synthèses Santé encore plafonnées | même | Mistral Lab / Cursor selon le fichier | `KNOWN_ISSUES.md` |
| AI-01 | ouvert | Inférence Gemma réelle non prouvée | voir le registre des demandes | propriétaire du modèle, puis Cursor pour le raccord | `KNOWN_ISSUES.md`, handoff Work |
| P46-02 à P46-10 | retours bêta | Défilement, étapes, assistant, durées, `FLAG_SECURE`, lenteur Santé, fidélité, interactivité | `KNOWN_ISSUES.md` sur la branche Cursor (hérité de Work) | selon la ligne | ne pas les déclarer fermés |
| P46-01 | acquis partiel | Pincement Outdoor confirmé par le propriétaire sur Galaxy 0.46.0 | même | Cursor préserve l'acquis | couverture de tous les fonds non prouvée |

## Écarts de revue, pas encore tranchés

Sur les rendus R10–R12 assemblés (`b51a5998`) : le mot « Descendre » se coupe à 360 dp × 200 %, et des sous-titres de lieux finissent par « … ». Claude n'a pas encore rendu de décision sur ces captures. Ce ne sont pas des anomalies closes.

## Réserves que Cursor ne transforme pas en correctif dans l'assemblage en cours

GEO-S-01 : ne pas remplacer le verrou par un fichier neuf à chaque appel. Le texte du 11 octobre 2026 le dit. SPORT-S-01 et SPORT-S-02 restent dans le moteur de Mistral Lab tant que ce moteur n'est pas corrigé là-bas.
