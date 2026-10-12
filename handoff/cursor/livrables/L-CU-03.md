# L-CU-03 — Raccord de la famille 12

- Identifiant : L-CU-03
- Date : 2026-10-12
- Agent : Cursor. Source : Claude.
- Famille : 12 Pédagogie
- Fonctionnalité ou anomalie : fiche, lexique sur place, explication de séance, parcours
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52 pour les écrans. Raccord : cursor/android-convergence-2027
- SHA : c469764d pour la source assemblée. Raccord : cd806d6f
- PR : https://github.com/paulhug/programme-sport/pull/8 pour la branche Claude, dont le HEAD a ensuite avancé. https://github.com/paulhug/programme-sport/pull/6 pour le raccord
- Dépendances : kit v1 alors présent. Le kit v1.1 `637c6d55` est arrivé plus tard avec le lot Outdoor

## Fichiers sources

`docs/cursor/HANDOFF-CLAUDE-FAMILLE-12.md` sur la branche Cursor. Scènes `ExerciseFacts`, `GlossaryLinks`, `LearningPath`, `SessionGuide`. Écran `Pedagogy2027`. La `MainActivity` de Claude n'est pas reprise : le produit passe `liveOpen`. Aucun fichier n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Family12Test | oui | oui, JVM | 10/10 |
| PedagogyTest | oui | oui, JVM | 5/5 |
| content | oui | oui, JVM | 3/3 |
| Robolectric Pedagogy2027JourneyTest | oui | non par Cursor | non exécuté |
| Galaxy, TalkBack | — | non | non exécuté |

## Fonctionnalités

- Implémentées : le raccord décrit dans le HANDOFF, paramètres optionnels, neuf termes de lexique.
- Absentes ou partielles : R22, carte anatomique dans la fiche. La branche Claude au-delà de `c469764d` (R17, kit v1.3) n'est pas ce lot.

## Limites

- Anomalies ouvertes : l'audit cycle 2 a lu `c4415e1` sans l'exécuter. Le passage esthétique 1 écrit par Claude dans le kit v1.1 n'est pas une validation Galaxy.

## Trois versions

- Dernière livrée de ce raccord : `cd806d6f`
- Dernière auditée : `c4415e1`
- Intégrée : `c469764d` via `cd806d6f`

## Statut d'audit

EN ATTENTE DE PREUVES sur `c4415e1`. Le SHA assemblé `c469764d` n'a pas de verdict d'exécution.

## Prochaine action

- Action : ne pas prendre le HEAD `d254d001` de la PR #8 avec ce lot
- Responsable : Mistral Audit pour un contrôle du SHA assemblé. Claude pour la suite, dans son dossier

## Instruction d'intégration

Déjà faite. Ne pas la refaire.

## Extrait éventuel

Aucun extrait.
