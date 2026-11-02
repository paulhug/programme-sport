# CW044 — interfaces à faire arbitrer, non activées

Base candidate : 46744d53538a806575235b3cdf3aa9a939971615. Source Claude a0fba249eb252e9b224667cfffa4e44e26769e28. Les contrepreuves originales e5e55e1fb040654b2f040e0d669c6315c2b0ca1c et leur arbre restent conservés séparément. Ce lot est une proposition de réception, jamais une activation AppModel.

## Facts autorisées : contrat manquant

AssistantModelPrivacy.world/sources est l'autorité D28 existante : l'accès refusé enlève les observations et les activités reconnues HEALTH par AssistantModelPrivacy.containsHealth. Ce n'est pas un filtre de SelfJournal.entries, de tests ou des faits historiques d'un heldPath. Aucun helper canonique PathFacts/journal/baseline n'a été trouvé ; C3 confirme ce constat. Nous n'inventons donc ni whitelist de kinds, ni provenance absente, ni copie artificielle d'un PathProject historique.

Interface nécessaire à l'hôte : un lecteur en lecture seule, appelé à la demande d'un outil ou du vrai modèle local, qui reçoit le CapabilityContext permis par D28 ET une vérification vivante du même consentement utilisé par l'hôte. Il doit rendre explicitement FactsAuthorized(PathFacts) ou Unavailable, avec une révision canonique et une révision d'autorisation ; aucune lecture repo brute ne précède sa décision. Les informations historiques d'un chemin gardé ne sont jamais renvoyées directement au modèle. En cas de révocation entre l'appel et la publication, le résultat est jeté par le lease existant.

La formule d'autorisation doit être celle des chemins D28 existants (assistantHealthAccess, consentement cloud lorsque ce chemin l'exige), pas une nouvelle permission. Reste à définir par le propriétaire quelles parties du journal et de la baseline peuvent être calculées lorsque Santé est refusée : les typed worlds filtrés ne suffisent pas à reconstruire une baseline historique authentique. Un refus avant callback repo est un repli fail-closed WIP possible, pas une composition D36 fonctionnelle et pas une désactivation globale présentée comme solution. Aucun tel refus global n'est activé ici.

C3 possède AppModel/MainActivity. L'ancien hunk de registration avec repo.ambitionFacts brut n'est ni repris ni autorisé par ce lot.

## Repli cloud réel : petit hunk non appliqué

LAZY-FALLBACK-NOT-APPLIED.patch propose une propriété facultative `ChatConversation.offlineMessageProvider: (suspend () -> String)?`. L'appelant prépare seulement la closure ; aucune lecture n'est déclenchée avant le cloud. Aux deux sites de passage au modèle local déjà existants, le provider est évalué une fois juste avant local.chat, après les protections existantes contre un second répondant après émission cloud. Le provider est retiré de la conversation locale. Les paramètres réseau, transports, plafonds, outils, SSE, horloges, onChunk et chemins d'annulation ne sont pas réécrits.

Ce hunk est mécaniquement applicable à cet arbre (`git apply --check`), mais NON APPLIQUÉ, NON COMPILÉ et NON QUALIFIÉ. Il ne doit pas être activé sans accord du propriétaire IA. Le test auteur qui inspecte offlineMessage avant un vrai repli doit alors être complété par une preuve d'appel réel du repli local, sans affaiblir son intention. Le callback doit relire l'autorisation vivante avant de lire des facts, et une annulation doit continuer de remonter.

## Mesure obligatoire : ne pas inférer une priorité

Une CapacityMeasurementProposal est une option C3, pas une preuve qu'un premier test est obligatoire. Le résumé fermé n'infère donc aucune obligation/priorité de mesure depuis UNKNOWN ou CANDIDATE_ONLY. Le champ libre antérieur est supprimé ; le protocole/libellé d'une véritable demande nécessaire devra être fourni dans un contrat typé par le propriétaire. Les phrases frame restent inchangées, notamment le cas ACCOMPAGNÉ réservé.

## Texte C7 fermé : autre question de contrat

La projection fermée de summary n'accepte plus reasonsFr/unknownsFr ni aucune prescription ou horaire libre. En revanche, revisionLine de Claude publie le titre humain et des causesFr ; son contrôle auteur et le contrôle KEEP exigent cette prose. Avant activation modèle, il faut une projection fermée des causes typées (RevisionChangeKind, état indisponible distinct d'absence) et une règle explicite pour le titre d'ambition. Nous ne créons pas une whitelist de prose et ne réécrivons pas les phrases cadre. Les phrases frame, revisionFrame et sealFr restent celles de Claude.

Le sixième rouge ACCOMPAGNÉ est entièrement réservé à l'arbitrage sémantique de Claude. Son test original reste inchangé et n'est pas compté dans la qualification technique de ces trois corrections.
