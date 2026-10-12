# Registre des anomalies ouvertes

12 octobre 2026. Une clôture demande un verdict d'audit sur le SHA corrigé, dans `handoff/audit/validations/`. Le cycle 5 a écrit ces verdicts : les clôtures sont dans la section suivante. Le reste reste ouvert.

## Clôtures du cycle 5

Verdicts dans `handoff/audit/validations/`, 13 octobre 2026 au calendrier des fiches, lus le 12 octobre 2026. Ces lignes sortent du tableau ouvert. L'ancien texte reste dans l'historique git.

| ID | Clôture | SHA nommé | Ce qui reste |
| --- | --- | --- | --- |
| SPORT-S-01 | oui | `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` | l'empreinte est dans l'application à `86ca4400`. Le reste du moteur non. MA-08 n'est pas clos par `de188529` |
| SPORT-S-02 | oui | même SHA | même limite |
| GEO-S-01 | oui | `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` | `StoreLock` absent du produit. Le texte du 11 octobre reste une archive |
| MA4-01 | oui | `50c70cfc` (MapStyleTest 4/4) | — |
| MA4-03 | oui | `bb26a071` | — |
| MA-09 points 1 à 3 | oui | `5df238e3dae1212c1a82f6513faa7bad6c990864` | MA-09-4 ouvert. Corpus non recopié |

## Produit et laboratoire

| ID | Gravité connue | Sujet | SHA où c'est encore le cas | Responsable | Preuve |
| --- | --- | --- | --- | --- | --- |
| MA-08 | P2, condition de fusion lab | Les bancs map-v2 du lab cherchent `connectors/src/test/resources/run52-public-trek` | `de188529` ajoute la fixture dans le dépôt lab. Ce SHA n'est pas audité. La preuve Cursor reste le cycle 5 sur `2e6cba8` avec la fixture du produit (39/39) | Mistral Audit s'il nomme `de188529`. Pas de push Cursor sur la branche Mistral | verdict L-ML-04 ; `de188529` ne clôt pas |
| Localisation Outdoor | rouge en instrumentation | 0 position reçue. Rejeu avec service de premier plan | lab `0a588e9` | Grok | verdict L-GK-02 |
| MA4-02 | P3 | Mémoire multi-années et charge concurrente du journal non mesurées | lab `31be421` | recette, propriétaire | cycle 4 |
| MA4-04 | P2 | 10 tests instrumentés Outdoor. Tentative bornée du 12 octobre : AVD `outdoor34-gapis`, image `google_apis` x86_64, GPU logiciel, sans instantané, 240 s. ADB sans appareil. `boot_completed` non lu. Les essais répétés sur cet hôte s'arrêtent | app `49fba882` | un hôte où ADB est `device` et `sys.boot_completed` vaut 1 | journal `/tmp` non versionné ; preuve Cursor |
| MA4-06 | P3 | Le cycle 4 n'avait pas retrouvé le texte de GEO-S-01 | résolu comme recherche. GEO-S-01 est clôturé au cycle 5 | — | `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` |
| MA-09-4 | P3 | Registre de contestation au libellé générique | ed `5df238e3` | Grok | verdict L-GK-05 |
| MA3, lab UI | hors qualification d'écran | Les écrans du SHA `2e6cba8` ne sont pas vérifiés en Compose | lab `2e6cba8` | Mistral Audit si une phrase les nomme | verdict L-ML-04, dépendance kit |
| SEC-O2 | décision ouverte | Purge sans trace, ou résurrection par un ancien export | produit Work | propriétaire | handoff Work |
| G46-MAP-01 | P0 physique | Parcours adaptés aux chemins de montagne, non clos sur Galaxy | recette 0.46.0 | Grok pour le moteur, recette pour la mesure | `KNOWN_ISSUES.md` |
| G46-MAP-02 | P0 physique | Écart de position apparent, non mesuré sur Galaxy | même | Grok / recette | `KNOWN_ISSUES.md` |
| G46-MAP-05 | ouvert | Blancs et cache GPU des tuiles | même | Grok / recette | `KNOWN_ISSUES.md` |
| HEALTH-01 | ouvert | Synthèses Santé encore plafonnées | même | Mistral Lab / Cursor selon le fichier | `KNOWN_ISSUES.md` |
| AI-01 | ouvert | Inférence Gemma réelle non prouvée | voir le registre des demandes | propriétaire du modèle, puis Cursor pour le raccord | `KNOWN_ISSUES.md`, handoff Work |
| P46-02 à P46-10 | retours bêta | Défilement, étapes, assistant, durées, `FLAG_SECURE`, lenteur Santé, fidélité, interactivité | `KNOWN_ISSUES.md` sur la branche Cursor | selon la ligne | ne pas les déclarer fermés |
| P46-01 | acquis partiel | Pincement Outdoor confirmé par le propriétaire sur Galaxy 0.46.0 | même | Cursor préserve l'acquis | couverture de tous les fonds non prouvée |
| RV-13 | bloquant esthétique, correctif technique reporté | « Descendre » : `ActionPair` dans l'application à `49fba882`. Hauteur mesurée par Robolectric, verte. Validation esthétique du passage 3 encore à Claude | app `49fba882` | Claude | `REVUE-PASSAGE3-R10-R12.md` |
| RV-14 | bloquant esthétique, correctif technique reporté | `ListRow` sans ellipse à `49fba882`. `DesignSystemJourneyTest` 1/1. Les lignes 360 dp × 200 % passent à la ligne. Claude juge | app `49fba882` | Claude | même revue |
| RV-15 | mineur, correctif technique reporté | espaces insécables dans les guillemets, à `49fba882` | app `49fba882` | Claude | même revue |
| RV-16 | mineur, correctif technique reporté | `SportIcons.Routes` à `49fba882` | app `49fba882` | Claude | même revue |
## Réserves conservées dans l'assemblage

Le produit ne contient pas `StoreLock`. Le correctif qualifié reste sur le laboratoire. Les phrases de `screen.jsonl` qui ne sont pas les fiches MA-09 ne sont pas réattribuées. RV-13 à RV-16 sont dans l'application au sens technique. Ils ne sont pas clos esthétiquement. L-ML-05, L-ML-06 et L-GK-11 sont des fiches, pas des intégrations.
