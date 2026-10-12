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

## Limites

- <ce que le lot ne fait pas>
- <anomalies encore ouvertes, avec leur identifiant>

## Instruction d'intégration

<ce que Cursor doit brancher, sur quels faits déjà calculés, et ce qu'il ne doit pas inventer>

## Extrait éventuel

<seulement si un court texte est indispensable. Sinon : « aucun extrait »>
```

Identifiants : `L-ML-`, `L-GK-`, `L-CL-`, `L-AU-`, `L-CU-`, puis un numéro. Ne pas réutiliser un identifiant déjà présent dans [REGISTRE-GLOBAL.md](REGISTRE-GLOBAL.md).
