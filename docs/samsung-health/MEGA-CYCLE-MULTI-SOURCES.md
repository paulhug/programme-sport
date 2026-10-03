# Cycle multi-sources — travail en cours, 3 octobre 2026

Base GitHub et locale : `151bb603bae4a4dbd0bd19301b064f51355cd5c0`, branche
`chatgpt/samsung-health-android-043`, version 0.43.0 / code 53. Le propriétaire autorise
explicitement la reprise élargie : les blocages « semblent maintenant fonctionner ».
Ce constat ne constitue **pas** une validation générale du run 47. Run 44 reste la
référence physique des 17 éléments comparés. Le gel historique du run 45 est levé
pour ce développement, pas effacé de l’historique.

## Invariants et ordre du travail

- Préserver lecteur direct, archives AES-GCM anciennes et correctif SQLite natif.
- Sources immuables ; rapprochements, normalisation, métriques, timelines et analyses
  sont dérivés, explicables et reconstructibles. Ne jamais substituer le prévu au réalisé.
- Aucune modification de l’Assistant, aucun envoi au modèle, aucun upload de santé.
- Même clé Preview, aucun changement de branche Claude, aucune Release générale.
- Tests locaux puis lots cohérents, gate final et **un seul APK signé final**.

| Lot | Réalisation attendue | Vérification attendue |
| --- | --- | --- |
| Identité | producteur/canal/appareil, copie vs observation, clustering complet sans pont transitif | exemples Garmin/Samsung/Strava, tapis, événements adjacents, provenance incomplète |
| Métriques | sélection par métrique/contexte, alternatives et conflit | pas de double total, inconnu ≠ zéro, unités incompatibles |
| Ingestion HC | mappings réels existants, snapshot puis Changes, curseurs durables, révocation/expiration | interruption/reprise, 10 imports, changements/suppressions, autorisations |
| Contexte | sessions guidées existantes, actions, prévu/observé/inféré/confirmé, annotations | oubli de clic, repos sans cause, contradictions, données tardives |
| Épisodes/analyses | sommeil/activité riches, graphiques, API structurée et baselines comparables | hypothèses utiles sans causalité fabriquée, reconstruction |
| Robustesse | migration non destructive, navigation, volumes, accessibilité | archives 44, base 45/47, partiel/corrompu, 411×891/360×640/police130 |
| Livraison | passation, recette, commit/source exacts, APK/certificat/SHA | distinguer les sept états de validation, aucun verdict Galaxy inventé |

## Décisions du premier lot

`event-identity-1` compare plusieurs indices et produit des facteurs et contradictions.
Le score est une **note de règle**, pas une probabilité statistiquement calibrée.
L’identité de transport exige une identité producteur attestée et un intervalle compatible.
Sans cet identifiant, même une forte ressemblance reste une association d’événement.
Le regroupement automatique exige une forte concordance entre **chaque paire** du groupe.
Deux groupes concurrents ne sont jamais reliés par un troisième enregistrement plus large.
Les intervalles disjoints ne fusionnent pas ; un parent multisport éventuel reste distinct
de ses segments. Les cas probables/ambigus sont conservés et empêchent un total trompeur.

`metric-context-1` ne préfère aucun fournisseur globalement. Une déclaration d’appareil
ou une confirmation utilisateur justifie une préférence adaptée à la métrique. Sans preuve
du rôle de la source, aucun bonus. Une forte divergence à qualité égale reste non résolue.
Toutes les alternatives conservent leur référence source et leur règle de conversion.

## Checkpoint logiciel — cycle encore en cours

Codé : identité multi-sources, résolution par métrique, ingestion HC avec Changes et
staging transactionnel, index SQL v2, sessions/actions/annotations, timeline et API
d’analyse descriptive. Les écrans partagent désormais les épisodes et l’audit.

Compilé localement : adaptateur HC réel et application avec AAR Samsung officiel 1.1.0.
Tests locaux exécutés : 52 tests domaine santé verts ; 19 tests stockage/HC verts
(8 ingestion HC, 9 magasin, 2 configuration SQLite). Les parcours existants de migration
AES-GCM à 17 éléments restent dans la suite ; un test de fiche a signalé une attente de
chargement asynchrone et la conservation de la composition pendant un rafraîchissement
est renforcée. Revalidation du parcours et des sessions en cours au checkpoint.

Restent notamment : migration SQL v1→v2 explicitement exercée, raccordement des analyses
aux vues, charge multi-années, parcours téléphone/accessibilité, audit de sécurité final,
passation complète et gate final. Ce checkpoint n’est pas un APK à installer.
CI de ce cycle : non lancée. APK signé de ce cycle : non produit. Physique : uniquement
références historiques ci-dessus. Validation utilisateur du méga-cycle : absente.

Sources officielles consultées pour les nouvelles frontières HC :
[Changes et expiration](https://developer.android.com/health-and-fitness/health-connect/sync-data),
[client et pagination Changes](https://developer.android.com/reference/androidx/health/connect/client/HealthConnectClient),
[Device](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/metadata/Device),
[Metadata](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/metadata/Metadata).
Les suppressions HC ne fournissent que l’ID : ne pas inventer une date fournisseur.
La documentation ne constitue pas une recette Galaxy.
