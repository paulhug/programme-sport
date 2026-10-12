# Registre des anomalies ouvertes

12 octobre 2026. Une anomalie citée ici reste ouverte. Ce document n'en clôt aucune. « L'auteur annonce un correctif » n'est pas une clôture. Une clôture demande un verdict d'audit sur le SHA corrigé, dans `handoff/audit/validations/`.

## Produit et laboratoire

| ID | Gravité connue | Sujet | SHA où c'est encore le cas | Responsable | Preuve |
| --- | --- | --- | --- | --- | --- |
| SPORT-S-01 | bloquant pour l'adoption | Digest : le séparateur `§` (`U+00A7`) collisionne un id et un nom | ouvert sur le SHA audité `881530f`. L-ML-04 (`2e6cba8a`) annonce un encodage longueur-préfixe et 1 514 tests JVM. Non réaudité | Mistral Lab, puis Mistral Audit | fiche `handoff/mistral-lab/livrables/L-ML-04.md` |
| SPORT-S-02 | bloquant pour l'adoption | `ExerciseGoalSpec.load` 60 kg et 65 kg, même digest | même situation que SPORT-S-01 | Mistral Lab, puis Mistral Audit | même fiche |
| GEO-S-01 | réserve, pas close | Un `.lock` qui est un lien crée sa cible extérieure. L-GK-08 (`50c70cfc`) annonce un refus du lien, 2 tests JVM, même inode. Non réaudité. Ne pas retirer cette ligne | lab `0a588e9` pour le constat. Correctif déclaré non qualifié | Grok, puis Mistral Audit | fiche `handoff/grok/livrables/L-GK-08.md` |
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

## Écarts de revue esthétique

L-CL-08, SHA `cf031a07`, sur les rendus de L-CU-04. R10, R11 et R12 ne sont pas validés esthétiquement. Ce n'est pas un verdict d'audit technique et ce n'est pas Validé Android.

| ID | Gravité dite par Claude | Sujet | Responsable |
| --- | --- | --- | --- |
| RV-13 | bloquant | « Descendre » coupé. Correction proposée : `ActionPair` | Grok |
| RV-14 | bloquant | ellipse du composant `ListRow`. Correctif de kit annoncé en L-CL-07, non audité, non reporté | Claude pour le kit. Cursor seulement après qualification |
| RV-15 | mineur | guillemet fermant seul | Grok |
| RV-16 | mineur | loupe en tête d'un lieu | Grok |

## Réserves que Cursor ne transforme pas en correctif dans l'assemblage en cours

GEO-S-01 : ne pas remplacer le verrou par un fichier neuf à chaque appel. Le texte du 11 octobre 2026 le dit. SPORT-S-01 et SPORT-S-02 restent dans le moteur de Mistral Lab tant que ce moteur n'est pas corrigé là-bas.
