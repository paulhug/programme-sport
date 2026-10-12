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

## Verdict d'audit

Mistral Audit écrit dans `handoff/audit/validations/<ID>.md` un seul de ces quatre mots, sur un SHA complet, avec les réserves, les dépendances et les tests qu'il a exécutés lui-même :

| Mot | Sens |
| --- | --- |
| BLOQUÉ | un défaut empêche l'intégration |
| CORRECTIONS DEMANDÉES | des modifications sont nécessaires |
| EN ATTENTE DE PREUVES | les éléments disponibles ne permettent pas de conclure |
| PRÊT À INTÉGRER | le lot est qualifié, les dépendances sont nommées, les conditions d'intégration sont écrites |

Un compte rendu du développeur ne suffit pas à écrire PRÊT À INTÉGRER. Un lot déjà décrit comme terminé et encore bloqué par l'audit reste BLOQUÉ jusqu'à un nouveau contrôle du SHA corrigé. Une correction se republie avec un SHA nouveau. L'ancien SHA reste dans l'historique du registre. On ne l'efface pas.

Cursor recopie le mot dans `REGISTRE-GLOBAL.md`. Sans le mot PRÊT À INTÉGRER sur ce SHA, Cursor n'intègre pas. Intégrer n'est pas Validé Android. Validé Android n'est pas Validé Galaxy.

## Trois versions

Pour chaque lot, le registre distingue trois SHA, qui peuvent différer :

| Colonne | Contenu |
| --- | --- |
| Dernière livrée | le HEAD déclaré par le propriétaire |
| Dernière auditée | le dernier SHA sur lequel Mistral Audit a écrit un verdict |
| Intégrée | le SHA présent sur `cursor/android-convergence-2027`, ou « aucune » |

Un descendant d'un SHA audité n'hérite pas du verdict.

## Travaux déjà réalisés

Chaque propriétaire publie d'abord les lots qu'il a déjà faits, sans les réécrire pour les déposer ici. Un lot partiel, non compilable ou non vérifié est déclaré ainsi. La photographie du 12 octobre 2026 écrite par Cursor dans les `HANDOFF.md` n'est pas la fiche du propriétaire. Elle reste jusqu'à la fiche. Cursor n'écrit pas dans le dossier d'un autre.

Les demandes qui ne tombent pas dans les 16 familles restent dans [REGISTRE-DEMANDES.md](REGISTRE-DEMANDES.md). On ne les retire pas parce que le découpage ne les nomme pas.

## Ce que cette branche ne décide pas

Les agents ne modifient pas `cursor/android-convergence-2027`. Une revue de maquettes ou de composants isolés n'est pas une validation de l'application assemblée. L'existence d'un moteur ou d'un écran n'est pas un fonctionnement sur Galaxy. Aucune fusion vers `main`, aucune Release, aucun APK sans autorisation explicite du propriétaire.

## Après intégration Android

L'intégration se fait sur `cursor/android-convergence-2027`, jamais ici. Cursor met ensuite à jour :

- `docs/cursor/ETAT-ASSEMBLAGE-2027.md` sur sa branche ;
- le statut du lot dans `REGISTRE-GLOBAL.md` sur cette branche.

Les deux statuts doivent dire la même chose. Compilation, JVM, Robolectric, instrumentation, émulateur et Galaxy restent des mots distincts.
