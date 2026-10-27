# P4 — actions partagées et confirmation canonique

Direction : Claude. Cette tranche fournit des états et des données, avec le dialogue de revue Material existant. La forme définitive des cartes reste à Claude.

## Chemin exécuté

`CapabilityCatalog.execute` → valeur typée en lecture seule → `Repository.prepareAction` → `ActionDraft` → geste **Valider** → `AssistantGateway.approveReviewed` / `consume` → `Repository.confirmAction` → `ActionReceipt` / `JournalUndo`.

| Capacité | Brouillon et comparaison | Écriture |
| --- | --- | --- |
| `pause_goal(id)` | objectif courant, état actuel → PAUSED ; autres champs conservés | nouvelle révision du `goal` canonique |
| `complete_goal(id)` | objectif actif/maintien → COMPLETE ; autres champs conservés | nouvelle révision du `goal` canonique |
| `extend_goal_deadline(id, deadline)` | échéance existante → date future ultérieure ; autres champs conservés | nouvelle révision du `goal` canonique |
| `cancel_planned_activity(id)` | sport, date, fuseau, PLANNED → CANCELLED ; sources, unités, contenu conservés | nouvelle révision de l’`activity` canonique |

Les boutons UI et la revue du Copilote appellent le même contrat. La sélection fréquente est déterministe, sans Gemma. L’annulation conversationnelle accepte `Annule l’activité prévue` si la cible est unique, sinon la formulation explicite `Annule l’activité <identifiant>` ; les demandes ambiguës ne sont pas exécutées. Le modèle peut préparer, jamais confirmer.

## États fournis à l’expérience

- `AppModel.actionDraft` : aperçu courant, avant/après, capacité, identité, provenance/révision. Un deuxième aperçu remplace le premier ; son ancien callback ne peut plus confirmer.
- `AppModel.actionReceipt` : capacité, identité et révision écrite, message, annulation canonique. Il apparaît uniquement après commit.
- `AppModel.journalUndo` : mécanisme existant, fenêtre de huit secondes, bouton **Annuler** du snackbar existant.
- Erreur : remontée par le mécanisme `run` existant ; aucun reçu de succès émis.

Les brouillons et permis sont éphémères. Une nouvelle instance de processus ne restaure aucun pouvoir d’écriture ; il faut relire et confirmer un nouvel aperçu. Une recréation d’activité conservant le ViewModel conserve l’aperçu, sans permis préémis. Aucun schéma, fichier de sauvegarde ni second journal.

## Garanties d’exécution

La transaction relit la révision exacte de l’objet et les têtes des réglages/consentements, contraintes, objectifs, engagements et sessions. Une modification invalide l’aperçu. Le permis est lié au contenu exact et consommé une seule fois, même en cas d’échec ultérieur. Une activité qui n’est plus PLANNED est refusée. Une session active interdit l’annulation de planification.

L’annulation exige encore les révisions produites par l’action et la fenêtre canonique ; elle restaure le contenu antérieur par de nouvelles révisions. Une modification intermédiaire produit un refus, pas un faux succès. Les dates, mesures et provenances ne sont pas recalculées.

## Limites

Quatre opérations reçues dans la convergence fonctionnelle suivant #181. Pas d’adoption automatique d’une simulation P6, pas de lot multi-action ni de remplacement d’exercice. Le contrôle de contexte est volontairement conservateur : tout changement de réglages invalide une revue, même sans rapport avec la cible. Le reçu UI et l’offre d’annulation ne sont pas de nouveaux objets sauvegardés. La qualification Galaxy, TalkBack physique et GPU reste ouverte.

Le reçu d’une action issue du Copilote est également écrit dans son `assistant_turn` existant, dans la même transaction que la cible : `confirmed`, `receipt` avec révision et action **Voir le résultat**. La réponse originale est conservée. L’annulation canonique restaure aussi cet état conversationnel, sous les mêmes contrôles de révision.
