# Réception PR #283 suspendue — 2 novembre 2026

Source exacte `864c9df8d958c1dc5768ee1fcd2426ec327b7776`, base `43ac57e40d0e695f38b078927448dfa7ee112049` ; candidat WIP `b7af949baaf7c2c25cad62f28ed53530d3792d22`.
Les huit fichiers livrés restent identiques octet pour octet (empreintes dans `source-blobs.txt`). Aucun correctif GLM, aucun merge ni APK.

Six tests purs confirmés : `RestActivityFactsTest` 4/0 et `BodyProgressFactsTest` 2/0. Les cinq parcours UI et vingt-quatre non-régressions rapportés par GLM sont repris comme preuves antérieures ; ils ne sont pas rejoués.
Trois contre-tests nouveaux : 3 exécutés, 3 échecs d’assertion, 0 erreur, 0 ignoré ; UI Robolectric/SQLite natif, données entièrement synthétiques. Aucune archive réelle, clé, requête privée, réseau fournisseur ou donnée Santé personnelle.

- `ProgressLongitudinalReceptionTest.aRefusedDenseBodyPeriodMustSayLimitedRatherThanNoMeasuresReceived` : 2 001 mesures synthétiques, précondition `readDashboard.limited == true` validée ; affichage observé « Mesures Santé : aucune reçue ici. Leurs sources restent disponibles dans Santé. ». La limite est perdue dans `BodyProgress2027.kt:68`, puis présentée comme une absence à `:148`.
- `ProgressLongitudinalReceptionTest.selectingAnOlderReceivedNightMustShowItsExactSourceAndProvidedDuration` : la nuit reçue du 30 octobre sélectionnée ne montre pas la source attendue « Autre application · Health Connect · SYNTHETIC-old ». Le détail ne conserve que `read.rest.latest` (`ProgressRestActivity2027.kt:155`) ; l’assertion de source échoue avant celle de durée.
- `ProgressLongitudinalReceptionTest.aSessionWithNoKnownDurationMustNotDisplayZeroRecordedSeconds` : une seule activité, durée `null`, note « 1 activité sans durée renseignée » présente ; affichage observé exact « Durée enregistrée · 0 s » (`ProgressRestActivity2027.kt:91`). Aucune durée de zéro seconde n’a été fournie.

La réception reste SUSPENDUE avant correction par le porteur GLM. Ces échecs ne sont pas des résultats du banc physique Android.
Revue statique : `HealthWindowPrivacy` présent sur les deux vues ; ouverture Santé en IO, lecteurs existants en IO/Default ; éditeur `ObservationProgressPanel` et callbacks de correction/suppression conservés. Unités de grandeurs rapprochées explicitement, aucune conversion eau L→kg ; nuits rapprochées par le lecteur Santé existant.

Preuves : trois XML JUnit, logs des seules tâches ciblées et empreintes des huit fichiers source. Aucun des 35 tests déjà rapportés par GLM n’est ajouté une seconde fois au décompte de couverture ; les six purs sont une confirmation indépendante de leur sous-ensemble.
