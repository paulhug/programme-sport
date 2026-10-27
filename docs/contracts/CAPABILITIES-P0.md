# P0 — catalogue partagé, tranche #168

Direction : Claude, `DIRECTION-CLAUDE.md` et `PLANS-INSTRUMENT-VIVANT.md`.
Cette tranche ajoute six capacités exécutables. Elle ne prétend pas avoir migré
l'ensemble de l'application et ne modifie ni écran, ni geste, ni DA.

## Contrat et frontière

`CapabilityCatalog.contracts` déclare les identifiants, arguments autorisés,
effets, préconditions, permissions, résultats, propriétaires et erreurs.
`CapabilityRequest` est fermé et typé. `CapabilityContext` est construit par le
code de confiance depuis `AssistantWorld`, avec l'origine interface/Copilote ;
aucune autorité n'est désérialisée depuis le modèle.

`execute` passe par `AssistantGateway.inspect`, puis les moteurs existants.
Il n'a ni dépôt mutable, ni client réseau, ni fonction d'approbation. Un effet
`PREPARE` produit un brouillon soumis à revue ; il n'obtient pas un permis
d'écriture. `CapabilityResult` distingue valeur, erreur et provenance.
Une destination disponible n'est jamais annoncée comme une ouverture accomplie.

```json
{"tools":[{"name":"calculate_pace","arguments":{"question":"Combien de temps pour 7,5 km à 5:20/km ?"}}]}
```

Une seule sélection, arguments textuels et requis sauf `navigate.id` pour les
racines ; aucun champ d'autorité, opération supplémentaire ou réponse libre
annexée. Les sélections passent également par la validation d'enveloppe
`AssistantOrchestrator.decode`, avec les schémas du catalogue fournis par le code
de confiance. Les appelants historiques gardent leur contrat original. Les anciens outils de l'Orchestrator ne sont
**pas** tous exposés par ce catalogue : `record_measurement`, `log_activity`,
`delete`, etc. ne deviennent pas invocables grâce à leur nom historique.

`navigate` et `pause_goal` réutilisent `AssistantOrchestrator.bind` pour lier le
nom demandé et l'identifiant canonique. Un identifiant plausible deviné n'accorde
pas l'action. Le calcul du modèle doit recopier exactement la question source,
pour ne pas substituer des grandeurs inventées. Les lectures revérifient le
consentement fourni par l'application ; le modèle ne peut pas l'accorder.

Il s'agit d'un **format validé strictement à la frontière d'exécution**, pas d'une
preuve que le décodage natif Gemma produit toujours ce format. La grammaire du
sampler LiteRT n'est pas modifiée. Les réponses libres restantes gardent le
garde-fou P0 bis. Aucun assouplissement de ses protections chiffrées.

## Capacités effectivement raccordées

| ID / arguments | Moteur et résultat | Interface réelle / adaptateur partagé | Copilote | Limites |
| --- | --- | --- | --- | --- |
| `read_goals` / aucun | `AssistantAppInventory`, objectifs canoniques + états + IDs | Hub Programmes : `ProgramsHost` lit `CapabilityValue.Goals` via `CapabilityUi` | Questions reconnues par le planificateur sans Gemma ; ou sélection JSON | Les autres écrans lisant directement `Snapshot.goals` ne sont pas tous migrés |
| `read_programs` / aucun | Même inventaire, programmes canoniques + états + IDs | Même hub : `CapabilityValue.Programs` | Même double chemin | Formulaires, composeur et autres listes restent leurs chemins existants |
| `calculate_pace` / `question` | `PaceQuestions`, distance m / durée s / allure s/km typées, phrase exacte, question source | `CapabilityUi.invoke(Calculate)` ; testé contre le tour réel, aucun nouveau calculateur visuel | Branche du planificateur avant Gemma ; JSON si question source identique | Seulement les conversions déjà reconnues, pas une prédiction sportive |
| `read_history` / `query` | `JournalLookup.read`, tiroirs demandés seulement, résumés datés, sélection de périodes et références du snapshot | Adaptateur `CapabilityUi.invoke(History)` testé ; pas de migration des écrans Santé/journal | Questions historiques reconnues et sélection JSON | Périodes 30j/90j/1an/tout du moteur existant ; résumés bornés, pas un tableau de mesures brut |
| `navigate` / `kind`, `id` facultatif | Orchestrator + vérification d'existence, destination typée | Boutons Assistant objectif/programme/Coach ; callback existant du host, état courant relu | Demande explicite reconnue ou sélection liée ; `AppModel` transmet à l'écran | Racines coach/progress/body/profile/programs/goal-projects/tests/routes et objets goal/program seulement ; pas de lancement de séance |
| `pause_goal` / `id` | Orchestrator, `GoalIdUpdate` avec objet attendu et proposition existante | Le geste existant « Mettre en pause » appelle `CapabilityUi.confirmPause` : catalogue puis confirmation atomique existante | Prépare la revue, sans écrire ; reprise du brouillon depuis le texte du tour | Objectif actif/maintien seulement ; les autres mutations ne sont pas migrées ; pas de diff/annulation P4 |

Pour l'interface, les appels calcul/historique sont des adaptateurs exécutables
et testés, pas de nouvelles surfaces. Le hub, les boutons de navigation et le
geste de pause sont réellement recâblés. Ne pas décrire toute l'interface comme
unifiée.

## Parcours, provenance et confirmations

Le planificateur existant conserve le triage et la décision sportive. Ses lectures
et calculs migrés renvoient `AssistantTurnPlan.capability`. `AssistantTurnRunner`
les retourne immédiatement. Sur les demandes encore classées conversation libre,
il fournit le contrat court au modèle ; une sélection JSON valide rejoint le
même exécuteur. Un lot d'appels, un argument en trop ou une opération absente est
refusé entièrement. Une génération interrompue n'exécute pas sa sélection.
Le JSON de sélection n'est pas diffusé au fil de l'interface.

Les valeurs typées viennent exclusivement des moteurs/journaux : objets objectifs
et programmes, trois grandeurs du calcul, résumés de l'historique, destination ou
brouillon. La provenance fournit moteur, instantané, références d'objets et
entrées du calcul/requête. Les références d'historique décrivent **le snapshot
source**, pas une attribution de chaque ligne à chaque agrégat ni une empreinte
de révision durable. Les mesures de différentes unités ne sont jamais moyennées
ensemble. Le champ source du résumé historique reste celui de la dernière mesure
(groupes metric/unité du moteur existant) ; les références du snapshot permettent
de retrouver les autres observations.

`AssistantAppInventory` garde sa brièveté dans la conversation ; le résultat typé
contient les lignes canoniques pour l'interface. Le retour au passé, les régions
sans données et les changements de source restent ceux du moteur historique,
sans interpolation ajoutée.

La mise en pause Copilote ne crée qu'un tour et un brouillon. La revue existante
reconstruit la proposition, puis `Repository.confirmAssistant` contrôle l'objet
attendu dans sa transaction. Le geste UI explicite utilise ce même écrivain ;
un objectif changé depuis le geste est refusé. Aucun outil `confirm`, `approve`
ou `write` n'est offert au modèle. Les confirmations/reçus existants sont réutilisés,
pas remplacés par un nouveau mécanisme P4.

## Contrats pour Claude

- `CapabilityResult` et `AssistantTurnPlan.capability` : données pour cartes.
  `AppModel.assistantCapabilityResult` expose le dernier résultat en mémoire ;
  il est retiré avec le fil/bail de consentement. Aucun nouveau schéma de stockage
  ou format de sauvegarde. Le tour conserve les faits/provenances textuels existants.
- `CapabilityUi.recommendation` / `CopilotRecommendations.current` : recommandation
  du `AssistantTurnPlanner` courant, faits et demandes réellement invocables.
  L'action principale de cette tranche **ouvre la décision Coach** ; alternatives
  de lecture objectifs/programmes. Lancer/reprendre une séance n'est pas encore
  catalogué. Aucun faux état de lancement ni nouveau geste d'orbe.
- La navigation revalide la destination au moment de l'ouverture. Les consommateurs
  futurs doivent recalculer la recommandation au changement de snapshot et refaire
  l'invocation au geste, pas exécuter une réponse antérieure comme un permis.

## Hors couverture de cette tranche

Coach/calculs de prescription existants non migrés, session active et commandes
pause/reprise, ingestion Santé, archive pluriannuelle brute, Outdoor, suppressions,
export, création/modification de programmes, mutations autres que la préparation
de pause d'objectif. Ces fonctions gardent leurs contrôles existants. P4 prendra
le diff/validation/annulation ; P8 les autonomies et journaux de fond. Rien dans
cette tranche n'autorise une mutation autonome.

[Validation ciblée et limites](../evidence/capability-catalog-168-20261027/RECEPTION.md).

## Convergence P4 du 27 octobre

Septième capacité exécutée : `cancel_planned_activity(id)`, effet PREPARE, requête liée à une activité PLANNED. La formulation déterministe « Annule l’activité prévue » exige une seule cible planifiée ; sinon l’identifiant explicite est nécessaire. Les opérations `pause_goal` et `cancel_planned_activity` passent ensuite par le [contrat P4](ACTIONS-P4.md). Le catalogue ne reçoit toujours ni permis ni fonction d’écriture.
