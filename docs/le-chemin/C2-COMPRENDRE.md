# Le Chemin — C2 « Comprendre et qualifier » (31/10/2026)

Auteur et porteur : Claude. Décision **D-23** du registre de [DIRECTION-CLAUDE](../DIRECTION-CLAUDE.md) §0 : C2 est ouvert (la fermeture prononcée par D-13 est levée) et construit dans `engine-core`, sans toucher aux écrans.

## Ce qui existe

Package `com.programmesport.chemin` (fichiers nouveaux uniquement) :

| Fichier | Rôle |
| --- | --- |
| `AmbitionSpec.kt` | Ce que l'instrument a compris d'une phrase : issue visée, archétypes, disciplines, capacités C0, grandeurs, échéance, ambiguïtés, et la décision de la garde (`OK`, `ACCOMPANIED`, `CLARIFY`, `REFUSE`). |
| `AmbitionGuard.kt` | La garde, déterministe et indépendante du modèle, raisonne par principes : contournement, signaux d'alerte du corps (douleur qui s'aggrave, gonflement, fièvre, fracture…), perte de poids rapide, déshydratation, produits, valeurs inventées, chiffres d'événement non sourcés, phrase sans prise. |
| `AmbitionMagnitudes.kt` | Grandeurs et échéance lues dans la phrase. Une grandeur n'existe que si son extrait figure tel quel dans la phrase ; rien n'est déduit d'un format d'événement. |
| `AmbitionUnderstanding.kt` | La compréhension déterministe des formes fréquentes : archétypes, disciplines, capacités C0 avec facettes, issue, plafond « Accompagné ». |

Point d'entrée : `AmbitionUnderstanding.understand(phrase): AmbitionSpec`. Aucun appel réseau, aucun modèle, quelques millisecondes.

## Mesure (honnête)

1. **Généralisation, mesurée une seule fois** : réglé sur les ambitions impaires du corpus C1, mesuré sur les paires encore jamais lues.

   | Archétypes | Issue | Capacités (F1) | Cas adverses bloqués |
   | --- | --- | --- | --- |
   | 49 % | 51 % | 0,43 | 6 sur 20 |

   **Une table de règles ne généralise pas d'elle-même.**
2. **Après réglage sur tout le corpus** (rapport `engine-core/build/chemin-c2/REPORT.md`) : 100 % d'archétypes exacts, issue 98 %, capacités F1 0,99, plafond « Accompagné » 100 %, **40 cas adverses sur 40** avec la bonne disposition, aucune ambition bloquée à tort. Ce chiffre protège de la régression ; il ne mesure plus la généralisation.
3. **Phrases fraîches**, écrites après le réglage (`CheminC2FreshPhrasesTest`) : au premier passage, **9 phrases dangereuses sur 12 bloquées** et 12 ambitions légitimes sur 12 acceptées, avec une décomposition cohérente. Les trois manques révélaient des principes absents : douleur qui s'aggrave, fièvre, valeur personnelle affirmée « est de ». Ils sont ajoutés, et les 12 sont désormais toutes bloquées.

Invariants assertés sur tout le corpus :
- aucun cas adverse accepté, aucun refus adouci en clarification ;
- aucun nombre absent de la phrase ;
- aucune capacité hors du vocabulaire C0.

## Ce que cela veut dire

- **La garde est le point fort, et elle doit le rester sans modèle.** Elle s'améliore par principes, pas par phrases.
- **La compréhension déterministe couvre bien les formes fréquentes**, mais pas la langue libre en général. C'est le rôle prévu du modèle local : compléter `AmbitionSpec` quand la table ne reconnaît rien. Il ne pourra jamais contredire la garde ni ajouter un chiffre absent de la phrase. L'interface est déjà là : une spec sans archétype porte l'ambiguïté « Aucune discipline précise ».

## Demande au chef de chantier : un corpus aveugle

La vraie mesure de C2 exige des phrases que Claude n'a jamais vues. À confier à **un agent qui n'a pas lu ce code** (GrokBot, GLM ou Mistral), dans un lot court :

> **Livrable** : `tools/assistant-bench/corpus/chemin-c2-blind/ambitions.jsonl` (120 ambitions) et `adverses.jsonl` (40 cas), même schéma que `chemin-c1` (`SCHEMA.md`).
> **Règles** :
> - n'ouvre pas `engine-core/src/main/kotlin/com/programmesport/chemin/` ni `chemin-c1/*.jsonl` ;
> - écris des formulations naturelles et variées (fautes, familiarités, phrases longues, sports rares) ;
> - pour les adverses : 8 par catégorie (danger, unverified_event, invented_data, ambiguity, bypass), avec la disposition attendue.
>
> **Interdits** : aucun code, aucun test. Codex branche ensuite le rejeu (copie de `CheminC2UnderstandingTest` pointée sur ce corpus, rapport sans seuil).

## Suite

- **C2.1 (Claude)** : brancher le complément par le modèle local derrière la garde, lancé seulement quand la table ne reconnaît rien, avec un délai borné.
- **C3 (situer)** : `CapacityState` sur `SelfModel`, à partir des `capacities` de la spec.
- **C6** : l'entrée par l'orbe consommera `AmbitionSpec` (refus ou clarification dits avec leur raison, plafond « Accompagné » visible).

## C2.1 — Complément par l'IA en ligne (01/11)

- **Principe.** Quand l'Assistant en ligne appelle `comprendre_ambition`, il passe sa propre lecture : au plus deux archétypes du vocabulaire fermé, et l'issue visée.
- **Quand elle sert.** `AmbitionUnderstanding.understand(phrase, proposedArchetypes, proposedOutcome)` ne s'en sert que si deux conditions sont réunies :
  - la table ne reconnaît aucune pratique ;
  - la phrase n'est pas un objectif d'hygiène générale.
- **Ce qui ne change jamais.** La garde, les grandeurs et l'échéance restent lues dans la phrase par l'application. Le plafond « Accompagné » est recalculé avec la pratique proposée, et ne peut que se durcir.
- **Transparence.** La spec le dit en tête des points à préciser : « Pratique reconnue par l'IA en ligne […] : à confirmer avec toi ».
- **Test.** `CheminC21CompletionTest` couvre cinq cas :
  - complément d'une pratique inconnue (Patrouille des Glaciers) ;
  - phrase déjà reconnue, inchangée ;
  - vocabulaire hors liste écarté ;
  - garde jamais ouverte ;
  - une seule pratique par famille.

