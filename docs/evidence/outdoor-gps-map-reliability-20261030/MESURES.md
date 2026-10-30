# Comment lire les mesures

Les valeurs brutes reçues sont conservées avec leur SHA et niveau de preuve. Aucune donnée personnelle n'est nécessaire aux scénarios.

| Mesure | Début → fin | Interprétation et limite |
|---|---|---|
| `host/trace-preparation.json` | entrée → retour de `MeasuredTrace.geoJson` | HotSpot JDK21, trois échantillons, pas JNI/GPU ; médiane ; tas retenu après GC incluant le JSON de validation du banc, pas pic mémoire ni mémoire isolée de production |
| `first_frame_ms` | avant installation du composable → première frame MapView observée | émulateur API34 ; ni premier état logique ni tuile affichée |
| `first_neutral_pixels_ms` | même origine → pixels de la couleur du fond neutre dans snapshot MapLibre | vrai renderer, requêtes synthétiques volontairement retenues |
| `first_red_pixels_ms` | même origine → pixels rouges des tuiles synthétiques | inclut le temps de contrôle du fond neutre puis libération volontaire du serveur ; ce n'est pas une mesure de débit fournisseur |
| `blue_pixels_after_retry_ms` | reconstruction demandée après retour RESUMED → pixels bleus après réponse no-store changée | reconstruction MapView/style/transport/décodage inclus, pas coût isolé du style |
| `network_calls` | entrées du transport simulé pendant le cas raster | pas de trafic IGN/OSM réel, pas compteur fiable de doublons ou d'annulations |
| `complete_frames`, `frames` | callbacks SDK durant le cas | nombre de frames signalées, pas FPS ni frames manquées |
| `pss_kib` | MemoryInfo au terme du scénario | PSS du processus Android complet, pas du seul cache ni maximum observé |
| `state_to_queried_marker_ms` | avant mutation de l'état synthétique → feature attendue interrogée dans la couche rendue | inclut attente Compose/Main et sondage toutes les 50 ms ; aucun callback de fournisseur dans cette mesure |
| `resume_to_queried_marker_ms` | avant retour RESUMED → nouvelle frame et feature attendue | inclut transition Activity ; pas recréation ni redémarrage de processus |

Le scénario natif existant utilisant `LocationManager` prouve le passage provider→sélection→état→marqueur et la projection, mais n'exporte pas un délai isolé callback→pixels. Cette durée reste **non mesurée**, comme le temps satellite réel. Les nouveaux compteurs du diagnostic donnent séparément âge de mesure à réception et callback→publication ; ils ne sont pas additionnés à une autre expérience pour fabriquer une latence de bout en bout.

Le fichier numérique du test ne devient une preuve native que si l'instrumentation passe, l'identité des fixtures correspond et le collecteur strict accepte le résultat complet. Les captures intermédiaires servent aux assertions et sont recyclées ; elles ne sont pas des captures d'un Galaxy.

L'horloge d'animations Compose est explicitement conduite par le pilote pendant les attentes. Les callbacks du vrai SDK/JNI et les délais `SystemClock` restent réels. Ces temps synthétiques ne décrivent donc pas une utilisation sans instrumentation ; aucune comparaison de performance avec les pilotes antérieurs échoués n'est faite.

## Passage reçu

Source `2b344acaa2c79a8300cdc79ca8cc7e6d4169139b`, run 41084379388, émulateur 37.2.13/API34 google_apis x86_64/KVM/GPU logiciel ; quatre cas réussis, un passage par cas. Les valeurs finales se trouvent dans [raster-metrics.json](native-tenth/raster-metrics.json) et [camera-metrics.json](native-tenth/camera-metrics.json). Première frame 1 817 ms ; pixels neutres 8 051 ms ; rouges 10 668 ms ; bleus après nouvelle demande 3 939 ms ; 28 entrées de transport ; cinq frames complètes ; PSS du processus 201 820 KiB. État→marqueur interrogé 486 ms ; reprise→marqueur/nouvelle frame 758 ms ; 25 frames signalées, caméra libre maintenue. Les passages antérieurs sont conservés avec leurs propres SHA ; aucune moyenne ou amélioration comparative n’est déduite de ces valeurs isolées.
