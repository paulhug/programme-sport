# C5 — Recherche ciblée de protocoles (P1 abduction, P2 montée, P3 récupération cardiaque)

Recherche documentaire du 2026-10-29, empilée sur #236 (`grokbot/chemin-c5-preuves-20261029`, HEAD `64fc1b4b`). **Aucun fichier de #236 ni de #237 n'est modifié.** Les fiches restent des propositions : elles ne sont pas inscrites dans `docs/chemin/c5/preuves/MATRIX.json` ni dans `protocol-bindings.json`.

## Garde-fous
- Aucune méthode d'exécution prescriptive, aucun seuil de progression, aucune cible de charge, d'allure, d'angle ou de durée.
- Les nombres n'apparaissent que dans des citations littérales localisées (source + emplacement) ou, hors citation, avec une ancre `quantitesCitees` qui relie la quantité (valeur, unité, statistique) à l'extrait exact de la source qui la justifie ; ils décrivent des conditions d'étude ou une erreur de mesure. Le validateur vérifie que chaque citation figure mot pour mot dans la preuve brute archivée, que la quantité affichée a la même unité et la même statistique que dans l'extrait, qu'elle se rapporte à la même grandeur (ex. HRR et non HRV) et à la source nommée. Ce contrôle n'autorise aucune conversion en dose.
- Aucun indicateur physiologique n'est transformé en diagnostic, score de santé ou règle médicale.
- Aucune facette officielle n'est créée ; pour la montée, aucune facette n'est même proposée (CL-05).
- Aucune décision de Claude n'est tranchée ; les décisions nouvelles sont numérotées C5P-D-01 à C5P-D-04.

## Fichiers
| Fichier | Rôle |
|---|---|
| `sources.json` | Registre propre des sources (37 entrées = 34 articles + 3 journaux de recherche ; 29 articles sont rattachés à au moins une fiche, 5 sont de contexte ou non retenus), avec PMID/DOI/URL, date de vérification, mode de consultation et preuves brutes. |
| `protocols.json` | 33 fiches de protocoles : sources, date, statut, nature d'étude, population, grandeur, unité, équipement, conditions, fiabilité citée, limites, inconnues, prérequis avant usage. |
| `gaps.json` / `GAP-MATRIX.md` | Matrice des lacunes (résolue / réduite / bloquante), statut initial figé, nature, critère de résolution vérifiable, et conclusions par capacité. |
| `RAPPORT-AVANT-APRES.md` | Reproduction des défauts A, B, C sur le validateur de `613e3c25` et résultat après correction (généré). |
| `DOSSIER-HANCHE-ABDUCTION.md` | P1, ligne `c5m-02`. |
| `DOSSIER-MONTEE-DENIVELE.md` | P2, ligne `c5m-05`. |
| `DOSSIER-RECUPERATION-CARDIAQUE.md` | P3, ligne `c5m-08`. |

Preuves brutes : `docs/evidence/chemin-c5-protocoles-20261029/` (résumés PubMed, extraits de textes intégraux PMC, journal des recherches, empreintes SHA-256).

## Statuts autorisés
- `PROTOCOLE_REPRODUCTIBLE` : protocole décrit avec une reproductibilité publiée (ICC, SEM, TEM, MDC ou CV) dans la population indiquée.
- `PROTOCOLE_ETUDIE` : protocole décrit et étudié (validité, comparaison, description), sans reproductibilité publiée dans les sources ouvertes.
- `PROPOSITION_NON_VERIFIEE` : test existant mais déclaré non validé, ou mode opératoire non retrouvé.
- `ABSENCE_DE_PREUVE` : aucune source pertinente trouvée (journal de recherche cité).

## Conclusions
| Ligne | Capacité | Conclusion |
|---|---|---|
| `c5m-02` | `mechanics.hip_mobility` (axis=abduction) | Candidat suffisamment décrit pour revue future, **restreint à l'amplitude passive mesurée par examinateur** ; tolérance et performance de grand écart facial : preuve insuffisante. |
| `c5m-05` | `terrain.ascent` | Encore incomplet. |
| `c5m-08` | `energy.cardiac_recovery` | Candidat suffisamment décrit pour revue future, **restreint au vélo (LSCT)** ; autres modalités incomplètes ; aucune règle d'interprétation. |

## Validation
```
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/validate_protocoles.py --base 64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3 --reference 613e3c25a8381641bd2d6b1ab91173dfb33c83cf
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/test_validate_protocoles.py
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/reproduire_defauts.py --check
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/build_sha256sums.py --check
```
- `--base` vérifie que le diff ne touche que les trois dossiers de cette recherche.
- `--reference` compare `gaps.json` à un commit git : un statut de lacune ne peut progresser que si `resolution` apporte une preuve nouvelle, littérale, sur la grandeur visée et répondant à la question initiale ; « résolue » exige en plus l'absence d'arbitrage restant et de décision de Claude en attente.
- Le validateur contrôle aussi l'intégrité : chaque fichier listé dans `SHA256SUMS` doit exister et correspondre à son empreinte, et tout fichier des dossiers de preuves et de documentation doit y figurer. Il vérifie que chaque notice archivée contient le PMID, le DOI et le titre déclarés.
- `SHA256SUMS` se régénère en dernier : `python3 tools/assistant-bench/corpus/chemin-c5-protocoles/build_sha256sums.py`.
