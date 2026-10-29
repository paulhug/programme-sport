# Rapport avant/après — défauts A, B et C du validateur des protocoles C5 (PR #238)

> Généré par `tools/assistant-bench/corpus/chemin-c5-protocoles/reproduire_defauts.py`. « Avant » = validateur ET données de `613e3c25` ; « après » = validateur et données de cette branche. Chaque cas falsifie une copie temporaire ; aucune donnée du dépôt n'est modifiée par le script. Les valeurs fautives ci-dessous sont des falsifications de test.

## Comptes générés

- Registre : 37 entrées = 34 articles + 3 journaux de recherche (les 37 « sources » de la PR initiale comptaient aussi les 3 journaux ; les 34 « articles » n'en comptaient que les articles).
- Articles rattachés à au moins une fiche : 29 ; articles de contexte non rattachés à une fiche : 5 (`src:buchheit2014`, `src:cejudo2022`, `src:charlton2015`, `src:daanen2012`, `src:millet2025`).
- Fiches : 33 — ABSENCE_DE_PREUVE 5, PROPOSITION_NON_VERIFIEE 1, PROTOCOLE_ETUDIE 17, PROTOCOLE_REPRODUCTIBLE 10.
- Lacunes : 18 — 0 résolue, 8 réduites, 10 bloquantes ; résolutions déclarées : 0.
- Conclusions : `c5m-02` CANDIDAT_SUFFISAMMENT_DECRIT ; `c5m-05` ENCORE_INCOMPLET ; `c5m-08` CANDIDAT_SUFFISAMMENT_DECRIT.
- Ancres de quantités vérifiées : 66.
- Validateur actuel sur les données actuelles (avec `--reference 613e3c25`, empreintes exclues car ce rapport en fait partie ; elles sont vérifiées par `build_sha256sums.py --check` et par le validateur en ligne de commande) : 0 erreur(s).

## Reproduction des défauts et résultat après correction

| Cas | Défaut | Falsification | Avant (613e3c25) | Après | Conforme |
|---|---|---|---|---|---|
| A1 | A | nombre identique, unité différente : « 25 kg » alors que la citation porte « +25% » (pente) | acceptée (0 erreur) | E_UNQUOTED_NUMBER | oui |
| A2 | A | unité identique, source différente : TEM 4.3 % attribué à Lamberts 2011 (la valeur vient de Lamberts 2024) | acceptée (0 erreur) | E_QUANTITY_SOURCE_MISMATCH | oui |
| A2b | A | ancre déclarée sur Lamberts 2011 avec un extrait de Lamberts 2024 | acceptée (0 erreur) | E_ANCHOR_SOURCE, E_UNQUOTED_NUMBER | oui |
| A3 | A | quantité tirée d'une citation sur une autre grandeur : TEM 5.8 % (LnRMSSD, HRV) présenté comme HRR 60 s, ancre déclarée HRR | acceptée (0 erreur) | E_ANCHOR_OTHER_QUANTITY, E_UNQUOTED_NUMBER | oui |
| A3b | A | même falsification sans indicateur déclaré : la grandeur du texte (HRR) diffère de celle de la citation (HRV) | acceptée (0 erreur) | E_QUANTITY_OTHER_FAMILY | oui |
| A4 | A | nombre inventé dans les conditions du protocole : « 7 min » (l'ancien contrôle trouvait « 7 » dans « 0.97 ») | acceptée (0 erreur) | E_UNQUOTED_NUMBER | oui |
| A5 | A | témoin positif : valeur correcte (TEM 4.3 % de la HRR 60 s, Lamberts 2024) avec ancre vérifiable | acceptée (0 erreur) | acceptée (0 erreur) | oui |
| B1 | B | lacune bloquante sans décision Claude passée à résolue, tableau et total modifiés de façon cohérente, aucune source | acceptée (0 erreur) | E_GAP_PROMOTION_WITHOUT_PROOF, E_GAP_RESOLVED_NEEDS_ARBITRATION | oui |
| B2 | B | même falsification avec statutInitial lui aussi réécrit en résolue | acceptée (0 erreur) | E_GAP_BASELINE_ALTERED, E_GAP_PROMOTION_WITHOUT_PROOF, E_GAP_RESOLVED_NEEDS_ARBITRATION | oui |
| B3 | B | bloquante → réduite sans preuve (tableau et total cohérents) | acceptée (0 erreur) | E_GAP_PROMOTION_WITHOUT_PROOF | oui |
| B4 | B | « preuve » déjà connue lors du classement initial (Prather 2010) | acceptée (0 erreur) | E_GAP_PROOF_NOT_NEW, E_GAP_PROOF_OFF_QUESTION | oui |
| B5 | B | « preuve » hors sujet (Bosquet 2008, récupération cardiaque) | acceptée (0 erreur) | E_GAP_PROOF_OFF_QUESTION | oui |
| B6 | B | preuve recevable mais réponse à une autre question que la question initiale | acceptée (0 erreur) | E_GAP_QUESTION_MISMATCH | oui |
| B7 | B | preuve recevable mais arbitrage encore nécessaire, déclarée résolue | acceptée (0 erreur) | E_GAP_RESOLVED_NEEDS_ARBITRATION | oui |
| B8 | B | témoin positif : source synthétique nouvelle, citée, sur la grandeur visée, statut réduite | acceptée (0 erreur) | acceptée (0 erreur) | oui |
| C1 | C | texte ajouté à un résumé archivé, citation connue intacte | acceptée (0 erreur) | E_SHA_MISMATCH | oui |
| C2 | C | fichier de preuve listé supprimé | E_SRC_EVIDENCE_MISSING | E_ANCHOR_NOT_IN_EVIDENCE, E_REF_ABSTRACT_MISSING, E_SHA_LISTED_MISSING, E_SRC_EVIDENCE_MISSING, E_UNQUOTED_NUMBER | oui |
| C3 | C | fichier de preuve ajouté sans empreinte | acceptée (0 erreur) | E_SHA_UNLISTED | oui |
| C4 | C | LSCT : citation HRR60 remplacée par la phrase LnRMSSD (ICC de la HRV) | acceptée (0 erreur) | E_REPRO_RELIABILITY_OTHER_QUANTITY | oui |
| C5 | C | LSCT : seul le fragment « (ICC = 0.97, TEM% = 5.8%) » de la HRV est cité | acceptée (0 erreur) | E_REPRO_RELIABILITY_OTHER_QUANTITY | oui |
| C6 | C | fiche reproductible ne gardant qu'un ICC de validité concurrente (Nussbaumer 2010) | acceptée (0 erreur) | E_REPRO_NO_RELIABILITY_QUOTE | oui |
| C7 | C | témoin positif : LSCT avec la citation HRR60 ET la phrase HRV de la même étude | acceptée (0 erreur) | acceptée (0 erreur) | oui |

18 falsification(s) sur 19 étaient acceptées par l'ancien validateur ; 19 sur 19 sont refusées après correction ; 3 témoin(s) positif(s) sur 3 passent.

## Données réelles de 613e3c25 face au validateur strict

Ancien validateur sur ses données : 0 erreur(s). Nouveau validateur sur ces mêmes données (hors empreintes) : 223 erreur(s), par code :

- `E_GAP_CRITERE` : 18
- `E_GAP_INITIAL` : 18
- `E_GAP_NATURE` : 18
- `E_GAP_SOURCES_INITIALES` : 18
- `E_INLINE_QUOTE_NOT_IN_EVIDENCE` : 6
- `E_REPRO_NO_TARGET` : 10
- `E_UNQUOTED_NUMBER` : 135

## Cas réels attrapés par le validateur strict et traitement

Aucune valeur scientifique n'a été modifiée, affaiblie ou convertie en dose. Chaque correction relie une quantité à l'extrait exact qui la justifie, ou corrige une formulation qui n'était pas littérale.

1. **Daanen 2012, « 13 études »** : nombre dérivé (somme 5 + 8), absent littéralement du résumé. Remplacé par « 5 études transversales et 8 études longitudinales, selon le résumé », avec deux ancres (`Five cross-sectional studies`, `8 studies investigating changes over time`).
2. **Cejudo 2015, « 25 hommes, 25 femmes »** : répartition présente dans le texte intégral PMC4675198 déjà consulté le 2026-10-29, mais hors des fenêtres archivées. La fenêtre `A convenience sample of 25 male …` a été ajoutée à `extraits/PMC4675198.txt` (aucune nouvelle recherche) ; ancres ajoutées.
3. **Le Meur 2017, « 20 annoncés, 8 + 13 listés »** : nombres sans unité. Reformulé « 20 sujets annoncés, 8 + 13 sujets listés », ancré sur les trois effectifs ; l'incohérence du résumé reste signalée telle quelle.
4. **Guillemets « » non littéraux** (« pure », « plus rapide = mieux », « amplitude passive mesurée par examinateur », « assis droit, sans parler ») : ces guillemets présentaient comme citation une formulation qui n'est pas dans la preuve. Les trois premiers sont reformulés sans guillemets ; pour le LSCT, la consigne est désormais citée littéralement : « stop pedalling, sit upright, and not speak » (Lamberts 2024).
5. **Nussbaumer 2010** : l'ICC 0.94 est un coefficient de **validité concurrente**, pas une reproductibilité ; il n'est plus compté comme fiabilité. La fiche reste PROTOCOLE_REPRODUCTIBLE grâce à la citation test-retest (énoncé global, portée déclarée `hip abduction`, l'adduction étant explicitement exclue par la source).
6. **Sarac 2022** : la fiabilité citée est globale (« for all measured hip movements »). La citation des méthodes (`Two physiotherapists performed active hip flexion, abduction, …`) a été ajoutée pour établir que l'abduction active fait partie des mouvements mesurés (portée déclarée).
7. **LSCT (Lamberts 2024)** : la citation `which was similar to HRR 60 s (ICC = 0.97, TEM% = 4.3%)` est rattachée à la HRR et **conservée** ; la même étude examine aussi la HRV (LnRMSSD), ce qui ne rétrograde pas la preuve HRR. Une citation de la seule HRV serait refusée (cas C4 et C5).
8. **Effectifs, âges, plans d'étude** : 66 ancres vers les résumés et extraits archivés ; les effectifs sont appariés par valeur, unité « effectif » et sexe quand le texte le précise (aucun sexe n'est déduit d'un nom épicène).
9. **Outil** : la détection de la fréquence cardiaque ignorait « Fréquence cardiaque » en début de phrase (correction du motif ; fiche STRT, grandeur visée HR).

## Limites qui demeurent

- Résumés seulement pour la plupart des articles : conditions de mesure non lues quand le texte intégral n'était pas disponible.
- Le contrôle de grandeur est lexical : il rattache une statistique à la grandeur nommée le plus près avant elle dans la phrase de la preuve ; il ne comprend pas le sens d'une phrase. Les sous-groupes d'un même effectif (patients/témoins) ne sont distingués que par la valeur et le sexe.
- Le critère de résolution d'une lacune vérifie la nouveauté, la littéralité et la grandeur de la preuve ; la pertinence fine (ex. inter-examinateurs plutôt qu'intra) reste à juger par Claude.
- Fiabilité absente ou inconnue pour l'amplitude active, l'auto-mesure, les tests de terrain en montée, les femmes (HRR) et les modalités autres que course et vélo.
- Décisions laissées à Claude : C5P-D-01 à C5P-D-04 et CL-05 ; aucune n'est prise ici.

