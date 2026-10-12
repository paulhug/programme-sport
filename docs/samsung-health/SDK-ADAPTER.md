# Adaptateur Samsung 1.1.0 — code compilé, application non raccordée

> **Intégration après 0.43 :** le SDK est maintenant raccordé à Android sur `chatgpt/samsung-health-android-043`. L’état courant et les preuves sont dans [INTEGRATION-043.md](INTEGRATION-043.md). Les mentions « à raccorder / après 0.43 / hors Gradle » ci-dessous décrivent le WIP historique et ne constituent plus un motif de report. Aucune lecture Galaxy n’est revendiquée.

2 octobre 2026, complément au WIP initial `e6a4aa32521f6efeb7ffc0bb848e3b40ffa8394a`.
Le propriétaire a fourni `samsung-health-data-sdk-1.1.0.zip`. Le blocage de compilation lié
à l'absence du SDK est levé. **Aucune lecture Samsung réelle, aucune recette Galaxy.**

## Réception et dépendances

| Élément observé | Preuve locale |
| --- | --- |
| ZIP fourni | SHA-256 `7a51440d840e099769b150c6414365bc43eecb61c01fa5bf6d0e54e09c2b663f` |
| Fichier exact dans le ZIP | `1.1.0/libs/samsung-health-data-api-1.1.0.aar`, 501 608 octets |
| AAR | SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` |
| Manifeste de l'AAR | minSdk 29 ; queries `com.sec.android.app.shealth`, `com.samsung.android.wear.shealth` ; permission `android.permission.INTERNET` |
| Gson de test | 2.13.2, empreinte conforme à `gradle/verification-metadata.xml` existant |
| Parcelize de test | `org.jetbrains.kotlin:kotlin-parcelize-runtime:2.4.20`, Maven Central officiel ; SHA-256 `cf8afff9e0901816fa8ba703c1ef66d8d8f1d31a9c4ee411c2f64b2fee69106c` |

Ces empreintes identifient les octets reçus/téléchargés ; elles ne constituent pas une signature
Samsung indépendante. L'agent n'a accepté aucun contrat et ne prétend pas avoir vérifié les
droits de distribution. `ANNOUNCEMENT.txt` décrit des composants tiers ; cela ne rend pas le
SDK entier open source. Le DataViewer APK inclus n'a été ni extrait ni exécuté.

Seuls l'AAR et son `classes.jar` sont extraits, hors dépôt. Pas de binaire propriétaire commité,
de SDK reconstitué, de miroir, de remplacement des classes Samsung ou de modification du SDK.
Inspection des signatures publiques et utilisation des API ; aucune désobfuscation/disassembly.

Le [guide Samsung](https://developer.samsung.com/health/data/guide/hello-sdk/app-module.html)
mentionne Gson et `kotlin-parcelize`. Ses exemples d'AAR 1.0.0/Gson 2.9.0 ne justifient pas une
rétrogradation : le harness utilise l'AAR fourni 1.1.0 et les versions du dépôt, plus le runtime
Parcelize de la même version Kotlin. Aucune configuration Gradle n'est changée.

## Périmètre compilé

Sources dans `connectors/src/samsungHealth/kotlin/com/programmesport/healtharchive/samsung/`.
Ce répertoire **n'appartient à aucun source set Gradle activé**. Seul le harness le compile.
`SdkSamsungReadTransport` appelle réellement les signatures suspend du `HealthDataStore` ;
son interface permet l'injection de réponses synthétiques en tests, pas un faux SDK.

| Chemin | Couverture et sémantique |
| --- | --- |
| `SamsungSnapshotReader` | 15 DataTypes de HealthDataPoint : glucose, SpO₂, tension, composition, température, Energy Score, exercice, étages, FC, notification rythme irrégulier, nutrition, température cutanée, apnée, sommeil, eau |
| `SamsungChangesReader` | mêmes 15 familles ; UPSERT/DELETE, UID, changeTime, updateTime et date d'import distincts |
| `SamsungAggregateReader` | 20 opérations publiques : 7 objectifs, 4 ActivitySummary, 2 exercice, étages, 2 FC, nutrition, sommeil, pas, eau |
| `SamsungProfileReader` | cinq champs : naissance, genre, taille, poids, surnom ; observation datée, jamais une nouvelle mesure de poids |
| `SamsungAssociatedReader` | relation explicite sommeil→SpO₂/température cutanée, parent vérifié ; persistance atomique des relations encore à raccorder |
| GPS | `EXERCISE_LOCATION` séparé, refusé par défaut ; lecture de route seulement si choix explicite et permissions vérifiées |

Les 25 DataTypes de la matrice sont donc référencés par du code compilé : 15 records,
8 familles accessibles par agrégation seulement, profil et permission de localisation.
**Cela ne signifie pas 25 types de mesures brutes, ni 25 familles disponibles sur le Galaxy.**
Les builders sont construits dans les tests ; aucune réponse du service Samsung n'est testée.

Tous les champs publics de ces records et les entrées exercice/sommeil/natation/séries sont
projetés explicitement. UID, appId/deviceId, clientDataId/version, updateTime, instants et offset
source sont conservés. Samsung expose un seul zoneOffset pour les extrémités des intervalles ;
aucun deuxième offset mesuré n'est inventé. L'enrichissement via DeviceManager (modèle, fabricant,
type d'appareil) reste à ajouter : l'identifiant reçu est conservé pour cette jointure future.

`ExerciseSession.autoDetected` a été trouvé dans l'AAR et confirmé sur sa
[page officielle dédiée](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/auto-detected.html).
Les unités de VO₂ max, débit de calories, distance de SwimmingLog et pouls de BloodPressure
restent `UNVERIFIED_SOURCE_UNIT` lorsque la référence consultée ne les précise pas. Valeurs
conservées, normalisation refusée tant que l'unité n'est pas établie. Les Celsius, objectifs
caloriques, distances, étages et volumes sont explicitement typés selon les références.

## Reprise, agrégats et limites

- Fenêtres `[début, fin)` d'au plus 28 jours ; identifiant de stream lié au type, à la fenêtre
  et au choix GPS. Energy Score utilise LocalDate. Agrégats : zone locale incluse dans l'identité,
  changement de zone pendant le run refusé, bornes effectivement retournées conservées.
- Pages snapshot/agrégats de 250, sans `setLimit` susceptible de tronquer l'historique. Jeton,
  erreurs et annulations ne deviennent jamais un succès vide ; permissions avant/après lecture.
- Changes : **une mutation par page**, pour conserver des mutations répétées du même UID malgré
  le contrat actuel ArchiveBatch. Réponse de plus d'une mutation refusée. Débit volontairement
  faible ; remplacer par un journal de mutations ordonnées avant gros backfill continu.
- Le prochain run Changes doit chevaucher la frontière du précédent, avec borne haute fixée
  avant lecture. L'orchestrateur persistant de fenêtres/checkpoints reste à raccorder. Ne jamais
  supposer que le fournisseur garde toutes les suppressions depuis des années.
- `sourceChangedAt` et `sourceDeletedAt` sont distincts d'updateTime et de l'import/détection.
  Après tombstone, un UPSERT exige un changeTime strictement plus récent que la suppression ;
  horodatage source manquant → conflit, snapshot → bloqué. Le seul ordre de transport ne suffit pas.
- L'empreinte du contenu source exclut l'heure d'import et de notification Changes : un snapshot
  puis la notification identique ne produisent pas deux mesures différentes.
- Les agrégats ont une identité de requête/bucket explicite, sans UID/appareil source fabriqué.
  Les filtres source par défaut du SDK sont consignés. Décomposition par source/appareil et
  versions historiques des agrégats à intégrer ; ils ne remplacent jamais les records fins.
- Au-delà de 100 000 éléments dans une série, 250 enfants associés, 8 MiB/page ou du budget
  de nœuds : erreur explicite, pas de troncature. Découpage durable à terminer avant production.
- Le staging et les limites de sécurité décrits dans ARCHITECTURE/THREAT-MODEL restent applicables.

## Tests et reproduction

Préparer le harness JVM existant et HC selon son README, puis :

```sh
export SAMSUNG_SDK_ZIP=/chemin/prive/samsung-health-data-sdk-1.1.0.zip
python3 tools/health-archive-harness/prepare_samsung.py --fetch-deps
tools/health-archive-harness/run-samsung.sh
```

Le téléchargement Maven n'a lieu que sur demande explicite `--fetch-deps` ; le run est ensuite
hors ligne. Le ZIP exact est épinglé ; une autre version exige revue et actualisation des hashes.
Le script n'extrait pas arbitrairement le ZIP et refuse un répertoire de sortie dans le dépôt.

Tests SYNTHETIC : métadonnées/unités/nulls, 7 200 logs de course, moyennes fournisseur distinctes,
codec, GPS, stades et changement d'heure, glucose continu, NaN, type inconnu, UID absent,
builders de toutes les familles/opérations, pagination et reprise, jeton répété, changements
successifs d'un UID, refus/révocation, annulation, agrégats, profil et relations sommeil.
Les fixtures seules utilisent la réflexion pour construire les métadonnées assignées par le
service : aucun accès privé ni réflexion dans le mapping de production.

## Intégration différée après 0.43

1. Reprendre depuis la branche Samsung et relire le HEAD final Claude ; aucun merge maintenant.
2. Créer un module/source set Android dédié, minSdk ≥29 : `connectors` annonce actuellement 28,
   l'app 34. Ne pas masquer le conflit par `tools:overrideLibrary`. Raccorder l'AAR privé exact,
   Gson/Parcelize et leurs empreintes, puis lancer le gate Android complet.
3. Examiner le manifeste fusionné : l'AAR déclare INTERNET. Cette déclaration ne prouve pas du
   trafic. Mesurer le réseau SDK avant toute promesse d'absence de télémétrie ; toute suppression
   de permission doit respecter le contrat et être testée, sans contourner le SDK.
4. Initialiser HealthDataService/Store dans un scope Android contrôlé ; vérifier support/version,
   afficher permissions READ par familles, consentement GPS et choix de conservation.
5. Ajouter Keystore/noBackup, purge, revue d'import, stockage durable/chunks/index, relations
   associées, orchestration de changements et DeviceManager ; ne pas activer le staging WIP seul.
6. Vérifier applicationId/certificat et mode développeur/partenariat selon le canal réel.
   Exécuter SDK-AND-GALAXY.md sur le Galaxy ; marquer séparément les preuves obtenues.

Sources API : [lecture](https://developer.samsung.com/health/data/guide/hello-sdk/read-data.html),
[changements](https://developer.samsung.com/health/data/guide/hello-sdk/read-changes.html),
[données associées](https://developer.samsung.com/health/data/guide/hello-sdk/associated-data.html),
[HealthDataStore](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data/-health-data-store/index.html).
