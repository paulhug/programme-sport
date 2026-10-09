# Contrat de convergence n°2 — Work → Claude

Borne Assistant : `15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db`. Première vague acquise ;
Pédagogie/Outdoor/passe future exclus. Les contrats Training, Programs, Progress et Assistant
restent la conception Experience. [Rapport, relais et preuves](../EXPERIENCE-CONVERGENCE-2027-2.md).

- Training : commandes depuis la révision rendue vers ActiveSessionRuntime, owner de composition,
  durées SessionTime monotones en ms, origine inconnue explicite, safety revérifiée transactionnellement.
  Service/notification Work conservés. TrainingCues décide les signaux ; adaptateur Android claim unique,
  aucune reprise de signal ni son ajouté, haptique seulement demandée et autorisée. Aucun réalisé automatique.
- Programmes : hôtes réels de formulaire/test, provenance du protocole conservée, retour au contexte
  appelant ; démarrage ouvre la séance réelle. Analyses, feuilles de route et course calculées hors Main.
- Progrès : summary/rhythm/graphes-instruments, identité du fait source ; balises d'analyse conservées,
  contrôle de livraison exigeant Progress2027. Les anciens hubs/live/aperçu ne restent pas une deuxième UI.
- WC-ASSISTANT-C04 : une seule politique AssistantCommitGate de Claude, partagée par base et portée par
  la transaction repository Work. Ticket lié au fil, consommé au premier commit réussi ; purge réussie
  invalide les tickets concernés et les anciennes générations de présentation. Callback/double/retry
  après purge ne recrée aucun tour. Nouveau fil/envoi explicite après purge autorisé.
- CW-ASSISTANT-006 : consentement désactivé ⇒ aucune valeur Santé dans le contexte automatique du
  modèle (préface, world/AthleteContext, notes, bibliothèque, replay, préchauffage). Classification par
  provenance typée/identités brutes, jamais par fournisseur. Texte volontaire, données non Santé connues
  et imports TCX volontaires conservés. Anciens tours modèle opaques sans provenance : réponse exclue
  du rejeu automatique quand accès refusé, historique affiché intact. Accès activé explicitement testé.
- AssistantResume utilisé à la reprise et ON_RESUME, sans modifier le texte volontaire. Brouillon
  ViewModel hors Bundle selon AssistantDraftPolicy ; clipboard sensible sur les copies demandées.

SEC-O2 reste **DÉCISION PROPRIÉTAIRE** : aucune trace durable de purge, aucune nouvelle rétention,
aucun changement du backup. Les preuves natives Galaxy/SQLCipher/Keystore et modèle réellement
exécuté P46-05 restent ouvertes ; Robolectric/backend capturant ne les ferment pas.
Le registre canonique reste tenu par Claude. Toute préparation non adoptée reste candidate non normative.
