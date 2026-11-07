# L-WK-01 — Base Work reprise

- Identifiant : L-WK-01
- Date : 2026-10-12
- Agent : Cursor, pour la conservation. Propriétaire d'origine : Work, mandat clos.
- Famille : produit déjà dans l'application
- Fonctionnalité ou anomalie : passation de la branche Android
- Dépôt source : paulhug/programme-sport
- Branche source : chatgpt/samsung-health-android-043
- SHA : 66f0d0470b212795522112c041a5aea145eff28d
- PR : aucune. Cette branche est la base de la PR #6
- Dépendances : aucune pour la conserver

## Fichiers sources

Le lot est la branche entière à ce SHA. Point d'entrée : `docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md` sur la branche Cursor. Aucun fichier n'est recopié ici.

## Tests

| Test | Écrit | Exécuté par Cursor | Résultat |
| --- | --- | --- | --- |
| Campagnes Work A à U | oui, chez Work | non | non rejouées ici |

Niveau : les reçus Work mêlent JVM, Robolectric et ART. Aucun Galaxy, aucun Gemma réel, dans le handoff du 12 octobre 2026.

## Fonctionnalités

- Implémentées : l'application au moment de la passation, y compris les cinq correctifs Cursor déjà dessous (L-CU-01).
- Absentes ou partielles : validation Galaxy, inférence Gemma réelle, SEC-O2, G46-MAP-01/02/05.

## Limites

- Cursor n'a pas refait cette base pour la déclarer.
- Anomalies ouvertes : SPORT-S-01, SPORT-S-02, GEO-S-01, SEC-O2, P46-02 à P46-10, AI-01. Liste : `handoff/REGISTRE-ANOMALIES.md`.

## Trois versions

- Dernière livrée : `66f0d0470b212795522112c041a5aea145eff28d`
- Dernière auditée : le même SHA, cycle 2, « aucune action »
- Intégrée : oui, elle est contenue dans `cursor/android-convergence-2027`

## Statut d'audit

Passation vérifiée. Ce n'est pas le mot PRÊT À INTÉGRER d'un lot nouveau. Les moteurs de laboratoire cités dans le handoff ne sont pas adoptés.

## Prochaine action

- Action : conserver la base. Ne pas la remplacer par un snapshot.
- Responsable : Cursor

## Instruction d'intégration

Déjà faite. Ne pas réintégrer.

## Extrait éventuel

Aucun extrait.
