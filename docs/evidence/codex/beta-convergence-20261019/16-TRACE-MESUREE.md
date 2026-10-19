# Réception supplémentaire — trace mesurée #118

Livraison apparue pendant ce cycle, relevée avant écriture : d39430b734a3a3f92f8eeca42c00b92168e95116 (grok1/measured-outdoor-trace-20261019), base 0c9f3170a61dabf28e32acd0b4ee11b92f274cda. Base commune : 9071f2d469e4098ae42613a4323a40af0494759a. Contrat reçu : docs/contracts/MEASURED-TRACE-20261019.md. Aucun lot D réimporté.

## Delta et parcours

Onze fichiers du delta source : Forms, MainActivity, MapLibreRouteRenderer, NativeMap, OutdoorRecordingPanel, RoutePlanner, OutdoorJournalUiTest, contrat, MeasuredTrace, RecordedGpx et MeasuredTraceTest. Source/reçu/adaptations au lot trace-mesuree-pr118 du manifeste. Huit modifications fusionnées en trois voies ; un conflit réel dans l’historique résolu en gardant OutdoorPresentation.recordedDate (#109) ET le nouveau rappel d’ouverture. Aucun remplacement de fichier entier issu de #106.

La fiche existante → Consulter la trace source → RoutePlanner existant affiche la lecture OutingStore ; le retour rouvre cette même activité après chargement du journal. Après la sortie et historique ouvrent la même lecture. La couche mesurée est distincte du tracé prévu, dans MapLibre et le canevas de secours. Pas de seconde acquisition GPS, d’activité, de stockage ni de route inventée. Une archive absente est indisponible, pas présumée supprimée. **La fiche canonique Claude pour tous les univers n’est pas déclarée terminée** : le retour utilise encore la fiche Work existante.

MeasuredTrace.legs est le découpage partagé avec RecordedGpx : pause/reprise/interruption, point refusé et trou restent des coupures. Aucun LINE entre deux segments. Un point isolé est un point, sans distance inventée.

Adaptations techniques : une ancienne lecture est filtrée dès que l’identifiant demandé change ; retour différé tant que Snapshot.loaded est faux ; nouvelle ouverture d’un tracé prévu efface l’ancien contexte de consultation ; consultation de trace revient en mode privé sans reconduire un ancien consentement aux fonds en ligne ; recadrage d’une trace différente même si son premier point est identique. Confirmations C et dates civiles #109 conservées.

## Contrôles réellement exécutés

- Analyse PSI de onze fichiers source reçus + test de style supplémentaire : réussie, pas résolution de types ni compilation produit.
- Banc Kotlin autonome : trois méthodes MeasuredTraceGeometryTest réussies (coupures Canvas/GeoJSON/GPX identiques ; points isolés sans ligne/longueur ; instants inchangés et absences distinctes).
- Comparaison supplémentaire de RecordedGpx à la version historique 9071f2d4 : sortie identique octet pour octet sur la contre-épreuve avec pause et trou.
- Commande : `python3 tools/beta-convergence/verify-measured-trace.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out <répertoire>`. Résultat exact : trace-mesuree/RESULTATS.txt.
- Sources réelles MeasuredTrace/RecordedGpx ; modèles Routes/GpsSample/OutingMark extraits sans annotations, fonctions géométriques réelles RouteMath extraites ; OutingStore est opaque et toute tentative de l’appeler échoue dans ce banc. **Aucune exécution du stockage, des sérialiseurs ou d’Android revendiquée.** Bibliothèques locales du banc, dépendances produit inchangées.
- Contrôles d’assemblage, conservation de RunTrainingZones/EncryptedBackup/catalogue et première évaluation, couverture et diff indexé : réussis.

## Non exécuté / risque

MeasuredTraceTest du donneur (9 cas) reçu mais non exécuté ici. Le donneur rapporte ces 9 cas et 8 OutdoorRecordingJournalTest sur son SHA, pas sur notre HEAD. Nouveau MeasuredTraceMapStyleTest : deux cas ciblant la vraie fonction routeMapStyle, écrits et analysés syntaxiquement, **non exécutés**.

Aucune compilation Android, Compose/Robolectric, MapLibre GPU, lecture réelle chiffrée ou Galaxy ici. La chaîne Gradle locale reste bloquée avant les tâches ; pas de tentative répétée ni dépendance modifiée. Mesurer sur appareil le coût de relire une trace pendant l’acquisition et la fluidité des grands tracés. Vérifier les retours/recréations, tuiles privées et les deux moteurs de rendu. Le banc ne constitue pas une validation matérielle.

Réception indépendante Oki au SHA final publié :
```
./gradlew --dependency-verification=strict :engine-core:test --tests '*MeasuredTrace*' --tests '*OutdoorRecordingJournalTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*MeasuredTraceMapStyleTest' --tests '*MapLibreStyleTest' --tests '*MapNativeLifetimeTest' --tests '*MapCameraInsetTest' --tests '*OutdoorJournalUiTest' --tests '*ActivityFormIntegrityJourneyTest'
```

Prochaine action : compiler strictement ce nouveau HEAD, puis les ciblés 12–16 ; corriger les défauts démontrés et poursuivre C avec les adaptateurs propriétaires. Aucune APK, permission, signature, clé ou fusion.
