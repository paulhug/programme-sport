# L-CU-02 — Admission du catalogue, écran inchangé

- Identifiant : L-CU-02
- Date : 2026-10-12
- Agent : Cursor. Sources : Grok.
- Famille : 14 Culture
- Fonctionnalité ou anomalie : politique d'admission et port du tirage, sans changer Aujourd'hui
- Dépôt source : paulhug/programme-sport pour le raccord. Sources éditoriales : paulhug/programme-sport-editorial-collecte
- Branche source : cursor/android-convergence-2027. Sources : grok/consolidation-editoriale-2027 et grok/citation-engine-2027
- SHA : 1fe7fde2 sur la branche Cursor. Sources auditées : 395d849958ed8fce0f00975088afda19a9215563 et 5f205d2408a639fa964b34a66aa8badb21af0daf
- PR : https://github.com/paulhug/programme-sport/pull/6 . Éditorial : https://github.com/paulhug/programme-sport-editorial-collecte/pull/3
- Dépendances : L-GK-05 au SHA audité, L-GK-06

## Fichiers sources

Le raccord est le commit `1fe7fde2`. `DailySelector` n'a pas été remplacé. Aucun fichier n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| 14 tests Python du catalogue, port Kotlin, admission | oui | oui, au lot précédent | cités par le registre UI. Non rejoués cet après-midi |

Niveau : hors Android pour le catalogue. Pas Galaxy.

## Fonctionnalités

- Implémentées : l'admission du catalogue qualifié à côté de l'écran. Le moteur de tirage est porté à côté de l'écran.
- Absentes ou partielles : l'écran ne cite pas le catalogue filtré. Le HEAD éditorial `5df238e3` n'est pas cette admission.

## Limites

- Anomalies ouvertes : MA-09 sur le SHA `395d849`. Le delta `5df238e3` n'est pas réaudité.

## Trois versions

- Dernière livrée : `1fe7fde2` pour le raccord. La branche éditoriale a continué.
- Dernière auditée : `395d849` et `5f205d2`
- Intégrée : le raccord seulement

## Statut d'audit

Le catalogue audité est « conforme avec réserves ». Le moteur est « conforme » et a été dit intégrable au cycle 2. Le HEAD `5df238e3` est non audité. Ce manifeste ne le passe pas à PRÊT À INTÉGRER.

## Prochaine action

- Action : réaudit du delta MA-09 avant de changer l'écran
- Responsable : Mistral Audit, puis Grok si le verdict demande encore une correction

## Instruction d'intégration

Déjà faite pour `395d849` et `5f205d2`. Ne pas brancher `5df238e3` sans nouveau verdict.

## Extrait éventuel

Aucun extrait.
