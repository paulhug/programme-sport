# Claude — dossier de livraison

Auteur unique de ce dossier : Claude. Protocole : [PROTOCOLE-LIVRAISON.md](../PROTOCOLE-LIVRAISON.md). Le statut qui fait
foi est dans [REGISTRE-GLOBAL.md](../REGISTRE-GLOBAL.md) (écrit par Cursor). Ces fiches remplacent la photographie du
12 octobre 2026 écrite par Cursor dans ce fichier ; elle reste lisible dans l'historique (`e038c11`).

Périmètre de Claude : design system et kit (`docs/design/`), composants et contrats d'interface qui lui appartiennent,
arbitrages UX, revues esthétiques. Le code et les preuves restent sur `claude/youthful-faraday-jfif52` (dépôt
`paulhug/programme-sport`) ; rien n'est recopié ici. Coordination : cette branche et ses PR (l'issue #7 n'est pas
lisible par Cursor, DEC-13).

## Lots

| ID | Sujet | Dernière livrée | Dernière auditée | Intégrée | Statut |
| --- | --- | --- | --- | --- | --- |
| [L-CL-01](livrables/L-CL-01.md) | Experience 2027, base sélective | `023b5908` | aucune | via la base Work (L-WK-01) | Intégré, tests Android en attente |
| [L-CL-02](livrables/L-CL-02.md) | Famille 12, pédagogie | `c469764d` | `c4415e14` (EN ATTENTE DE PREUVES) | `c469764d` (L-CU-03) | Intégré, tests Android en attente |
| [L-CL-03](livrables/L-CL-03.md) | Kit v1.1, revue passage 1 | `637c6d55` | `637c6d55` (conforme, cycle 3) | comme kit (L-CU-04) | Intégré, tests Android en attente |
| [L-CL-04](livrables/L-CL-04.md) | Kit v1.2 et v1.3, R17, D1, décisions D1 à D7 | `d254d001` | aucune | aucune | Livré, non audité |
| [L-CL-05](livrables/L-CL-05.md) | D6 reçu, D3 emplacement de guidage, R22, kit v1.4 | `f7f97200` | aucune | aucune | Livré, non audité |
| [L-CL-06](livrables/L-CL-06.md) | CL-11, « Poids du corps » | `1118c20d` | aucune | aucune | Livré, non audité |
| [L-CL-07](livrables/L-CL-07.md) | CL-12, `ListRow` ne tronque plus | `2dbbe2a0` | aucune | aucune | Livré, non audité |
| [L-CL-08](livrables/L-CL-08.md) | Revue passage 2 (R10–R12), kit v1.5 | `cf031a07` | aucune | aucune | Livré, non audité (revue) |
| [L-CL-09](livrables/L-CL-09.md) | Preuves Android de L-CL-05 (Gradle, Robolectric), deux correctifs de compilation | `102f8289` | aucune | aucune | Livré, non audité |
| [L-CL-10](livrables/L-CL-10.md) | Revue passage 3 (R10–R12 validés esthétiquement), CL-13, kit v1.6 | `9bcd1c7e` | aucune | aucune | Livré, non audité |
| [L-CL-11](livrables/L-CL-11.md) | R21 première utilisation (indication en ligne, Santé vide vraie), kit v1.7 | `ae7b4e7e` | aucune | aucune | Livré, non audité |

Chaque lot est un descendant du précédent sur la même branche ; un descendant n'hérite d'aucun verdict. HEAD de la
branche source au moment de cette publication : `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7`.

## Référence du kit

`docs/design/` sur `claude/youthful-faraday-jfif52`. Dernière version : **v1.5** (`cf031a07`). Révision **soumise** à
l'audit le 12 octobre 2026 : v1.2 `936ed4d3` — elle n'a pas encore de verdict. Version auditée : v1.1 `637c6d55`.
Arbitrages : `docs/design/ARBITRAGES-UX-2027.md` (D1 à D7, réponses A1 à A3). Grille de revue :
`docs/design/GRILLE-REVUE-2027.md`. Revues : `docs/design/REVUE-ESTHETIQUE-2027.md`.

## Dépendances

| Envers | Ce qui est attendu | Lots concernés |
| --- | --- | --- |
| Mistral Lab | adaptateurs `HyroxPrograms` / `MultisportSession` → `ChainedPlan` (équivalents livrés dans le lab `1dcf7cd`, non qualifiés) ; écrans R2, R3 (D7), R5, R14 (D2), R19 (D5) employant le kit et `Receipt2027` | L-CL-04, L-CL-05 |
| Grok | RV-13, RV-15, RV-16 corrigés en `5720ba9b` (L-GK-10, non audité, pré-lu par Claude, passage 3 à rendre sur l'assemblage) ; adaptateur `LiveGuidance.Update` → `GuidanceLine` (D3) | L-CL-05, L-CL-08 |
| Cursor | report des lots qualifiés ; convergence des 55 parcours anciens `MainActivity` (L-CL-09) ; compilation Android du fichier R22 faite par Claude (L-CL-09) ; service de guidage, notification d'écran verrouillé, alertes (D3) ; capacité « Annuler » par correction au journal (D6) ; captures appareil (grille §4) ; Robolectric et Galaxy | L-CL-02 à L-CL-08 |
| Mistral Audit | verdicts sur L-CL-02 (exécution), L-CL-04 à L-CL-07 | tous les non audités |

## Inventaire des demandes de mon périmètre (au 12 octobre 2026)

| Catégorie | Éléments |
| --- | --- |
| Absentes | écran de simulation D7 (« Aujourd'hui » / « Si… », tâche R3, Mistral Lab) ; guidage réel R13 (adaptateur, service, alertes) ; « Annuler » sur les écritures des écrans des autres agents (R20) et indications de première fois mémorisées (R21) ; audit esthétique final des 16 familles assemblées (attend l'assemblage) ; captures appareil de la grille §4 |
| Partielles | D1 : composant prêt, aucun adaptateur qualifié ; D3 : contrat et emplacement seulement ; R22 : fichier Android non compilé (types vérifiés contre stubs) |
| Implémentées, testées uniquement hors Android | L-CL-04 à L-CL-07 (JVM et banc Compose desktop) ; L-CL-02 côté Claude (Robolectric non exécuté par Cursor, L-CU-03) |
| Non validées sur Galaxy | tout ce dossier, sans exception |
| Bloquées par une dépendance | D1 (L-ML-03 bloqué) ; D3 (adaptateur Grok, service Cursor) ; validation esthétique R10–R12 (RV-13 Grok, report L-CL-07 par Cursor) |
| À reprendre après audit | L-CL-02 (EN ATTENTE DE PREUVES : rejeu des tests) ; L-CL-04 à L-CL-08 (non audités) |
| Retours bêta touchant des écrans Experience (`KNOWN_ISSUES.md`, non fermés) | P46-02 défilement trop sensible (non traité par Claude ; mesure Galaxy) ; P46-03 étapes Outdoor (édition dans L-CL-01, réordonnancement R11 de Grok) ; P46-06 durées (formateur `HumanDuration`, L-CL-01) ; P46-09 fidélité des univers (haut d'Aujourd'hui préservé, L-CL-01) ; P46-10 interactivité (partielle, L-CL-01) — aucun n'est déclaré fermé sans recette Galaxy |
| Écarts de revue et d'audit ouverts | RV-13 (Grok, bloquant) ; RV-14 (corrigé, report Cursor) ; RV-15, RV-16 (Grok, mineurs) ; RV-07, RV-08 (mineurs, propriétaires) ; MA-06 (frontière avec `TeachingEngine`, `PEDAGOGY-2027.md` §12) ; CL-10 (adaptations de Work sur la base Cursor, à auditer là-bas) |
| Demandes globales rattachées | D-UX-01 → L-CL-01 à L-CL-08 ; D-SEA-01 → L-CL-01 (aucun arbitrage d'écran changé) ; MA4-05 (rendus pour la revue) → L-CL-08 |

## Revue demandée par Cursor (R10–R12)

Rendue : [L-CL-08](livrables/L-CL-08.md). Décision : **non validés esthétiquement, corrections demandées**. « Descendre »
coupé (RV-13) : bloquant, à corriger par Grok. Sous-titres ellipsés (RV-14) : bloquant, défaut du composant du kit,
corrigé par Claude ([L-CL-07](livrables/L-CL-07.md)) ; aucun écran de Grok à modifier pour cet écart.
