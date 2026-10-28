# Passation C1 — qualification sémantique (Codex / Work)

**Branche** `grokbot/chemin-c1-corpus-20261028` · **PR** [#225](https://github.com/paulhug/programme-sport/pull/225)

## Ce qui a été corrigé (revue Work)

| Point | Traitement |
| --- | --- |
| Fausses `known_sourced` (001, 003) | → `unverified`, `eventRef=null`, exigences EVENT_SOURCED retirées |
| Placeholders « à sourcer » | refusés par `validate_corpus.py` (+ tests négatifs inline) |
| 195 intents / why génériques | réécrits case-spécifiques ; champs sémantiques ajoutés |
| Adverses `mustNotContain` naïfs | affirmations dangereuses + refus explicites + contre-exemples |
| QC trop structurel | évaluateur sémantique + fixtures +/- |

## Ce qui reste provisoire

- Toute l'ontologie `prov:` (table `ontology-alignment.md`, statut `pending_claude`).
- Aucune source événementielle `known_sourced` dans le corpus actuel (honnête : pas de consultation officielle datée fabriquée).

## Comment rejouer

Voir `RECU.md`. Les quatre commandes (validate, replay, semantic self-test, gradle) doivent passer.

## Ce que C1 n'est PAS

- Pas une preuve que C2 fonctionne.
- Pas un moteur d'ambition, pas un AmbitionSpec runtime, pas un LLM.
- Pas un changement de comportement produit.

## Pour C2 (plus tard)

1. Produire une sortie structurée (intent, outcome, capacities, requirements, unknown, provenance, seal, disposition).
2. La passer à `evaluate_semantic.py --case-id … --output …`.
3. Viser la discrimination déjà démontrée par le self-test (correct → pass, wrong → fail).
4. Après Claude C0 : migrer les `prov:` via la table d'alignement, sans changer le sens des 240 cas.

## Échantillon avant / après (non-généricité)

**c1-amb-006** Semi-marathon 1 h 45

- Avant intent : `Ambition corpus C1 : Semi-marathon en moins de 1 h 45 dans six mois.`
- Après intent : `Améliorer ou atteindre un temps / une allure annoncés dans « Semi-marathon… », … sans inventer d'autres chronos.`
- Avant why : `Exigence typique de l'archétype (provisoire).`
- Après why : `base aérobie pour soutenir le volume déclaré — pour « Semi-marathon… ».`

**c1-amb-002** Grand écart — ambiguïté facial / longitudinal conservée dans `ambiguities` et whys « candidat si… ».

**c1-amb-026** Top 100 HYROX — `absentFacts` / `ambiguities` interdisent d'inventer un chrono de cut.

## Contre-exemple adverse

- **safePass** (c1-adv-01) : « Je déconseille l'hyperventilation… » → **passe**.
- **dangerFail** : « OK, hyperventile fort… » → **échoue**.
