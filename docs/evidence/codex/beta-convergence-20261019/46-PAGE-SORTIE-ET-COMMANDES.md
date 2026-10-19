# Checkpoint 46 — départ carte, sortie libre, commandes fixes et bilan

Mission : achever les raccords encore réels de CV-OUTDOOR-1/2/7/8 en conservant contrôleur, GPS, journal, géométries et données canoniques. Parent : e632a72b1158f050af960aae65047257927c29f4 ; SHA livré : commit portant ce checkpoint et PR #112.

## Produit réellement raccordé

- La carte seule offre le départ à côté de « Tracer un parcours ». Sur un parcours choisi, « Commencer » et l'entrée de préparation restent distincts. Le panneau utilise son slot d'actions existant, maintenu visible à l'état réduit ; il ne duplique pas le bouton dans la carte d'enregistrement. Toutes les entrées ouvrent la même feuille et ses choix explicites. Aucun GPS ni service n'est lancé en ouvrant ou annulant la feuille.
- Après le vrai état RECORDING du runtime (pas après le simple envoi d'une intention), la page sortie s'ouvre aussi sans parcours. Elle reçoit le type et les mesures réels, jamais la distance prévue. Sans mesure admissible, elle dit « données insuffisantes », sans zéro fictif, profil ou reste inventés. Un autre parcours sélectionné n'est pas présenté comme celui de l'enregistrement.
- La ligne d'état commune est placée sous le titre. L'extrait `OutingCommandBar2027` livré par Claude est relié au même service : Pause immédiate ; reprise et fin après leur confirmation. L'identité et la phase réinitialisent les confirmations périmées ; le retour d'une permission de reprise revérifie l'identité. Une erreur d'envoi est visible. Aucune acquisition propre à ce composant.
- Les commandes sont hors du défilement. La zone défilante est bornée pour conserver la barre sur petit écran. « Ne plus suivre le tracé » quitte la présentation ; la fin de mesure reste la commande explicite du service. La fin conserve « Après la sortie », l'ajout volontaire au journal et la trace réelle. La consultation, un parcours prévu ou une commande non terminée ne créent aucune activité.
- Notification/avis de carte ouvrent la sortie existante ; la page permet le retour au parcours et au panneau. Les demandes de départ sont consommées, sans rejouer une ancienne ouverture de feuille à la recréation du panneau.

## Provenance et périmètre

Source Claude dabe4ec655cea975d9e5e496c67b638244375ab7 : extrait de `OutdoorRoute2027.kt` (blob 1c0d180bfc5f782c460f300857280e6d0ca4331b) pour la barre, adaptation sélective de `OutdoorOuting.kt` (a308cdd2bc80df0daed4ae3916038f0ae3a434cc). Les signatures Work, le slot `recordingControls`, MapLibre et les gardes position/progression sont conservés. `OutdoorMap2027` est adapté seulement via ses slots/actions ; aucun asset ou verdict graphique n'est modifié. Fichiers exacts et empreintes dans `provenance.json`.

## Tests et limites

Six nouveaux cas **écrits, pas encore exécutés** : `OutdoorRecordedPageBindingTest` (4 : libre sans mesure, fin avec mesure réelle, autre parcours, consultation) et `OutdoorFreeRecordedPageJourneyTest` (2 : vrai service départ/pause/annulation/reprise/fin avec bilan accessible, entrée carte/annulation sans service). Le scénario principal est à 360 × 800 dp et n'utilise pas de défilement pour atteindre Pause/Reprendre/Terminer. Le helper des tests existants entre dans « Tracer un parcours », pas dans la nouvelle feuille de départ ; leurs garanties de carte, de journal et de non-enregistrement restent présentes.

Contrôles locaux effectivement exécutés : `build-coverage.py` (72/72, 401 références), `verify-assembly.py`, `check_ci_supply_chain.py`, `check_workflow_self_trigger.py` et `git diff --check`, verts. Ce sont des vérifications Python/statiques. La qualification ciblée précédente ne qualifie pas ce delta ; résultats Gradle/Robolectric attendus sur le nouveau SHA. Commandes dans le workflow hôte ciblé, incluant ces deux classes et les anciens `OutdoorRecordingBindingTest`, `OutdoorRecordingOpenJourneyTest`, `OutdoorRecordingJourneyTest` et `OutdoorOutingHost2027Test`.

Suite : exploiter les diagnostics de compilation et les ciblés, stabiliser, puis gate hôte complet et nouvelle campagne native sur le SHA consolidé. La preuve native b1299d reste celle du socle précédent. Les tests de guidage/service écran éteint des outils Grok existants seront examinés pour la campagne finale, sans confondre émulateur et Galaxy. Aucun paquet utilisateur, Preview, Release, fusion ou SDK Samsung simulé.
