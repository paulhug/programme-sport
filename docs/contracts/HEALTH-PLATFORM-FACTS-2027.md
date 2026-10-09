# Santé — faits plateforme candidats

**PRÉPARATION PLATEFORME — NON NORMATIVE.** Besoin relu : HEALTH-2027 §10 sur
Claude initial `8d7bdb32ee3f60441d346e858ab05e5294340935`, puis final
`4bafe769123ff559da0c8ff6a0045ab0b7f9d77d` ; réponse CW-HEALTH-001 à 006
**LIVRÉ PAR WORK — À ARBITRER**. [Preuves et limites](../HEALTH-PLATFORM-FACTS-2027.md).
Aucune adoption Claude supposée ; aucune nouvelle API liée à un écran.

- `HealthDashboardValue` conserve ses faits et ajoute `recordKey`, `until`, `revisionInfo`
  (version actuelle / record fournisseur révisé, null si preuve bornée inconclusive) et décision personnelle. Métadonnée non lue
  = null ; correction/import tardif ne constituent pas une révision fournisseur.
- `HealthIntervalTotals.day/inspect` sépare métrique/unité/source, distingue les relations
  d’intervalles et fournit `verifiedTotal` ou des issues explicites. Pas de découpage/prorata.
  Deux records distincts identiques restent un chevauchement non résolu. Seul un replay du
  même ID peut être dédupliqué. `DashboardRead.quantityDay` indique aussi `complete` et refuse
  d’attester un jour extérieur à la fenêtre réellement lue. Scope : intervalles reçus ;
  couverture de fenêtre distincte de l’exhaustivité de l’import/source.
- `readHealthExclusions` lit une fenêtre ≤ 25 h et renvoie seulement des comptages par série.
  Le dashboard compte les **en-têtes scalaires**, explicitement distincts des observations
  fines. Résultat limité/modifié en cours de lecture = comptage inconnu, pas zéro.
- `HealthEpisode.identityReference` expose l’identité/observations, décisions groupées,
  candidates non rapprochées et décisions distinctes du moteur existant. Compter une fois
  l’`eventId` résolu ; une candidate ne constitue pas une fusion. Aucun nouveau seuil.
- `DashboardRead.sleepSummaries` / `HealthSleepSummaries.episode` donnent totaux source,
  couverture, états des phases, chronologie partielle et autres chronologies. Les détails
  restent dans l’archive ; aucune chronologie compressée trompeuse ni moyenne inter-source.
- La dernière observation **dans une fenêtre** reste disponible par
  `HealthDashboard.series(values).map { it.last() }`, avec date/provenance/révision.
  Ce n’est pas une recherche de la dernière valeur globale hors fenêtre.

Les lectures utilisent les projections chiffrées reconstructibles existantes, sans nouvelle
table ni changement de version du schéma SQLCipher. Un index physique dérivé sur la fin
des intervalles accélère les fenêtres récentes ; aucun index/table « latest » dédié. Le brut et les décisions personnelles restent autoritaires.
**Claude peut adopter, adapter ou rejeter ces primitives sans considération du coût engagé.
Elles n’imposent aucun écran, graphe, navigation, interaction, libellé ou hiérarchie Experience.**
