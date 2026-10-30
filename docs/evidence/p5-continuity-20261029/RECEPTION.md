# Réception P5 / CW-UX27-005 — continuité du Fil

Le Fil consulte maintenant les mesures quotidiennes sur la période civile visée et les engagements déclarés au-delà des quatorze jours du Coach. **Code qualifié `ee9e1ccb0af04599081319e18e4fcdd3c7a2345c`** ; [campagne 40986502802](https://github.com/paulhug/programme-sport/actions/runs/40986502802). Le commit portant ce reçu est le HEAD documentaire final, sans changement du code qualifié. Branche exclusive de [#209](https://github.com/paulhug/programme-sport/pull/209), PR en brouillon, cible integration/experience-2027 ; aucun merge.

## Sources et capacités reçues

Base `1c5c8d429a2cf3338a528d8d8c6e7c2735119e45`, production antérieurement qualifiée `22eb37a5082c2a02afc4240d0747f24bfcdbfa82`. Direction Claude `ab208a6a96abd25227a1131aac3fb052b511f230` et relais CW-UX27-005 revérifiés ; aucun nouveau travail Claude/GrokBot reçu. P5 et les quatre échelles restent ceux de FIL-DU-TEMPS-P5.md : Années représente les mois serrés, donc la bande lit le seau réel, sans supposer une année complète.

Santé : sommeil fourni, FC de repos, pas et VFC lorsqu’interprétables par les moteurs existants. Découverte compacte puis lecteur d’agrégats existant, sans second lecteur, copie d’échantillons ou cache global de nouvelles observations. Les références repos/VFC canoniques sont aussi sondées : le catalogue fin échantillonné n’est pas une preuve d’absence. Les sondes réellement vides ne remplacent pas les caches utiles.

Les valeurs quotidiennes conservent leur dernière référence, date, unité, compte et source ; une moyenne n’est pas inventée. Les pas conservent leur preuve d’intervalles et leurs réserves dans les projections mensuelles chiffrées existantes. Un doublon reste non vérifié après cache et réouverture. Un intervalle commencé avant la fenêtre ne devient pas une quantité par jour : la source reste visible, les jours restent inconnus et le statut le dit. Aucun prorata ou zéro inventé.

Lecture hors thread principal ; cinq années au maximum par requête, 16 384 emplacements, deux pages/deux MiB encodés dans le lecteur existant. Les fenêtres sont semi-ouvertes, en instants issus des jours civils et du fuseau demandé. Correction, exclusion, suppression et fermeture/réouverture invalident la lecture ; les mutations refusées ne notifient pas un succès. Le consentement local manque : aucune ouverture passive ni requête de la bande. Reçus avant/après sur l’ensemble des métriques ; résultat incomplet ou modifié refusé en entier. Les écritures dérivées ne déclenchent pas de boucle d’invalidation.

Futur : option commitmentsOnly déjà implémentée dans SportPlanner, sans réécrire récurrences, exceptions ou résolution des heures civiles. Horizon 1..1 096 jours, 32 engagements actifs et 1 024 exceptions au maximum ; dépassement = refus entier de la lecture longue, sans troncature, planning court conservé. Propositions Coach limitées à leur horizon existant, séances adoptées et non adoptées distinctes, annulations retirées, heures indéterminables non inventées, périodes inconnues dans le brouillard. La consultation n’écrit ni journal ni engagement.

Le défaut du cours déplacé hors du planning court est reproduit : neuf tests JVM dont un rouge, puis même test vert après une ligne de correction. L’événement garde son identité et sa date effective, sans double entre lecture courte et longue. [MOVE-REPRODUCTION.json](MOVE-REPRODUCTION.json) et XML avant/après conservent les empreintes et la portée de cette reproduction contrôlée.

## Résultats réellement exécutés au code qualifié

| Niveau | Résultat |
|---|---:|
| JVM moteur, récurrences / exceptions / DST | 26 |
| JVM modèle du Fil et axes, cinq ans / 2 000 activités / quatre échelles | 11 |
| Robolectric Santé, cache, consentement, fenêtres, journal et restauration | 31 |
| **Total hôte CI** | **68**, zéro échec/erreur/ignoré |
| **Instrumentation P5 native exécutée** | **1/1**, zéro échec/ignoré |
| Contrats C0 documentaires | 78 tests Python |
| Contrats simulés du banc | 108 tests Python, aucune preuve Android |

Les suites, noms de cas, empreintes JUnit, APK et environnement exacts sont dans [VALIDATION.json](VALIDATION.json). Les sources de tests non sélectionnés sont seulement compilées ; l’APK de tests bibliothèque est construite mais pas exécutée par ce scénario. Les huit anciennes instrumentations ne sont pas rejouées ni renommées.

L’instrumentation API34/KVM utilise le vrai stockage SQLCipher/Keystore et l’Activity : cinq ans de données synthétiques, deux producteurs de pas et trois références quotidiennes complémentaires, 2 000 activités, cours récurrent, quatre échelles, lecture à deux mois, configuration texte 200 %, paysage et recréation, identité de journal conservée, fermeture/réouverture de l’archive, suppression et état de consentement local. Son résultat ne constitue pas une validation du service TalkBack ou d’un Galaxy. Les détails de chaque assertion restent dans le test nommé du reçu ; aucun parcours non exécuté n’est crédité.

## Mesures et limites de comparaison

Fixture hôte quotidienne : **1827 jours**, deux sources, jours absents et vrais zéros séparés. Première lecture **3412 ms**, chaude **406 ms**, nouvelle instance de lecteur **1441 ms** ; réouverture sans lecture de chunks sources vérifiée. Framework SQLite/Robolectric, pas SQLCipher/ART. La nouvelle instance de lecteur n’est pas une réouverture de processus ou un cache OS froid.

Sur 2 000 activités en cinq ans : préparation commune des événements **45.373 ms**, puis scènes :

| Échelle | Calcul après préparation commune | Seaux |
|---|---:|---:|
| DAYS | 128.880 ms | 1834 |
| WEEKS | 46.028 ms | 268 |
| MONTHS | 33.878 ms | 65 |
| YEARS | 30.947 ms | 72 |

Temps HotSpot d’une exécution, sans seuil fragile dans les assertions ; pas une mesure S21+ ni des images par seconde au glisser. Aucun pourcentage d’accélération comparant l’ancienne fenêtre de sept jours à cinq ans. Aucun transfert du benchmark SQLCipher million de points précédent au nouveau SHA. Les plafonds de mémoire et cardinalités sont contrôlés ; aucun pic RAM absolu n’est revendiqué. [HOST-PERFORMANCE.json](HOST-PERFORMANCE.json) conserve les valeurs extraites des XML.

Les temps natifs cold/warm ne sont pas exportés par le reçu : le println dédié n’apparaît pas dans le journal reçu. Les 472 674 ms du cas complet comprennent préparation de l’archive et du journal, lectures, navigation et nettoyage ; ce n’est pas une latence de lecture Santé. [NATIVE-PERFORMANCE.json](NATIVE-PERFORMANCE.json) conserve cette limite, sans inventer de mesure.

## Production et garanties

**11 fichiers main modifiés, 1361 identiques** ; 1372 → 1372 fichiers. LocalStore.kt et AssistantScreen.kt inchangés, anciennes corrections conservées. Formats d’archive, schémas, originaux, clés/KDF, permissions, signature et dépendances runtime identiques à la base. Les caches dérivés sont optionnels, bornés et reconstructibles ; aucun fichier source ou consentement local remplacé par le cache. Les archives Sport/Santé/Outdoor restent indépendantes.

| Fichier reçu | SHA-256 |
|---|---|
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricPersistentCache.kt | `f660593251ad4745cce9ae4acb57b5fa79cd8bcd2d36f1e7b946db7d9daa751a` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt | `f66d61c1f14ee139be08a2fa70fdc4197dafddfa21facf63d86c6e2eab828065` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSummaryReading.kt | `9ee59ca354f53f7962d634052fbea852ad06f088cc8a4ec9d8c73cd626f3b74f` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningBinding.kt | `ce2f7e6983f4c9d6025e0d0a0d50be2d8d6e0da021cca7da329b40420db0afec` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/Timeline2027.kt | `a2ffa9c6515a7fea4d85dda6cd49729498c94ad4d1224b1f7c825ae8024d3530` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/TimelineHealthBand.kt | `15215ab4ad69fc30291aef88dcedd7562f4f392845424476101ef6bfe7a395aa` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataFiles.kt | `72802cb65b9ab52cf334b18594266af4132a8cad19d4c425f90e962d9e6c2e6a` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt | `47e82674fb7a1306d3181c5da46325cd8bd68521617c606aaaf21d7f69124627` |
| experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthDaily.kt | `99044901a6a52ec172e18fc84c54cc7f275ae0b0d87172df00061fb8d149a810` |
| experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSeries.kt | `e7c57ca36e1e1edb5dd9b02bee6ef8a453162a87afb510ff61f0faa9305ca78b` |
| experience-2027/src/main/kotlin/com/programmesport/experience/timeline/LifeTimeline.kt | `fcb03e9ba9f73e58aca53c1541d9a578983b9f6e45841fcd3737c10f6df0f267` |

Les anciens reçus Santé restent à l’octet de la base ; P5 possède un contexte séparé dans docs/le-chemin/c0/P5-RECEPTION-CONTEXT.json. C0/C1/C5 documentaires inchangés : 42 capacités, 47 M4 PROPOSED, relation candidate, cinq M6 PROXY ; runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Aucun programme préfabriqué ou aiguillage de qualité ajouté, aucune nouvelle méthode admise, #237/row non reçus. Branches sources préservées, aucune Release, APK utilisateur ou fusion main.

## Échecs conservés et réserves

Les compilations initiales refusées (callback d’annulation puis variable de découverte manquants) et les hypothèses de nouveaux tests corrigées restent archivées. Le journal brut de pas ne constituait pas une mesure quotidienne admise : aucune interprétation supplémentaire n’a été activée. L’intervalle long ne pouvait pas devenir trois valeurs par jour : le contre-test exige désormais l’absence de valeurs inventées et la visibilité de sa source. Le prototype de sondes inutiles réexaminait des pages ; les assertions zéro relecture ne sont pas abaissées, le cache et le périmètre des sondes sont corrigés. Les preuves rouges ne sont pas réétiquetées en succès.

Le premier passage natif (14e07073) a échoué sur un axe de sommeil négatif créé par la marge graphique, pour une durée reçue de 900 secondes. La contre-épreuve JVM reproduit la même exception ; le correctif borne uniquement l’axe des durées à zéro. Les mesures signées conservent leurs graduations négatives. Le reçu rouge natif et les XML avant/après restent dans native-14e07073-failed/ et DURATION-REPRODUCTION.json.

Les campagnes intermédiaires conservent leurs propres SHA et limites dans leurs sous-dossiers. Les 65 tests hôte verts à 14e07073 ne qualifient ni son scénario natif échoué ni le code ee9e1ccb. La campagne intermédiaire 35efa764 a reproduit la même exception native, après 66 tests hôte verts ; ses preuves restent dans native-35efa764-failed/. La fixture native était strictement identique entre 14e07073, 35efa764 et a634ee96, corrigé pour l’axe, empreinte à l’appui. À a634ee96, les 68 tests hôte ont réussi, mais l’instrumentation a ensuite échoué dans le pilote : lecture de la sémantique Compose sur le thread principal à periodAction. Le pilote extrait maintenant l’action sur le thread de test puis l’exécute sur Main, avec toutes les assertions conservées ; aucun fichier de production supplémentaire n’est changé. Les trois invocations rouges restent des échecs et ne gonflent pas le nombre de cas qualifiés. Voir DRIVER-REPRODUCTION.json et native-a634ee96-failed/. Le manifeste du dossier permet de contrôler toutes les copies sans dépendre de l’expiration des artifacts CI.

Galaxy physique, TalkBack réel, révocation OS Health Connect/Samsung et cibles S21+ (calcul inférieur à 300 ms, glisser à 60 i/s) restent non mesurés. L’autorisation testée est celle de la lecture locale de la bande, pas une nouvelle permission fournisseur. PHANTOM-02 reste ouvert sans reproduction causale ; SEC-O2 inchangée. Les tests JVM/Robolectric de restauration ne constituent pas une restauration SQLCipher/Galaxy physique. La [recette P5 physique](RECETTE-PHYSIQUE.md) distingue lectures du journal habituel et écritures uniquement sur un profil de test isolé. Clair/sombre, largeur 360 dp et mouvement réduit ne reçoivent pas de nouveau verdict matériel dans cette campagne ; la présentation existante n’est pas remaniée.

Les deux raccords suivent la direction P5. Une limite de présentation existante reste volontairement conservée : LifeTimeline.scene borne le passé par les faits sportifs et un minimum de 13/49/150/330 jours selon l’échelle. La bande sait lire cinq années, mais des données Santé plus anciennes que cette plage, sans fait sportif contemporain, n’étendent pas à elles seules la rivière. La campagne cinq ans comporte bien un journal sportif de cinq ans ; elle ne prouve pas ce cas « Santé seule ».

**Question réservée à Claude :** la plage navigable doit-elle aussi commencer à la première donnée Santé autorisée lorsqu’elle précède le premier fait sportif, et comment l’exprimer avec le héros « Ton fil commence aujourd’hui » d’un journal vide ? La règle de vérité P5 définit actuellement les faits comme activités observées, tests et douleurs ; cette réception ne change ni ces faits ni le héros. Les décisions esthétiques, admissions ontologiques/M4 et ouverture C2 restent exclusivement à Claude.

[Commandes de reproduction](REPRODUCTION.md) · [Manifeste SHA-256](MANIFEST-SHA256.json). Aucun fichier de production ne diffère d’a634ee96 ; le correctif ultérieur porte sur le pilote de test. Les empreintes des onze fichiers reçus ci-dessus correspondent au code effectivement instrumenté.

Une capture JUnit contient un espace final dans un avertissement Robolectric « A resource failed to call close ». Son XML original et son empreinte sont conservés ; le contrôle d’espaces exclut uniquement ce fichier généré, aucun fichier de production. [EVIDENCE-INTEGRITY.json](EVIDENCE-INTEGRITY.json) conserve l’exception de contrôle ; le test reste exécuté et vert, sans masquer l’avertissement.
