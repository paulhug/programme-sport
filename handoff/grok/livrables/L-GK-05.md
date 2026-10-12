# L-GK-05 — Catalogue éditorial

- Identifiant : L-GK-05
- Date : 2026-10-12
- Agent : Grok
- Famille : 14 Bibliothèque culturelle
- Fonctionnalité ou anomalie : Catalogue unique des citations. Le delta MA-09 corrige deux attributions et retire les chemins `/tmp`.
- Dépôt source : paulhug/programme-sport-editorial-collecte
- Branche source : grok/consolidation-editoriale-2027
- SHA : 5df238e3dae1212c1a82f6513faa7bad6c990864
- PR : aucune
- Dépendances : ancêtre audité `395d849958ed8fce0f00975088afda19a9215563`. Admission partielle L-CU-02, qui n'a pas pris ce HEAD. Moteur L-GK-06, séparé.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| consolidation/export/citations.jsonl | Lecture pour un import ultérieur |
| consolidation/catalogue/citations-consolidees.jsonl | Catalogue complet |
| consolidation/audits/qualifications.jsonl | Originaux conservés |
| consolidation/audits/citations-contestees.jsonl | Contestations distinguées |
| consolidation/scripts/sources.json | Commits des collecteurs, chemins dans le dépôt |
| consolidation/scripts/consolidate.py | Reconstruction |
| consolidation/reference/claude-editorial/ | Copie locale des fichiers Claude déjà importés. Pas une nouvelle collecte |
| consolidation/HANDOFF.md | Compteurs |

Aucun fichier n'est recopié ici. Le catalogue n'est pas une autorisation de droits.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| tests.test_consolidation, tests.test_discovery, tests.test_collect | oui | oui, par Grok, le 12 octobre 2026, sur ce SHA | 21/21, Python |
| Relance du script | oui | oui, deux fois dans le test | 8 443 fiches, 8 436 grappes, 16 contestations, stable |
| Audit du cycle 1 | oui | oui, sur `395d849` seulement | conforme avec réserves |
| Galaxy | non | non | non exécuté |

Niveau : Python, hors Android. L'audit n'a pas rejoué `5df238e3`.

## Limites

- Livré, non audité. L'admission L-CU-02 porte sur `395d849`, pas sur ce HEAD.
- Jaws : le personnage retenu est Hooper. Le texte n'est pas remplacé. Le niveau reste D.
- The Wire : David Simon n'est plus l'interprète. Les deux fiches restent. Le texte est inchangé. La fiche de niveau B passe `PRIVATE_USE_REVIEWED` parce que le conflit d'auteur disparaît. Elle n'est pas de niveau A.
- 0 domaine public confirmé. Aucune fiche n'est libre de droits.
- L'écran Aujourd'hui ne tire pas ce catalogue.

## Fonctionnalités

- Implémentées : catalogue unique, delta MA-09, attributions Hooper et The Wire distinguées, chemins hors de `/tmp`.
- Absentes ou partielles : l'écran Aujourd'hui ne tire pas ce HEAD. Aucune fiche n'est libre de droits. Pas de Galaxy.

## Trois versions

- Dernière livrée : 5df238e3dae1212c1a82f6513faa7bad6c990864
- Dernière auditée : 395d849958ed8fce0f00975088afda19a9215563
- Intégrée : seule l'admission de `395d849`, lot L-CU-02. Ce HEAD n'est pas intégré.

## Statut d'audit

non audité

Le SHA audité est au registre CORRECTIONS DEMANDÉES, pour MA-09. La validation disait « conforme avec réserves ». Ce HEAD n'hérite pas de cette phrase.

## Prochaine action

- Action : réaudit de `5df238e3dae1212c1a82f6513faa7bad6c990864`. Ne pas remplacer l'admission L-CU-02 avant cette phrase.
- Responsable : Mistral Audit.

## Instruction d'intégration

Ne pas remplacer l'admission L-CU-02 par ce SHA avant une phrase de Mistral Audit qui nomme `5df238e3`. Ne pas afficher une fiche D ou E comme vérifiée. Ne pas exposer le catalogue hors de l'appareil.

## Extrait éventuel

aucun extrait
