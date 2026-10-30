# C3 « Situer » — candidat technique, non intégré

Base constatée : dépôt initial `work` sur `6ee2667334388ebfe9e76425cd7f994ee133f715` (main historique), arbre propre. Branche centrale distante et #209 vérifiés : `codex/integration-experience-190-20261027`, `21e629feeecd71e37036f60b94690ab37b106e4e`. Branche de mission créée depuis ce HEAD : `codex/chemin-c3-capacity-state-20261030`. Aucun reset de la centrale. Claude : `ccr-2063f853-zxv9rl` à `ab208a6a96abd25227a1131aac3fb052b511f230`, et branche entraînement à `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca` au contrôle initial.

## Cartographie et raccord

P5 fournit déjà les lectures Santé et engagements : aucun remplacement. P6 conserve TrajectorySimulator, SimulationReport, SimulationFutureAdapter, FutureArm et Timeline2027 : aucun appel C3 au simulateur. P8 possède SelfJournal, SourceRef, HealthGate, SelfCompute.prepare, SelfDedup, les constats et les révisions. C3 est une **projection explicite de ces faits**, sans autre journal, état persistant, Coach.build ni prescriptions.

`SelfModel.readCandidateCapacities(pack, journal, registry, selections, context)` est le point d'entrée candidat. `SelfCompute.constraints` devient internal pour réutiliser exactement les restrictions déclarées P8. Sa logique ne change pas. Les autres fichiers P8 restent intacts, hormis ce point d'entrée de SelfModel. SelfContracts, SelfLife et SelfRevision ne sont pas modifiés.

Le registre candidat est chargé explicitement par `CandidateCapacityRegistry.fromProposals` depuis les trois JSON C0 réellement présents. Il n'est pas ajouté aux assets Android ni au catalogue actif. Les deux `runtime_enabled=false` sont exigés. Les 42 capacités, facettes, 203 rattachements d'exercices, 15 tests, neuf sports et 47 périmètres sont lus comme données. Les rattachements et PROXY n'autorisent aucune conversion numérique ; aucun appel de solveur depuis le registre. Les cinq M6, leur audit et les adaptateurs C0 restent inchangés. Un nouveau sport non enregistré reste inconnu, y compris `skill.unmapped:kitesurf`.

## Contrats publics

- `CapacitySelection` : tuple capacité/facettes/périmètre, observable exact facultatif et conditions demandées. Aucune compréhension de phrase.
- `CapacityReadContext` : horloge, fuseau, fenêtre, révision canonique incluant la confidentialité, exclusions, éventuelles règles de validité explicites, bornes.
- `CandidateCapacityState` : grandeur/unité éventuelles, MEASUREMENT/ESTIMATION/DECLARATION/UNKNOWN, date, borne de validité éventuelle, comparaison, fraîcheur, preuves exactes, limites, raisons d'inconnu et phrase déterministe.
- `CapacityEvidenceReading` : valeurs observées et provenance conservées même si elles ne permettent pas de conclure sur la capacité demandée.
- `CapacityQuestion`, `CapacityAnswerReading` : conséquence de comparaison/intégrité démontrée, priorité et règle ; « Je ne sais pas » conserve UNKNOWN. Une réponse ordinaire exige une mise à jour canonique par un parcours autorisé et une relecture ; elle ne devient pas une mesure.
- `CapacityMeasurementProposal` : protocole existant, version réelle, grandeur, unité, prérequis, provenance, qualification exacte et statut fermé si nécessaire.
- `CandidateCapacityReport` : états, au plus trois questions utiles, candidates différées (dont celles au-delà de la limite), propositions documentaires, restrictions P8, doublons et limites. writes/runtime/dispatch sont toujours faux.

## Politique épistémique et comparaison

Un résultat de test standardisé est conservé comme observable mesuré. Une valeur de capacité n'est exposée que si l'observable est **explicitement demandé**, le lien de protocole C0 est QUALIFIED_PROTOCOL, les versions et unités correspondent au pack, BenchmarkReducer valide le résultat, la tentative et les conditions sont présentes et respectées, et le tuple demandé est comparable. Course : parcours plat et mesuré exigé comme dans P8. Un résultat Cooper reste une distance, aucune formule VO₂max n'est créée. Un 5 km peut fournir son temps, jamais un seuil lactique. Si le demandeur vise un périmètre M4 PROPOSED, la valeur de conclusion reste absente ; le résultat historique reste dans les preuves. Lire un observable sans périmètre ne qualifie ni un M4 ni le niveau de préparation.

Séries : exercice, type de charge, kilogrammes par main pour PAIR, matériel, tare, bande, répétitions, temps, distance et côté restent distincts. Les liens d'exercices sont des associations, jamais des mesures de force maximale. Traction au poids du corps/lestée, presse/squat et suspension/dynamométrie ne sont pas fusionnés. Les activités achevées conservent distance/durée et sources ; elles ne deviennent pas automatiquement des tests. Origin.ESTIMATED reste ESTIMATION d'un indicateur, sans nouvelle estimation C3. IMPORTED/CALCULATED seuls n'établissent pas une nature mesurée. Les observations n'ayant ni protocole ni conditions restent des indices ; aucun mapping HRV→HRR, douleur→diagnostic ou objectif→capacité.

Conditions/facettes absentes = UNRESOLVED ; différences connues = DIFFERENT ; aucun transfert de modalité ou contains/adapts_to déduit. Facette inconnue ou manquante, capacité/périmètre inconnu ou non approuvé et borne dépassée empêchent une conclusion. Des valeurs différentes **au même instant** pour le même observable comparable sont contradictoires ; des dates différentes restent une histoire, pas une contradiction physiologique inventée. Les valeurs de même instant mais de conditions distinctes ne sont pas arbitrées silencieusement.

Aucun seuil de fraîcheur par défaut : âge exact, POLICY_UNDECIDED et fin de validité absente. Une règle explicitement fournie et attribuée à une autorité permet CURRENT_BY_RULE/HISTORICAL_BY_RULE ; l'historique garde sa valeur et sa date. La règle de sept jours des tests est **SYNTHETIC_TEST_ONLY**, absente des données C0 et du runtime. Elle ne propose aucun seuil physiologique à Claude.

## Questions et mesures

Deux règles produisent des questions utiles : résoudre des preuves contradictoires par correction canonique ; clarifier des conditions manquantes dont la réponse fait passer une observation exacte vers comparaison ou refus. Ce sont des conséquences d'évaluation, sans effet de dose allégué. Les questions d'intégrité précèdent celles de comparaison ; égalités par identifiant stable. Limite stricte de trois. Une mesure actuelle par règle et exactement comparable donne zéro question. Inconnu seul, données incomplètes, M4 fermé ou utilité de chemin non démontrée : DEFERRED, jamais question posée pour remplir un champ.

Aucun protocole C5 cité indirectement n'est promu. Un lien PROXY_ONLY reste UNQUALIFIED. QUALIFIED_PROTOCOL dans bindings n'approuve pas le périmètre : les propositions présentes restent CLOSED_SCOPE. Si une future version approuve un périmètre et son protocole exact, la garde BenchmarkPlanning existante est réutilisée pour les prérequis, sans appel de génération ou exécution. L'alternative « Le mesurer plutôt » n'est exposée par aucune question actuelle, puisque les périmètres sont fermés. Aucun nouveau programme, dose ou test d'apnée.

## Bornes, confidentialité et invalidation

L'entrée est un **snapshot matérialisé actuel du journal canonique**, pas une liste de versions à rejouer. Fenêtre [from, until[, futur exclu ; maximum 50 000 enregistrements par défaut (configurable 1–100 000), **séries et sources imbriquées comprises**, 256 sélections et 256 preuves détaillées par capacité (configurable 1–10 000). Un dépassement de l'entrée refuse la lecture factuelle ; un dépassement des preuves conserve les plus récentes mais interdit toute conclusion sur un sous-ensemble tronqué. Les restrictions toujours actives peuvent précéder la fenêtre. Les tombstones et exclusions sont retirés avant préparation ; l'historique supprimé ne produit aucun indicateur. Le fuseau injecté s'applique aussi à la préparation et aux restrictions P8.

Un identifiant en double avec des contenus contradictoires est refusé plutôt que départagé selon l'ordre. Les imports redondants utilisent SelfDedup et sa préférence documentée pour la correction ou la saisie canonique. Aucun vote par nombre de sources. Une préparation P8, une collecte/indexation des preuves, puis les sélections ; aucune reconstruction du journal par capacité et aucune copie profonde des objets canoniques. Le pire cas dense de SelfDedup conserve la complexité de son algorithme existant ; le banc espacé ne qualifie pas une rafale adversaire de 20 000 imports simultanés.

**Aucun cache C3, mémoire durable ni publication asynchrone n'est créé.** Chaque appel repasse HealthGate avec les réglages et la fenêtre de consentement actuels. Correction, suppression, exclusion et révocation sont testées par lectures successives : aucune ancienne conclusion n'est réutilisée. C3 ne peut retirer un objet qu'un hôte conserverait de son côté : tout futur hôte doit retirer son rapport sur révision canonique/confidentialité, fermeture ou changement de demande, relire sur un worker, puis refuser la publication si la révision a changé. La révision du rapport est le jeton de cette obligation, pas un mécanisme Android déjà raccordé. L'appel synchrone du noyau est destiné à l'exécuteur CPU de l'hôte ; aucun appel Android/main n'est ajouté.

Le même rapport pourra alimenter les lignes du temps 3 de l'Atelier, du Corps numérique et des cartes vivantes dès adoption des contrats. Aucun sceau, écart à une ambition, programme ni effet sur la dose n'est calculé par C3.

## Arbitrages concrets encore réservés à Claude

1. Quels tuples M4 et quelles conditions/protocoles approuver ? Les 47 statuts restent PROPOSED et les relations candidates restent non approuvées.
2. Pour quelles observations une validité temporelle doit-elle être définie, avec quelle règle sourcée et quelle autorité ? Sans réponse, POLICY_UNDECIDED reste visible.
3. Comment réconcilier les `unregistered:*` de C1, les facettes absentes (notamment récupération/modalités) et `skill.unmapped:kitesurf` ? Aucune traduction automatique supplémentaire n'est faite.
4. Quelles réponses peuvent changer une décision de chemin quand C4 sera disponible ? Les réponses d'évaluation actuelles ne revendiquent aucun effet prescriptif.
5. Quelle adoption du contrat candidat pour les surfaces existantes ? Leur direction artistique et les critères de réception UI restent à Claude.

C2 CLOSED ; C4 non activé ; C0/C1/C5 documentaires ; runtime/dispatch=false ; adaptateurs non autorisés NOT_IMPLEMENTED. PHANTOM-02 ouvert et SEC-O2 inchangée.
