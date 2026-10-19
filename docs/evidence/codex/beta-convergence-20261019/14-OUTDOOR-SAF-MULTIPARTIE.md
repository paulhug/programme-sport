# Réception D — Outdoor, parcours prévu et GPX multipartie

Source relue : grok/outdoor-reception-pr23-25-26 à 0c9f3170a61dabf28e32acd0b4ee11b92f274cda. Base commune : 83cacc950ac1bca70cb5475aac946ebc93d36772. Delta de quinze fichiers : liste source/reçu/adaptations dans provenance.json, lot outdoor-parcours-multipartie. AppModel, RoutePlanner, RouteController et RouteDuration fusionnés en trois voies depuis #106 : aucun conflit, changements Santé/fuseaux/session de #112 conservés. Pas de fusion complète de branche.

## Vrais parcours reçus

RoutePlanner conserve les deux actions d’export existantes ; elles choisissent export historique d’un fichier ou LongGpx avec CreateDocument partie par partie. Nom de fichier incluant le lot ; annuler n’annonce jamais un export complet. OpenMultipleDocuments relit les octets du même lot et refuse parties manquantes/doublées/étrangères. Segments vides et identité de lot sont dans les fichiers fermés ; aucun raccord entre tronçons. L’import ne fait que publier un RunningRoute importé, sans durée ni activité réalisée ; aucun nouvel appel d’écriture au journal.

GeoFidelity enveloppe la préparation existante avec la requête détenue par RouteController (effacée à l’invalidation/import) et la lecture réelle des pages hors ligne. Pas de tuiles présumées, de durée vélo convertie en arrivée garantie ou de second contrôleur/GPS/journal. L’affichage de la trace mesurée reste chez Grok1.

## Défauts démontrés et adaptations

Trois contre-épreuves exécutées sur LongGpx original : **3 échecs / 3** (AVANT.txt).
- Segment neuf après 19 999 points : une place ne suffit pas à une géométrie de deux points ; vidage du fichier avant ce segment, aucun point retiré.
- Marqueur multipartie endommagé : isClosedPart ne doit pas le laisser revenir à GpxImport ordinaire ; reconnaissance du marqueur distincte de sa validation, assemblage ensuite refusé.
- Même liste de points, coupures différentes : identité de lot différente. Empreinte SHA-256 tronquée à 16 hex sur structure/positions/altitudes, sans donnée personnelle, pas un changement de clé ou de chiffrement. Les noms de fichiers portent aussi ce lot.

Une quatrième contre-épreuve vérifie le refus d’un point isolé ou invalide : il n’est plus silencieusement retiré pour forcer l’export.

Adaptations Android supplémentaires, statiques/non exécutées : état d’export multipartie détenu par le ViewModel (survit à une recréation de la composition, pas à un redémarrage de processus), prochain fichier rememberSaveable ; après IO, publication autorisée seulement si la même session possède encore l’export. Annulation/remplacement/effacement ne ressuscitent pas une partie suivante. Préparer un export simple retire l’ancien lot. Après mort du processus : recommencer l’export, aucune complétude inventée.

## Exécution locale exacte

```
python3 tools/beta-convergence/verify-long-gpx.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out <répertoire> [--safety-only --long-source <LongGpxOriginal.kt>]
```

Banc autonome Kotlin 2.3.21 / JDK17 : vraies sources LongGpx et GpxImport ; Routes réelles extraites sans annotations de sérialisation ; seules les fonctions géométriques requises de RouteMath copiées textuellement, sans remplacement de calcul. Tests originaux réadressés à un adaptateur d’assertions. **Ne compile pas RouteMath entier, le produit, Gradle, les sérialiseurs ou Android.**

Après correction : neuf méthodes Grok et quatre nouvelles contre-épreuves, **13/13 réussies** (APRES.txt). Volumes 26 220 points/~210 km, 64 segments, trous, lot incomplet/mélangé/doublé, annulation, fermeture/relecture et export ordinaire. Vérification syntaxique PSI de seize Kotlin : réussie. verify-assembly, couverture et diff indexé : réussis.

Écrits, non exécutés : deux parcours LongGpxSafJourneyTest avec ContentResolver et fichiers temporaires réels (deux parties → import inverse → même géométrie → zéro écriture journal ; lot manquant refusé ; annulation → aucun flux ouvert). Pas de sleep arbitraire, attentes Compose bornées. Aucun résultat de ces tests n’est revendiqué.

## Qualification / limites

Source Grok non compilée sous Android ; **notre raccord Android non compilé/exécuté ici** (blocage local Gradle documenté). Le banc autonome n’est pas une qualification SAF, lifecycle, SQLCipher, instrumentation ou Galaxy. Risque restant à contrôler : vrais fournisseurs de documents, interruption pendant écriture, recréation d’activité et arrêt du processus ; un fichier partiel peut subsister chez le fournisseur mais n’est jamais annoncé comme lot complet. L’import long lit plusieurs fichiers en mémoire, à mesurer sur appareil.

Oki sur le SHA figé publié :
```
./gradlew --dependency-verification=strict :engine-core:test --tests '*LongGpx*' --tests '*GeoFidelityTest' --tests '*RouteDurationTest'
./gradlew --dependency-verification=strict :outdoor-follow:test --tests '*PlaceReceptionTest' :experience-2027:test --tests '*OutdoorReceptionTest' --tests '*OutdoorPreparationTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*LongGpxSafJourneyTest' --tests '*GpxImportOwnershipTest' --tests '*OutdoorCivilDateJourneyTest' --tests '*OutdoorJournal*'
```

Prêt pour compilation/qualification indépendante ; ni appareil ni bêta validés. Suite : défauts Oki, raccord trace Grok1, finitions Claude. Aucune permission, dépendance, clé, APK, signature ou fusion modifiée.
