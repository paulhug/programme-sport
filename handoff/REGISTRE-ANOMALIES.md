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
| MA-08 | clos | Fixture lab reproductible. map-v2 15/15, route-export 12/12, route-safety 8/8 par l'audit | `de18852964b4a91d584811d20f1db32f64c089b1` | — | verdict L-ML-05. Aucun `.kt` nouveau. `3d87993` hors verdict |
| Localisation Outdoor | rouge en instrumentation | 0 position reçue. Rejeu avec service de premier plan | lab `0a588e9` | Grok | verdict L-GK-02 |
| MA4-02 | P3 | Mémoire multi-années et charge concurrente du journal non mesurées | lab `31be421` | recette, propriétaire | cycle 4 |
| MA4-04 | P2 | 10 tests instrumentés Outdoor compilés, non lancés. Tentative du 12 octobre : AVD `outdoor34-gapis`, image `google_apis` x86_64, GPU logiciel, sans instantané, arrêt vers 4 min. ADB sans appareil. `boot_completed` non lu. L'émulateur de cet hôte ne redémarre pas. Prochaine campagne : un hôte où `adb` est `device` et `sys.boot_completed` vaut 1, ou les sessions A à J sur Galaxy. Pas d'APK pour contourner | app `49fba882` | recette, hôte compatible ou appareil | `docs/cursor/PREUVE-PARCOURS-SPORT-20261012.md` |
| MA4-06 | P3 | Le cycle 4 n'avait pas retrouvé le texte de GEO-S-01 | résolu comme recherche. GEO-S-01 est clôturé au cycle 5 | — | `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` |
| MA-09-4 | P3 | Registre de contestation au libellé générique | ed `5df238e3` | Grok | verdict L-GK-05 |
| MA3, lab UI | hors qualification d'écran | Les écrans du SHA `2e6cba8` ne sont pas vérifiés en Compose | lab `2e6cba8` | Mistral Audit si une phrase les nomme | verdict L-ML-04, dépendance kit |
| SEC-O2 | décision ouverte | Purge sans trace, ou résurrection par un ancien export | produit Work | propriétaire | handoff Work |
| G46-MAP-01 | P0 physique | Parcours adaptés aux chemins de montagne, non clos sur Galaxy | recette 0.46.0 | Grok pour le moteur, recette pour la mesure | `KNOWN_ISSUES.md` |
| G46-MAP-02 | P0 physique | Écart de position apparent, non mesuré sur Galaxy | même | Grok / recette | `KNOWN_ISSUES.md` |
| G46-MAP-05 | ouvert | Blancs et cache GPU des tuiles | même | Grok / recette | `KNOWN_ISSUES.md` |
| HEALTH-01 | ouvert | Synthèses Santé encore plafonnées | même | Mistral Lab / Cursor selon le fichier | `KNOWN_ISSUES.md` |
| AI-01 | ouvert | Inférence Gemma réelle non prouvée. Protocole Galaxy écrit, non exécuté | `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md` sur la branche d'assemblage | propriétaire, sur le modèle déjà installé | `KNOWN_ISSUES.md` |
| cycle 8 · journal | relecture | Quatre tests journal : pas de filtre `editorial_shown` sur l'assemblage, assertions intactes, classes vertes. `DiagnosticsJourneyTest` échoue avant la comparaison | assemblage, cycle 8 | Mistral Audit pour la relecture du constat | `docs/cursor/MATRICE-CONVERGENCE-20261012.md` |
| P46-02 à P46-10 | retours bêta | Défilement, étapes, assistant, durées, `FLAG_SECURE`, lenteur Santé, fidélité, interactivité | `KNOWN_ISSUES.md` sur la branche Cursor | selon la ligne | ne pas les déclarer fermés |
| P46-01 | acquis partiel | Pincement Outdoor confirmé par le propriétaire sur Galaxy 0.46.0 | même | Cursor préserve l'acquis | couverture de tous les fonds non prouvée |
| RV-13 | levé esthétiquement | « Monter » et « Descendre » : Claude, fiche L-CL-10, sur les 40 captures de `49fba882`. Ni Validé Android ni Validé Galaxy | app `49fba882` | — | `handoff/claude/livrables/L-CL-10.md` |
| RV-14 | levé esthétiquement | `ListRow` de `2dbbe2a0` relu par Claude sur le même passage. CL-13 (`89524b4d`) est ensuite qualifié au cycle 9 et présent comme `ListRow` depuis `31d98f68` | app `7568295a` | — | même fiche, puis registre cycle 9 |
| Course · `easyPlan` ignore l'état | à signaler | `RunningPrograms.easyPlan` à `525746d` ne lit pas `ActivityState`. Une course continue `ABANDONED` (durée, RPE 1–6, séries vides, cibles vides) sert de base si on la lui passe. L'application l'écarte dans `Snapshot.input`. Un abandon guidé a des cibles et pas de RPE. Pas de second moteur | lab `525746d`, produit `7568295a` | Mistral Sport | `SportConsolidationTest.auditedEngineStillCountsAnAbandonedContinuousRunWhenItIsPassedDirectly` |
| RV-15 | levé esthétiquement | espaces insécables, même passage | app `49fba882` | — | même fiche |
| RV-16 | levé esthétiquement | `SportIcons.Routes`, même passage | app `49fba882` | — | même fiche |

## Réserves conservées dans l'assemblage

Le produit ne contient pas `StoreLock`. Le correctif qualifié reste sur le laboratoire. Les phrases de `screen.jsonl` qui ne sont pas les fiches MA-09 ne sont pas réattribuées. RV-13 à RV-16 sont levés esthétiquement par Claude sur le banc desktop. CL-13 est `ListRow` depuis `31d98f68`. L-ML-05 et L-GK-11 sont qualifiés et non copiés. L-GK-12 est la géométrie déjà portée. L-GK-13 est la chaîne de lieu. L-ML-07 à L-ML-10 sont dans l'application via `525746d` à `7568295a`. L-CL-09, L-CL-11 et L-GK-14/15/16 ne sont pas intégrés. `SportLoop` n'est pas appelé.
