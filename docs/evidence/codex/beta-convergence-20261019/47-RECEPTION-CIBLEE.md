# Checkpoint 47 — réception des contre-épreuves géographiques

Parent : 4d996380f62de3a63b9f6461ecf9d878f081256d. Mission : stabiliser les lots 41–46, sans nouvelle fonctionnalité, changement de moteur ou affaiblissement d'intégrité.

## Preuve effectivement obtenue

Run [39333196400](https://github.com/paulhug/programme-sport/actions/runs/39333196400), job 118336178359, SHA **e632a72b1158f050af960aae65047257927c29f4** : compilation stricte de la production et des tests hôtes réussie ; compilation des sources instrumentées publiques réussie. **94 tests JVM réellement exécutés : 91 réussis, 3 échecs**. Les 6 cas `HealthImportReadingScopeTest`, 6 cas `HealthHistoryReadingScopeTest`, 5 cas `RouteFiguresTypedReceptionTest` et 5 cas `PrescriptionTruthReceptionTest` sont verts. Le bloc Robolectric n'a pas été exécuté à cause des trois échecs antérieurs dans la séquence. Ni la page nouvelle 46, ni un nouveau HEAD ne sont qualifiés automatiquement par ce résultat.

## Corrections minimales des tests

1. `OutdoorReceptionTest` utilisait une fixture sans lecture `OutdoorUse`/`GeoFidelity`, puis attendait une heure limite aussi bien pour le vélo que pour une marche justifiée. Depuis 42, une ancienne durée sans preuve ne devient plus justifiée. La fixture reçoit maintenant les vraies lectures, comme l'hôte. Le vélo demeure sans heure limite ; la marche justifiée conserve sa limite. L'ancienne phrase « partez avant » est aussi injectée explicitement comme contre-exemple historique et doit encore être supprimée par la garde `OutdoorReception`.
2. `OutdoorRouteTest` attendait « relief inconnu » pour un parcours dont l'unique segment reçu dépasse le seuil d'incertitude de distance du moteur. La cause réellement rendue est une portion en ligne droite. L'assertion vérifie cette cause exacte et garde le signe d'approximation, l'absence de méthode prétendue pour les anciennes données et l'absence explicite de durée.

Aucun texte de production n'est changé pour satisfaire les tests ; aucune assertion de journal, de source, de couverture, de consentement ou de mesure n'est retirée. Aucun test ignoré. Empreintes dans le manifeste.

Le ciblé de 46 est obsolète pour ces assertions précises ; le workflow qualifie le correctif courant sans lui attribuer les anciens résultats. Prochaine action : compiler le SHA portant ce checkpoint et exécuter les ciblés JVM/Robolectric, corriger les défauts révélés, puis gate complet consolidé. La campagne native réelle b1299d est conservée dans la preuve 40 ; l'extension au banc Outdoor existant est préparée séparément, pas déclarée exécutée.
