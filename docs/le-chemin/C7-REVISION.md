# Le Chemin — C7 « Réviser le chemin » : spécification d'expérience et de contrat (02/11/2026)

- **Auteur :** Claude (vision et expérience, DIRECTION-CLAUDE).
- **Contrats de départ :** le C4 de Codex, `codex/chemin-c4-multiagents-20261102` (`PathProject`, `PathChapter`, `PathMilestone`, `PathSessionCandidate`, `PathSeal`).
- **Statut :** spécification prête à construire. Claude n'écrit pas de code C7 tant que Work n'a pas attribué le lot (CW-UX27-033), pour éviter un second doublon après celui de C4.

## 1. Pourquoi C7

Un chemin composé une fois devient faux en quelques semaines : séances manquées, test meilleur que prévu, douleur, emploi du temps qui change. C7 fait vivre le chemin avec les faits, **sans jamais le changer en silence**.

## 2. Principes (non négociables)

1. **Déclenché par un fait daté du journal**, jamais par le temps seul ni par le modèle.
2. **Toute révision est une proposition** : une carte P4 à valider, avec avant, après et raisons sourcées. Seules les révisions de la liste 4.2 s'appliquent sans confirmation, et elles sont toujours dites.
3. **Le moteur recalcule, l'IA explique.** Aucun chiffre de dose dans une révision ne vient du modèle. Une révision qui échoue au critique de C4 n'est pas proposée.
4. **Pas de dette :** une séance manquée ne s'ajoute jamais aux suivantes.
5. **Une ambition révisée reste la même ambition :** l'échéance, la cible ou l'abandon ne changent que sur décision de la personne.

## 3. Déclencheurs (faits observés)

| Déclencheur | Source | Exemple |
| --- | --- | --- |
| Séances faites ou manquées sur une semaine glissante | Journal (`SelfJournal`) | 2 séances sur 4 deux semaines de suite |
| Résultat de test | `TestResult` | Cooper meilleur que la valeur du chapitre |
| Critère de jalon atteint | `PathMilestone.criterionFr`, évalué par le moteur | Sortie du chapitre « Construire » remplie |
| Douleur déclarée, puis levée | `Pain` (status, until) | Genou : capacités d'impact en pause, puis reprise |
| Budget hebdomadaire modifié | Préférences et engagements du planning | Passage de 4 à 2 séances par semaine |
| Échéance qui approche sans le chapitre attendu | Date d'échéance et chapitre courant | À 6 semaines, encore en « Construire » |
| Méthode nouvellement qualifiée (C5) | Pack signé | « Dénivelé » passe de documentée à solveur |

## 4. Ce qu'une révision peut changer

### 4.1 Avec confirmation (carte P4)

- passer au chapitre suivant, ou rester ;
- répartition hebdomadaire entre capacités ;
- sceau (par exemple Partiel → Couvert quand une méthode est qualifiée) ;
- **négociation de l'échéance** (repousser, changer de cible, objectif intermédiaire), avec les options de C4 ;
- reprise d'une capacité après une douleur levée.

### 4.2 Sans confirmation, mais toujours dit

- mettre en pause une capacité pour une douleur active, car c'est la sécurité ;
- retirer une séance candidate devenue incompatible (matériel, créneau disparu) ;
- marquer un jalon atteint quand le critère du moteur est rempli (fait, pas décision).

## 5. Contrat proposé (à valider par Codex sur ses contrats C4)

```
RevisionTrigger(kind, factRefs: List<SourceRef>, observedAt)
RevisionProposal(
  projectRevision: String,            // canonicalRevision du PathProject révisé
  trigger: RevisionTrigger,
  before: PathProject, after: PathProject,
  changesFr: List<String>,            // ce qui change, une ligne par changement
  reasonsFr: List<String>,            // pourquoi, chaque raison avec sa source
  needsConfirmation: Boolean,         // false seulement pour la liste 4.2
  criticFindings: List<String>,       // vide, sinon la proposition n'est pas émise
)
PathRevisionEngine.evaluate(project, facts): List<RevisionProposal>  // déterministe, sans écriture
```

- **Idempotence :** une même `(projectRevision, trigger)` ne produit qu'une proposition.
- **Refus :** une proposition refusée par la personne n'est pas reproposée tant qu'un nouveau fait n'arrive pas.

## 6. Expérience (C6 puis C7)

| Écran | Ce qui apparaît |
| --- | --- |
| **Jour** | Une ligne du brief : « Ton chemin a bougé : … », avec « Voir » vers la carte de révision. Aucune ligne si rien n'a changé. |
| **Page Ambition** (C6) | Historique des révisions, chacune avec son fait déclencheur, et l'état actuel ; le sceau suit. |
| **Fil** | Un événement « Chemin révisé » le jour du fait, distinct des faits sportifs. |
| **Assistant** | « Pourquoi mon chemin a changé ? » : l'outil lit la dernière proposition et l'explique. Récit `FactNarrator`, scène PATH, sans chiffre hors des faits. |

**Ton :** constatif, sans reproche ni dette. Par exemple : « Deux semaines à deux séances : le chapitre Construire est prolongé de deux semaines, l'échéance reste possible. »

## 7. Scénarios d'acceptation (à rendre exécutables)

| N° | Situation | Résultat attendu |
| --- | --- | --- |
| 1 | 2 séances sur 4 deux semaines de suite | Proposition de prolonger le chapitre ; aucune séance ajoutée aux semaines suivantes |
| 2 | Cooper meilleur que prévu | Proposition d'avancer au chapitre suivant, avec la source du test |
| 3 | Douleur au genou déclarée | Pause immédiate des capacités d'impact, dite ; aucune séance d'impact proposée |
| 4 | Douleur levée | Proposition de reprise progressive, à confirmer |
| 5 | Budget passé de 4 à 2 séances | Nouvelle répartition proposée ; si l'échéance devient intenable, négociation |
| 6 | À 6 semaines de l'échéance, encore en « Construire » | Négociation : repousser, changer de cible ou objectif intermédiaire |
| 7 | Méthode « dénivelé » qualifiée par C5 | Proposition : sceau Partiel → Couvert, nouvelles séances via le solveur |
| 8 | Proposition refusée | Pas reproposée sans nouveau fait |
| 9 | Même déclencheur reçu deux fois | Une seule proposition |
| 10 | Révision dont le critique C4 refuse le résultat | Rien n'est proposé ; la raison est consignée |

## 8. Répartition proposée

| Qui | Quoi |
| --- | --- |
| **Codex** (moteur, contrats C4) | `PathRevisionEngine` et scénarios 1 à 10 |
| **Porteur de C6** | Page Ambition, historique, carte de révision |
| **Claude** | Ligne du brief, événement du Fil (récit), outil de l'Assistant « pourquoi mon chemin a changé », relecture d'expérience de C6 et C7 |
