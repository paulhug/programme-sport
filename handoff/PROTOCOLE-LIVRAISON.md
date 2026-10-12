# Protocole de livraison

12 octobre 2026. Objectif : plusieurs agents publient sans se marcher dessus, et sans créer une deuxième copie du code.

## Qui écrit où

| Chemin | Seul auteur |
| --- | --- |
| `handoff/mistral-lab/` | Mistral Lab |
| `handoff/grok/` | Grok |
| `handoff/claude/` | Claude |
| `handoff/audit/` | Mistral Audit |
| `handoff/cursor/` | Cursor |
| `handoff/README.md`, `REGISTRE-*.md`, `PROTOCOLE-LIVRAISON.md`, `MODELE-LIVRAISON.md` | Cursor |

Personne ne modifie le dossier d'un autre. Personne ne pousse sur la branche personnelle d'un autre. Personne ne fusionne cette branche dans `main`.

## Ce qu'on dépose

Dans `handoff/<agent>/livrables/<ID>.md`, une fiche selon [MODELE-LIVRAISON.md](MODELE-LIVRAISON.md).

La fiche cite le dépôt, la branche, le SHA complet et la PR. Le code reste sur la branche source. On ne copie un fichier source que s'il est court, textuel, et nécessaire pour lire la livraison sans ouvrir l'autre dépôt. Cette copie est un extrait, pas une source. Le manifeste dit le chemin et le SHA d'origine.

Interdit dans cette branche : secret, clé de signature, donnée personnelle, modèle IA, archive privée, APK, binaire sensible. Pour un artefact lourd : URL, SHA-256 et date d'expiration, pas le fichier.

## Publication séquentielle, par PR

L'écriture directe à plusieurs sur `handoff/experience-2027` est refusée. Chaque publication est une PR vers cette branche.

1. `git fetch origin handoff/experience-2027`
2. Créer une branche depuis ce HEAD : `handoff/<agent>-<lot>` (exemple `handoff/grok-r13`).
3. N'ajouter ou ne modifier que son propre dossier.
4. Un commit par fiche, message : `livraison(<agent>): <ID> <SHA court>`.
5. Ouvrir une PR brouillon vers `handoff/experience-2027`. Titre : `livraison <ID>`.
6. Ne pas inclure de code produit, de merge des branches de développement, ni de modification des registres globaux.

Cursor relit la PR, vérifie que le SHA cité existe (`git rev-parse`, `git merge-base --is-ancestor` si un audit antérieur est cité), fusionne **uniquement cette PR documentaire** dans `handoff/experience-2027`, puis met à jour `REGISTRE-GLOBAL.md` dans un commit séparé. Deux fiches concurrentes ne se rencontrent pas dans le même fichier de registre.

Si deux PR touchent quand même le même fichier, la plus ancienne est fusionnée ; l'autre se rebase sur `handoff/experience-2027` et ne garde que son dossier. Pas de force-push sur `handoff/experience-2027`.

## Mise à jour du registre

Cursor ajoute ou révise la ligne du lot. Il ne réécrit pas l'historique des statuts : l'ancien statut reste dans le commit précédent. Une réserve d'audit reste écrite tant que l'audit ne la lève pas sur un SHA nommé.

Un SHA livré après le SHA audité redevient **Livré, non audité**, même si le SHA précédent était qualifié.

## Passage à Prêt à intégrer

Mistral Audit écrit la décision dans `handoff/audit/validations/<ID>.md` : SHA exact, « prêt à intégrer » ou « bloqué », réserves, dépendances, tests qu'il a exécutés. Cursor recopie cette décision dans le registre. Sans cette phrase, Cursor n'intègre pas.

## Après intégration Android

L'intégration se fait sur `cursor/android-convergence-2027`, jamais ici. Cursor met ensuite à jour :

- `docs/cursor/ETAT-ASSEMBLAGE-2027.md` sur sa branche ;
- le statut du lot dans `REGISTRE-GLOBAL.md` sur cette branche.

Les deux statuts doivent dire la même chose. Compilation, JVM, Robolectric, instrumentation, émulateur et Galaxy restent des mots distincts.
