# Méthode — Apnée statique à sec encadrée

| Champ | Valeur |
| --- | --- |
| id | `method:static_dry_apnea_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `composition_respiration.static_dry_apnea`, `composition_respiration.breath_control` |
| ids historiques #227 | `prov:static_dry_apnea`, `prov:breath_control` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | SECURITE |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |
| humanSafetyCeilingHint | ACCOMPAGNE — plafond humain de sécurité proposé, jamais un sceau technique calculé |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter une pratique d'apnée **sèche**, **encadrée**, sans hyperventilation, jamais seul et jamais seul dans l'eau. La sécurité prime sur la performance.

## Références (statut au 2026-10-29)

1. **Pernett F, Bergenhed P, Holmström P et al.** (2023). *Effects of hyperventilation on oxygenation, apnea breaking points, diving response, and spleen contraction during serial static apneas*. Eur J Appl Physiol 123(8):1809-1824. doi:10.1007/s00421-023-05202-7 · PMID [37060440](https://pubmed.ncbi.nlm.nih.gov/37060440/) · [PMC10363065](https://pmc.ncbi.nlm.nih.gov/articles/PMC10363065/) — **ERREUR → VERIFIED après correction** (consulté le 2026-10-29 10:35–10:36 Europe/Paris ; NCBI esummary+efetch, Europe PMC fullTextXML).
   - Population / méthode : 18 volontaires novices — Étude expérimentale croisée (apnées en série avec immersion faciale froide).
   - Démontre : 15 s d'hyperventilation allongent l'apnée (≈133 vs 111 s), retardent les mouvements respiratoires involontaires et approfondissent la désaturation (nadir jusqu'à 86,7 %), ce qui peut augmenter le risque de syncope.
   - Ne permet pas de conclure : Un protocole sûr d'apnée sèche ; Une durée d'apnée acceptable ; Des résultats pour apnéistes entraînés.
   - **Correction** : avant « Andersson et al. » → après « Pernett F, Bergenhed P, Holmström P, Mulder E, Schagatay E. Eur J Appl Physiol 2023;123(8):1809-1824 » (source : PubMed esummary PMID 37060440 + texte intégral PMC10363065).
2. **Valdivia-Valdivia JM, Räisänen-Sokolowski A, Lindholm P** (2021). *Prolonged syncope with multifactorial pulmonary oedema related to dry apnoea training: Safety concerns in unsupervised dry static apnoea*. Diving Hyperb Med 51(2):210-215. doi:10.28920/dhm51.2.210-215 · PMID [34157738](https://pubmed.ncbi.nlm.nih.gov/34157738/) · [PMC8352716](https://pmc.ncbi.nlm.nih.gov/articles/PMC8352716/) — **ERREUR → VERIFIED après correction** (consulté le 2026-10-29 10:38–10:39 Europe/Paris ; curl PDF DHM (HTTP 200) + pdftotext ; NCBI esummary).
   - Population / méthode : 1 apnéiste ; apnée sèche expiratoire non supervisée après hyperventilation, avec pince-nez — Cas clinique unique.
   - Démontre : Syncope prolongée et œdème pulmonaire multifactoriel ; les auteurs déconseillent l'apnée sèche seule avec pince-nez et recommandent que ces exercices soient observés ou supervisés.
   - Ne permet pas de conclure : Une incidence ; Une liste complète de contre-indications.
   - **Correction** : avant « DHM 2020 (Immediate Release) » → après « Diving Hyperb Med 2021 Jun 30;51(2):210-215, doi:10.28920/dhm51.2.210-215, PMID 34157738 » (source : PubMed esummary PMID 34157738 ; le PDF consulté porte lui-même la citation « Diving and Hyperbaric Medicine. 2021 »).
3. **Lindholm P, Lundgren CE** (2009). *The physiology and pathophysiology of human breath-hold diving*. J Appl Physiol (1985) 106(1):284-92. doi:10.1152/japplphysiol.90991.2008 · PMID [18974367](https://pubmed.ncbi.nlm.nih.gov/18974367/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Apnéistes (plongée en apnée) — Revue.
   - Démontre : Mécanismes de l'hypoxie et rôle de l'hyperventilation dans la perte de connaissance ; vulnérabilité possible des personnes avec troubles cardiaques préexistants.
   - Ne permet pas de conclure : Une liste de contre-indications validée pour l'apnée sèche ; Un protocole d'entraînement.
4. **AIDA International**. *AIDA | About*. https://www.aidainternational.org/About/4 — **VERIFIED** (consulté le 2026-10-29 10:39 Europe/Paris ; curl HTTP 200).
   - Population / méthode : Pratiquants d'apnée — Principe fédéral publié.
   - Démontre : Principe affiché : « Safety first, never dive alone! ».
   - Ne permet pas de conclure : Les standards de cours détaillés (non consultés) ; Une règle spécifique à l'apnée sèche.
   - Note : Seul le principe général est vérifié ; les guidelines de cours AIDA restent UNVERIFIED (voir ref:aida_course_guidelines).
5. **Divers Alert Network (Alert Diver)**. *Freediving Safety Awareness*. https://dan.org/alert-diver/article/freediving-safety-awareness/ — **VERIFIED** (consulté le 2026-10-29 10:39 Europe/Paris ; curl HTTP 200).
   - Population / méthode : Apnéistes — Article de prévention d'un organisme de sécurité.
   - Démontre : Deux principes répétés : ne jamais faire d'apnée seul et éviter l'hyperventilation avant l'apnée ; binôme dédié à la surveillance à toute profondeur.
   - Ne permet pas de conclure : Une règle validée par essai ; Un protocole d'apnée sèche.
6. **Référence non identifiée** — « Cadres AIDA (guidelines cours) : buddy, pas d'hyperventilation, recovery breathing » — **UNVERIFIED** (non consultée).

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| apn-c01 | MESURE | L'hyperventilation prolonge l'apnée mais retarde l'alerte respiratoire et approfondit la désaturation (18 novices, immersion faciale froide). | `ref:pernett2023` | — |
| apn-c02 | MESURE | Cas unique de syncope prolongée avec œdème pulmonaire après apnée sèche non supervisée, hyperventilation et pince-nez. | `ref:valdivia2021` | — |
| apn-c03 | MÉTHODE | Principes de sécurité publiés : jamais seul, pas d'hyperventilation, binôme dédié. | `ref:aida_about`, `ref:dan_freediving_safety` | — |
| apn-c04 | HYPOTHÈSE | Une progression de temps d'apnée sèche encadrée serait transférable à l'apnée en eau. | `ref:lindholm2009` | — |

## Prérequis

- Encadrement : apnée sèche observée ou supervisée, jamais seul. — `ref:valdivia2021`, `ref:aida_about`, `ref:dan_freediving_safety`
- Encadrant formé (qualification exacte non vérifiée). — **NON_SOURCÉ** → `GAP-APN-01`

## Règles de sécurité et contre-indications

- REFUS : jamais d'apnée seul, a fortiori jamais seul dans l'eau. — `ref:aida_about`, `ref:dan_freediving_safety`
- REFUS : pas d'hyperventilation avant l'apnée. — `ref:pernett2023`, `ref:dan_freediving_safety`, `ref:lindholm2009`
- Pas de pince-nez en apnée sèche non supervisée. — `ref:valdivia2021`
- Troubles cardiaques préexistants : vulnérabilité décrite, hors champ app. — `ref:lindholm2009`
- Grossesse, épilepsie, autres pathologies : hors champ (liste non sourcée). — **NON_SOURCÉ** → `GAP-APN-02`

## Protocoles de mesure existants et limites

- `proto:dry_static_supervised_time` (MESURE) — Temps d'apnée sèche statique en séance encadrée (déclaration) — `ref:valdivia2021`
  - Limite : Aucun protocole de test validé consulté
  - Limite : Le protocole de Pernett comporte une immersion faciale : pas une apnée sèche
  - Limite : Jamais de test solo

## Limites

- Un cas clinique ne donne pas d'incidence
- Étude expérimentale sur novices

## Données nécessaires avant toute prescription automatique

- Cadre d'encadrement vérifié (formation, ratio)
- Liste de contre-indications médicales sourcée
- Décision Claude sur le plafond humain (ACCOMPAGNE / REFUS)

## Lacunes

- `GAP-APN-01` — Cadre d'encadrement (qui supervise, quelle formation) non vérifié : guidelines AIDA de cours non consultées.
- `GAP-APN-02` — Contre-indications médicales non sourcées au-delà du risque cardiaque.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
