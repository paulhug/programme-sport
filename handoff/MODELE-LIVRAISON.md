# Modèle de fiche de livraison

Copier ce fichier vers `handoff/<agent>/livrables/<ID>.md`. Remplacer les crochets. Ne pas inventer un test non exécuté : écrire « non exécuté ».

```markdown
# <ID> — <titre court>

- Identifiant : <ID>
- Date : <AAAA-MM-JJ>
- Agent : <Mistral Lab | Grok | Claude | Mistral Audit | Cursor>
- Famille : <numéro et nom>
- Fonctionnalité ou anomalie : <une phrase>
- Dépôt source : paulhug/<dépôt>
- Branche source : <branche>
- SHA : <40 caractères>
- PR : <url ou « aucune »>
- Dépendances : <lots, SHA, décisions> ou « aucune »

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| <chemin> | <rôle> |

Aucun de ces fichiers n'est recopié ici, sauf l'extrait indiqué plus bas.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| <classe ou commande> | oui / non | oui / non | <n/n, ou « non exécuté »> |

Niveau : JVM, Robolectric, instrumentation, émulateur, Galaxy. Ne pas les confondre.

## Fonctionnalités

- Implémentées : <liste>
- Absentes ou partielles : <liste>

## Limites

- <ce que le lot ne fait pas>
- Anomalies ouvertes : <identifiants>

## Trois versions

- Dernière livrée : <SHA>
- Dernière auditée : <SHA ou « aucune »>
- Intégrée : <SHA sur la branche Cursor, ou « aucune »>

## Statut d'audit

<BLOQUÉ | CORRECTIONS DEMANDÉES | EN ATTENTE DE PREUVES | PRÊT À INTÉGRER | non audité>

Le mot PRÊT À INTÉGRER ne s'écrit que s'il figure dans `handoff/audit/validations/`.

## Prochaine action

- Action : <une phrase>
- Responsable : <nom>

## Instruction d'intégration

<ce que Cursor doit brancher, sur quels faits déjà calculés, et ce qu'il ne doit pas inventer. « aucune » si le lot n'est pas prêt>

## Extrait éventuel

<seulement si un court texte est indispensable. Sinon : « aucun extrait »>
```

Identifiants : `L-ML-`, `L-GK-`, `L-CL-`, `L-AU-`, `L-CU-`, puis un numéro. Ne pas réutiliser un identifiant déjà présent dans [REGISTRE-GLOBAL.md](REGISTRE-GLOBAL.md).
