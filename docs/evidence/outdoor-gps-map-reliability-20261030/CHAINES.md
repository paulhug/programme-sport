# Outdoor — chaînes réellement raccordées

Base centrale et #209 vérifiées : `21e629feeecd71e37036f60b94690ab37b106e4e`. Branche indépendante `codex/outdoor-gps-map-reliability-20261030`, PR [#241](https://github.com/paulhug/programme-sport/pull/241). Le workspace partait de C3 `07c387cc` ; cette branche n'a pas été modifiée ni intégrée. Aucun changement des méthodes sportives de MiniMax, de C0/C3, de sécurité de routage Grok ou des composants sensibles.

## Position, caméra, point dessiné

Dans cette table et les paragraphes suivants, tout fichier Kotlin sans préfixe se trouve exactement sous `app-ui/src/main/kotlin/com/programmesport/adaptive/`. Exceptions explicites : `domain-model/src/main/kotlin/com/programmesport/OutdoorLocation.kt`, `engine-core/src/main/kotlin/com/programmesport/OutdoorProgress.kt` et `connectors/src/main/kotlin/com/programmesport/MapTileHttp.kt`. Le diagnostic `OutdoorPositionProbe` est défini dans `OutdoorPositionDiagnostic.kt`, pas dans un fichier séparé.

| Transition | Propriétaire réel | Garanties et témoins |
|---|---|---|
| Geste volontaire → permissions → visibilité | `OutdoorLocationControls.kt`, `rememberOutdoorLocationSession` | Consentement de consultation éphémère, permissions précise/approximative revérifiées auprès d'Android, observation arrêtée sur pause/disposal. Aucun GPS actif par simple ouverture de carte. |
| Fournisseur → callback | `OutdoorLocationController.kt` | Fournisseurs Android disponibles GPS/réseau/fusionné, demande actuelle annulable et mises à jour continues. Pas de dernier fix connu relu. Génération et signaux annulent les callbacks retirés. |
| Callback → fix retenu | `OutdoorProgress.acceptedFix`; modèle `OutdoorLocation.kt` (chemins complets ci-dessus) | Horloge monotone, validité, âge et comparaison de précision existants **inchangés**. La précision annoncée est un rayon estimé, pas une mesure d'erreur physique. Aucun offset, interpolation ou snap de position. |
| Fix retenu → état affiché | `RoutePlanner.kt` | En consultation : `location.state`. En phase RECORDING : `OutdoorRecordingRuntime.position`, publié par `OutdoorRecordingService`. Le contrôleur de consultation arrêté ne fournit plus de faux compteurs d'acquisition pour la source d'enregistrement. Les temps non observés restent absents. |
| État → cible de caméra | `NativeMap.kt`, `OutdoorCameraTarget.kt` | Mode libre distinct du suivi et du recentrage ponctuel. La garde des anciens idle et le numéro de commande de recentrage déjà reçus sont conservés. Seul le choix booléen de suivi devient restorable ; ni fix, coordonnées de caméra, ni activation GPS ne le deviennent. Une reconnexion n'annule plus un choix explicite du mode libre. |
| État → géométrie du marqueur | `MapLibreRouteRenderer.kt` | Point inline GeoJSON `[longitude, latitude]`, source `live-position`; disque de précision séparé. Les mises à jour ne relancent pas un moteur GPS MapLibre ni tout le style. `renderedPosition` signifie « transmis au SDK », pas preuve de pixels affichés. |
| Géométrie → projection → rendu | MapLibre 13.6.1, `OutdoorPositionProbe`, `NativeRenderWitness`, tests natifs | Projection native aller-retour distincte du marqueur interrogé par `queryRenderedFeatures`. Tolérance de quantification SDK de 25 cm à ces zooms, identique au banc reçu ; ce n'est ni un offset ajouté ni une preuve de précision GPS. Capture de pixels nécessaire pour le fond. |

L'enregistrement conserve son service, sa file de commandes, son journal et ses propres générations. Ces fichiers ne sont pas modifiés. Pause/reprise d'une sortie n'est pas assimilée à pause/reprise d'une Activity. `OutdoorProgress.calculate` situe le fix sur une route sans remplacer les coordonnées affichées par `snappedPoint`.

## Fonds et cycle de vie

`NativeMap.kt / MapLayer` choisit les couches et niveaux publiés. Le raster natif garde `tileSize=256`, indépendamment de la densité ; les limites de zoom et le secours Canvas déjà corrigés restent inchangés. Le cadrage et les gestes ne rechargent pas les fonds pour chaque point GPS.

Chaîne native : style inline → ressource avec propriétaire opaque de vue → `GuardedMapResources` → validation URL/XYZ/couche → file réseau OSM=2, autres=6 → `MapTileHttp` → réponse/validation de l'image → cache mémoire existant → `HttpResponder` → décodeur et rendu MapLibre. Le token de vue n'atteint pas le réseau. Aucun fond distant sans consentement de la vue ; aucune permission ou URL nouvelle. Cache et statut HTTP ne prouvent pas un dessin.

`MapTileMemory` remplace l'implémentation interne du même cache de session : toujours 96 corps maximum, 400 000 octets par corps, aucun disque ou préchargement ajouté. La fraîcheur vient d'un `max-age` explicite, avec Age/Date et horloge monotone. No-store/no-cache/max-age=0, absence/ambiguïté/débordement de durée ne produisent pas un hit frais. Les validateurs et autres directives restent disponibles ; l'âge déjà consommé est retranché avant transmission au SDK, dont le callback n'a pas de champ Age. Le SDK garde son cache HTTP distinct ; aucune affirmation de présence d'une représentation SDK à partir d'un ETag.

Une réponse annulée est arrêtée avant mutation des preuves ou du cache. Les erreurs réseau/images illisibles portent le numéro d'essai, comme les observations HTTP. 304 compte une revalidation, pas une image reçue. 408/429/503 et les autres refus HTTP gardent leur code et Retry-After ; aucune boucle de retry client ajoutée. Le cache Canvas historique distinct n'est pas réécrit.

Le propriétaire `NativeMapLifecycle` et l'époque `NativeMapStyleEpoch` déjà reçus sont conservés. Les étiquettes locales restent préparées hors Main avec recyclage. La préparation GeoJSON de la trace mesurée passe aussi sur Default ; seules les mutations MapLibre reviennent sur Main, après annulation et vérification de l'identité du style. Régional/hors ligne : fichiers, géométries et licence inchangés, aucune activation ou nouvelle source. L'algorithme de sélection/praticabilité d'itinéraire n'est pas modifié.

## Diagnostic local et niveaux de preuve

Le diagnostic existant reste volontaire, derrière le mode développeur, fenêtre sécurisée, sans export ni journal. Les nouveaux compteurs ne conservent ni coordonnées ni URL. Ils distinguent ACCEPTED, INVALID, FUTURE, STALE, OLDER, DUPLICATE, SAME_TIME_NOT_MORE_PRECISE et POORER_PRECISION. Ils ne changent pas le résultat d'`acceptedFix`.

Les durées distinctes sont : âge monotone de la mesure lors du callback ; première réception observée depuis l'ouverture du diagnostic ; première sélection observée ; callback retenu → publication de StateFlow. Elles ne reconstituent pas une acquisition satellite antérieure à l'ouverture. Les délais du service d'enregistrement ne sont pas déduits du contrôleur de consultation. Au changement de source, les anciennes mesures ponctuelles du panneau sont retirées. Les témoins de style/frame/transport préexistants restent distincts : une frame complète n'assure pas qu'une tuile ou un marqueur précis a été dessiné.

Les tests JVM/Robolectric couvrent les règles, demandes, annulations, permissions, états et restauration du choix. Le banc API34/KVM utilise les vrais Activity, MapView, JNI, pixels et projection, avec octets et positions **synthétiques**. Une position injectée via LocationManager ne prouve pas un fix GNSS physique. Les captures numériques restent dans la fixture ; seuls compteurs et durées synthétiques sont publiés. Le chantier ne promet ni 60 FPS ni un rayon réel de quatre mètres sur Galaxy.
