# Matrice API Samsung / Health Connect — 2 octobre 2026

> **Intégration après 0.43 :** le SDK est maintenant raccordé à Android sur `chatgpt/samsung-health-android-043`. L’état courant et les preuves sont dans [INTEGRATION-043.md](INTEGRATION-043.md). Les mentions « à raccorder / après 0.43 / hors Gradle » ci-dessous décrivent le WIP historique et ne constituent plus un motif de report. Aucune lecture Galaxy n’est revendiquée.

**Toutes les lignes : aucune recette Galaxy.** La présence dans une API ne prouve ni une mesure par le téléphone/la montre, ni son transfert Samsung → Health Connect.

Cette revue remplace les hypothèses santé historiques pour ce chantier. Les fichiers historiques restent inchangés pendant le cycle Claude. Le détail structuré (permissions, champs, unités, horodatages, provenance, restrictions, niveau de preuve) est dans [DATA-MATRIX.json](DATA-MATRIX.json).

## Versions et conventions

- Samsung : Data SDK **1.1.0**, publication 12 mars 2026 ; Samsung Health ≥ 6.30.2, Android ≥ 10, Java ≥ 17, pas d’émulateur. Application cible du dépôt : Android ≥ 14.
- Health Connect : **1.1.0 stable** utilisée par le dépôt ; **1.2.0-alpha06** publiée le 26 août 2026 inventoriée sans mise à niveau. La bibliothèque ne remplace pas les vérifications de fonctionnalités du fournisseur installé.
- **H-HC** : sans permission historique, limite de lecture des données d’autres applications à 30 jours avant le premier octroi ; ce n’est pas une durée de rétention. `READ_HEALTH_DATA_HISTORY` et sa feature doivent être contrôlées. Background : autorisation et feature séparées. Une permission ne recrée pas ce que Samsung n’a jamais envoyé.
- **H-SAMSUNG** : données réellement conservées par Samsung et lisibles sous autorisation. Les pages consultées ne promettent pas un horizon de plusieurs années ni une rétention universelle ; mesurer première/dernière date par famille. Les APIs de changements utilisent des fenêtres `setChangeTimeFilter`, pas les jetons HC.
- **H-FHIR** : API ressources médicales avec permissions/feature et pagination propres ; ne pas appliquer arbitrairement le protocole fitness. Historique effectivement présent à relever.
- **S-SDK** : contrat propriétaire, consentement READ par type, accès distribué soumis au processus partenaire. Mode développeur réservé au développement/test. Aucun consentement de licence donné ici.
- **Samsung compilé** : AAR fourni 1.1.0, 15 familles snapshot/changes, 20 opérations agrégées, profil et permission GPS ; source kit inactif dans l'app. Détails/tests : [SDK-ADAPTER.md](SDK-ADAPTER.md). `codeCompiled=true` pour les 25 DataTypes signifie une référence API compilée, pas 25 lecteurs de données brutes.
- **HC-C** : mapping compilé contre l’AAR officiel et lecteur snapshot isolé compilé ; non raccordé à l’application. **Inventaire** : pas de code lecteur. Les unités indiquées HC sont les unités de projection explicites, jamais une garantie de précision instrumentale.

## Health Connect : inventaire des types

| Type/API | Permission READ (préfixe android.permission.health.) | Forme | Champs / unités principaux | État |
| --- | --- | --- | --- | --- |
| [ActiveCaloriesBurned](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/ActiveCaloriesBurnedRecord) | `READ_ACTIVE_CALORIES_BURNED` | interval | energy (kcal) | HC-C |
| [BasalBodyTemperature](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BasalBodyTemperatureRecord) | `READ_BASAL_BODY_TEMPERATURE` | instant | temperature (degC), measurementLocation | HC-C |
| [BasalMetabolicRate](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BasalMetabolicRateRecord) | `READ_BASAL_METABOLIC_RATE` | instant | basalMetabolicRate (W) | HC-C |
| [BloodGlucose](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BloodGlucoseRecord) | `READ_BLOOD_GLUCOSE` | instant | level (mmol/L), specimenSource, mealType, relationToMeal | HC-C |
| [BloodPressure](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BloodPressureRecord) | `READ_BLOOD_PRESSURE` | instant | systolic (mmHg), diastolic (mmHg), bodyPosition, measurementLocation | HC-C |
| [BodyFat](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BodyFatRecord) | `READ_BODY_FAT` | instant | percentage (%) | HC-C |
| [BodyTemperature](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BodyTemperatureRecord) | `READ_BODY_TEMPERATURE` | instant | temperature (degC), measurementLocation | HC-C |
| [BodyWaterMass](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BodyWaterMassRecord) | `READ_BODY_WATER_MASS` | instant | mass (kg) | HC-C |
| [BoneMass](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/BoneMassRecord) | `READ_BONE_MASS` | instant | mass (kg) | HC-C |
| [CervicalMucus](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/CervicalMucusRecord) | `READ_CERVICAL_MUCUS` | instant | appearance, sensation | HC-C |
| [CyclingPedalingCadence](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/CyclingPedalingCadenceRecord) | `READ_EXERCISE` | series | samples | HC-C |
| [Distance](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/DistanceRecord) | `READ_DISTANCE` | interval | distance (m) | HC-C |
| [ElevationGained](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/ElevationGainedRecord) | `READ_ELEVATION_GAINED` | interval | elevation (m) | HC-C |
| [ExerciseSession](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/ExerciseSessionRecord) | `READ_EXERCISE` | interval | exerciseType, title, notes, segments, laps, exerciseRouteResult, plannedExerciseSessionId | HC-C |
| [FloorsClimbed](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/FloorsClimbedRecord) | `READ_FLOORS_CLIMBED` | interval | floors (floor) | HC-C |
| [HeartRate](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/HeartRateRecord) | `READ_HEART_RATE` | series | samples | HC-C |
| [HeartRateVariabilityRmssd](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/HeartRateVariabilityRmssdRecord) | `READ_HEART_RATE_VARIABILITY` | instant | heartRateVariabilityMillis (ms) | HC-C |
| [Height](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/HeightRecord) | `READ_HEIGHT` | instant | height (m) | HC-C |
| [Hydration](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/HydrationRecord) | `READ_HYDRATION` | interval | volume (L) | HC-C |
| [IntermenstrualBleeding](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/IntermenstrualBleedingRecord) | `READ_INTERMENSTRUAL_BLEEDING` | instant | voir schéma de ressource | HC-C |
| [LeanBodyMass](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/LeanBodyMassRecord) | `READ_LEAN_BODY_MASS` | instant | mass (kg) | HC-C |
| [MenstruationFlow](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/MenstruationFlowRecord) | `READ_MENSTRUATION` | instant | flow | HC-C |
| [MenstruationPeriod](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/MenstruationPeriodRecord) | `READ_MENSTRUATION` | interval | voir schéma de ressource | HC-C |
| [MindfulnessSession](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/MindfulnessSessionRecord) | `READ_MINDFULNESS` | interval | mindfulnessSessionType, title, notes | HC-C |
| [Nutrition](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/NutritionRecord) | `READ_NUTRITION` | interval | tous les nutriments présents, énergie kcal, masses kg, nom et type de repas ; null ≠ zéro | HC-C |
| [OvulationTest](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/OvulationTestRecord) | `READ_OVULATION_TEST` | instant | result | HC-C |
| [OxygenSaturation](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/OxygenSaturationRecord) | `READ_OXYGEN_SATURATION` | instant | percentage (%) | HC-C |
| [PlannedExerciseSession](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/PlannedExerciseSessionRecord) | `READ_PLANNED_EXERCISE` | interval | hasExplicitTime, exerciseType, completedExerciseSessionId, blocks, title, notes | Inventaire |
| [Power](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/PowerRecord) | `READ_POWER` | series | samples | HC-C |
| [RespiratoryRate](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/RespiratoryRateRecord) | `READ_RESPIRATORY_RATE` | instant | rate (breaths/min) | HC-C |
| [RestingHeartRate](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/RestingHeartRateRecord) | `READ_RESTING_HEART_RATE` | instant | beatsPerMinute (bpm) | HC-C |
| [SexualActivity](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/SexualActivityRecord) | `READ_SEXUAL_ACTIVITY` | instant | protectionUsed | HC-C |
| [SkinTemperature](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/SkinTemperatureRecord) | `READ_SKIN_TEMPERATURE` | series | deltas, baseline (degC), measurementLocation | HC-C |
| [SleepSession](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/SleepSessionRecord) | `READ_SLEEP` | interval | title, notes, stages | HC-C |
| [Speed](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/SpeedRecord) | `READ_SPEED` | series | samples | HC-C |
| [StepsCadence](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/StepsCadenceRecord) | `READ_STEPS` | series | samples | HC-C |
| [Steps](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/StepsRecord) | `READ_STEPS` | interval | count (count) | HC-C |
| [TotalCaloriesBurned](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/TotalCaloriesBurnedRecord) | `READ_TOTAL_CALORIES_BURNED` | interval | energy (kcal) | HC-C |
| [Vo2Max](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/Vo2MaxRecord) | `READ_VO` | instant | vo2MillilitersPerMinuteKilogram (mL/kg/min), measurementMethod | HC-C |
| [Weight](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/WeightRecord) | `READ_WEIGHT` | instant | weight (kg) | HC-C |
| [WheelchairPushes](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/WheelchairPushesRecord) | `READ_WHEELCHAIR_PUSHES` | interval | count (count) | HC-C |
| [ActivityIntensity](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/ActivityIntensityRecord) | `READ_ACTIVITY_INTENSITY` | interval | activityIntensityType (enum) | Inventaire |
| [Medical ALLERGIES_INTOLERANCES](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_ALLERGIES_INTOLERANCES` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical CONDITIONS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_CONDITIONS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical LABORATORY_RESULTS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_LABORATORY_RESULTS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical MEDICATIONS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_MEDICATIONS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical PERSONAL_DETAILS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_PERSONAL_DETAILS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical PRACTITIONER_DETAILS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_PRACTITIONER_DETAILS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical PREGNANCY](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_PREGNANCY` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical PROCEDURES](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_PROCEDURES` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical SOCIAL_HISTORY](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_SOCIAL_HISTORY` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical VACCINES](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_VACCINES` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical VISITS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_VISITS` | FHIR resource | voir schéma de ressource | Inventaire |
| [Medical VITAL_SIGNS](https://developer.android.com/health-and-fitness/health-connect/medical-records) | `READ_MEDICAL_DATA_VITAL_SIGNS` | FHIR resource | voir schéma de ressource | Inventaire |

## Samsung : totalité des 25 DataTypes publiés

Permission de chaque ligne : `Permission.of(DataTypes.<nom>, AccessType.READ)` ; localisation requiert `EXERCISE_LOCATION` distinctement. Les opérations agrégées ne donnent pas nécessairement accès à des enregistrements bruts.

| DataTypes / API | Forme | Champs ou agrégats exposés |
| --- | --- | --- |
| [ACTIVE_CALORIES_BURNED_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-active-calories-burned-goal-type/index.html) | aggregate | `LAST` |
| [ACTIVE_TIME_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-active-time-goal-type/index.html) | aggregate | `LAST` |
| [ACTIVITY_SUMMARY](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-activity-summary-type/index.html) | aggregate | `TOTAL_ACTIVE_CALORIES_BURNED`, `TOTAL_ACTIVE_TIME`, `TOTAL_CALORIES_BURNED`, `TOTAL_DISTANCE` |
| [BLOOD_GLUCOSE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-blood-glucose-type/index.html) | record+optional_series | `GLUCOSE_LEVEL`, `INSULIN_INJECTED`, `MEAL_STATUS`, `MEAL_TIME`, `MEASUREMENT_TYPE`, `MEDICATION_TAKEN`, `SAMPLE_SOURCE_TYPE`, `SERIES_DATA` |
| [BLOOD_OXYGEN](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-blood-oxygen-type/index.html) | record+optional_series | `MAX_OXYGEN_SATURATION`, `MIN_OXYGEN_SATURATION`, `OXYGEN_SATURATION`, `SERIES_DATA` |
| [BLOOD_PRESSURE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-blood-pressure-type/index.html) | record+optional_series | `DIASTOLIC`, `MEAN`, `MEDICATION_TAKEN`, `PULSE_RATE`, `SYSTOLIC` |
| [BODY_COMPOSITION](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-body-composition-type/index.html) | record+optional_series | `BASAL_METABOLIC_RATE`, `BODY_FAT`, `BODY_FAT_MASS`, `BODY_MASS_INDEX`, `FAT_FREE`, `FAT_FREE_MASS`, `HEIGHT`, `MUSCLE_MASS`, `SKELETAL_MUSCLE`, `SKELETAL_MUSCLE_MASS`, `TOTAL_BODY_WATER`, `WEIGHT` |
| [BODY_TEMPERATURE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-body-temperature-type/index.html) | record+optional_series | `BODY_TEMPERATURE` |
| [ENERGY_SCORE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-energy-score-type/index.html) | daily_record | `ENERGY_SCORE` |
| [EXERCISE_LOCATION](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-exercise-location-type/index.html) | permission |  |
| [EXERCISE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-exercise-type/index.html) | record+optional_series | `CUSTOM_TITLE`, `EXERCISE_TYPE`, `SESSIONS`, `TOTAL_CALORIES`, `TOTAL_DURATION` |
| [FLOORS_CLIMBED](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-floors-climbed-type/index.html) | record+optional_series | `FLOOR`, `TOTAL` |
| [HEART_RATE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-heart-rate-type/index.html) | record+optional_series | `HEART_RATE`, `MAX`, `MAX_HEART_RATE`, `MIN`, `MIN_HEART_RATE`, `SERIES_DATA` |
| [IRREGULAR_HEART_RHYTHM_NOTIFICATION](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-irregular-heart-rhythm-notification-type/index.html) | record+optional_series | `STATUS` |
| [NUTRITION_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-nutrition-goal-type/index.html) | aggregate | `LAST_CALORIES` |
| [NUTRITION](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-nutrition-type/index.html) | record+optional_series | `CALCIUM`, `CALORIES`, `CARBOHYDRATE`, `CHOLESTEROL`, `DIETARY_FIBER`, `IRON`, `MEAL_TYPE`, `MONOSATURATED_FAT`, `POLYSATURATED_FAT`, `POTASSIUM`, `PROTEIN`, `SATURATED_FAT`, `SODIUM`, `SUGAR`, `TITLE`, `TOTAL_CALORIES`, `TOTAL_FAT`, `TRANS_FAT`, `VITAMIN_A`, `VITAMIN_C` |
| [SKIN_TEMPERATURE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-skin-temperature-type/index.html) | record+optional_series | `MAX_SKIN_TEMPERATURE`, `MIN_SKIN_TEMPERATURE`, `SERIES_DATA`, `SKIN_TEMPERATURE` |
| [SLEEP_APNEA](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-sleep-apnea-type/index.html) | record+optional_series | `DETECTED_SIGN` |
| [SLEEP_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-sleep-goal-type/index.html) | aggregate | `LAST_BED_TIME`, `LAST_WAKE_UP_TIME` |
| [SLEEP](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-sleep-type/index.html) | record+optional_series | `DURATION`, `SESSIONS`, `SLEEP_SCORE`, `TOTAL_DURATION` |
| [STEPS_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-steps-goal-type/index.html) | aggregate | `LAST` |
| [STEPS](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-steps-type/index.html) | aggregate | `TOTAL` |
| [USER_PROFILE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-user-profile-data-type/index.html) | profile | `DATE_OF_BIRTH`, `GENDER`, `HEIGHT`, `NICKNAME`, `WEIGHT` |
| [WATER_INTAKE_GOAL](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-water-intake-goal-type/index.html) | aggregate | `LAST` |
| [WATER_INTAKE](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-water-intake-type/index.html) | record+optional_series | `AMOUNT`, `TOTAL` |

## Points qui demandent une lecture précise

| Famille | API vérifiée / statut | Correspondance et limites |
| --- | --- | --- |
| Séances / type / durée / distance | `ExerciseType.SESSIONS` → `ExerciseSession` | type, début/fin, durée active fournie, calories, distance, compte/type de compte, titre/commentaire ; HC durée écoulée et segments ≠ durée Samsung ; pas de distance incluse dans `ExerciseSessionRecord` 1.1.0. |
| Cadence / puissance / vitesse / FC fines | `ExerciseSession.log` → `ExerciseLog.timestamp, cadence, power, speed, heartRate, count` | cadence mouvements/min, puissance W, vitesse m/s, FC bpm ; `count` ne doit pas devenir automatiquement un nombre de pas. HC `StepsCadenceRecord`, `CyclingPedalingCadenceRecord`, `PowerRecord`, `SpeedRecord`, `HeartRateRecord` sont des séries distinctes ; rattachement à séance à justifier. |
| Résumés séance | `ExerciseSession.meanHeartRate/minHeartRate/maxHeartRate`, mean/maxCadence, mean/maxPower, mean/maxSpeed, mean/maxRpm | conserver les agrégats fournisseur séparément des agrégats calculés depuis les séries ; ne pas combler un champ manquant avec une moyenne inventée. |
| Altitude / dénivelé / GPS | `ExerciseSession.route` → `ExerciseLocation.timestamp, latitude, longitude, altitude, accuracy` ; altitudeGain/Loss, min/maxAltitude, incline/declineDistance | WGS84 ; précision et unité des champs GPS selon référence, valeurs absentes conservées ; HC route avec consentement spécifique, altitude et précisions horizontale/verticale en m ; `ElevationGainedRecord` distinct. Le lecteur HC WIP exclut les routes ; Samsung les exclut par défaut, avec choix explicite et permission GPS séparée pour les inclure. |
| VO₂ max | `ExerciseSession.vo2Max` ; HC `Vo2MaxRecord` | HC en mL/kg/min et méthode ; unité du champ Samsung à confirmer avec la référence de champ / SDK, jamais présumée depuis HC. Ancienne affirmation « Samsung seulement » fausse. |
| Technique course avancée | oscillation verticale, contact au sol, longueur de foulée, asymétrie | aucun champ identifié dans les références Data SDK 1.1.0 examinées ni les Records HC 1.1.0. Non confirmé accessible ; ne pas fabriquer. Le rapport vitesse/cadence, avec unités cohérentes et distinction pas/foulée, peut produire une estimation explicitement dérivée, pas une mesure de foulée. |
| Natation | `ExerciseSession.swimmingLog`, `SwimmingLog.swimmingIntervals`, `SwimmingInterval` | intervalles et informations de nage ; champs inventoriés et mappés ; distance totale de SwimmingLog conservée avec unité non vérifiée. |
| Sommeil | `SleepType.DURATION,SESSIONS,SLEEP_SCORE` ; `SleepSession.stages` | minutes dans spécification Samsung ; conserver les instants des stades. HC stages conservés dans ce WIP ; pas de Sleep Score HC standard. |
| Sommeil associé | `readAssociatedData`, `SleepType.Associates` | SpO₂ et température cutanée associées : garder identifiant de relation, pas seulement chevauchement horaire. |
| HRV / FC repos | HC `HeartRateVariabilityRmssdRecord`, `RestingHeartRateRecord` | API HC oui ; export Samsung réel non vérifié. Aucun DataType Samsung indépendant HRV/FC repos identifié. Ne pas assimiler FC minimum à FC repos, ni Energy Score à HRV. |
| Energy Score / stress | `EnergyScoreType.ENERGY_SCORE` est documenté ; stress non trouvé | Energy Score quotidien fournisseur 0–100 ; Instant de début du jour + zoneOffset, filtre LocalDate, pas causalité. Ancienne matrice promettait le stress à tort sans identifier une API. |
| Composition | `BodyCompositionType` | graisse % et kg ; masse maigre % et kg ; `MUSCLE_MASS` et `SKELETAL_MUSCLE` sont des pourcentages ; `SKELETAL_MUSCLE_MASS` kg ; eau totale L, HC eau corporelle kg : pas de conversion silencieuse. BMR Samsung kcal/j vs HC Power W. BMI Samsung calculé par Samsung. |
| Température cutanée | Samsung valeur absolue et séries en °C ; HC baseline + deltas | conserver référence et delta, jamais convertir un delta en température absolue si baseline absente. |
| Glycémie | Samsung `BloodGlucoseType.SERIES_DATA` + contexts repas/médicament/insuline ; HC `BloodGlucoseRecord` | Samsung peut exposer une série continue ; HC scalaire avec contexte. Disponibilité capteur/import à confirmer, rien écarté pour « inutilité ». |
| ECG / événements Health Monitor | `IRREGULAR_HEART_RHYTHM_NOTIFICATION.STATUS`, `SLEEP_APNEA.DETECTED_SIGN` | événements/résultats exposés ≠ signal ECG brut ; forme d’onde ECG non identifiée dans ce SDK ; région, Watch, Health Monitor et mesures effectives à vérifier. |
| Prédictions cycle / métriques Samsung nouvelles | pas de DataType identifié pour stress, prédiction cycle, AGEs, antioxydants, charge vasculaire | pas d’affirmation d’impossibilité universelle : simplement non exposé dans le catalogue public vérifié ici. HC données de cycle brutes sont inventoriées. |
| Intensité activité / musculation enrichie | HC 1.2.0-alpha06 `ActivityIntensityRecord`, `ExerciseSessionRecord.rateOfPerceivedExertion`, `ExerciseSegment.weight,setIndex,rateOfPerceivedExertion` | supplément réel à suivre ; non compilé dans ce chantier 1.1.0. Aucune dépendance alpha ajoutée. |

## Entrées Samsung imbriquées : inventaire des propriétés

- [exercise-session](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/index.html) : `altitudeGain`, `altitudeLoss`, `autoDetected`, `calories`, `comment`, `count`, `countType`, `customTitle`, `declineDistance`, `distance`, `duration`, `endTime`, `exerciseType`, `inclineDistance`, `log`, `maxAltitude`, `maxCadence`, `maxCalorieBurnRate`, `maxHeartRate`, `maxPower`, `maxRpm`, `maxSpeed`, `meanCadence`, `meanCalorieBurnRate`, `meanHeartRate`, `meanPower`, `meanRpm`, `meanSpeed`, `minAltitude`, `minHeartRate`, `route`, `startTime`, `swimmingLog`, `vo2Max`.
- [exercise-log](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-log/index.html) : `cadence`, `count`, `heartRate`, `power`, `speed`, `timestamp`.
- [exercise-location](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-location/index.html) : `accuracy`, `altitude`, `latitude`, `longitude`, `timestamp`.
- [heart-rate](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-heart-rate/index.html) : `endTime`, `heartRate`, `max`, `min`, `startTime`.
- [oxygen-saturation](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-oxygen-saturation/index.html) : `endTime`, `max`, `min`, `oxygenSaturation`, `startTime`.
- [sleep-session](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-sleep-session/index.html) : `duration`, `endTime`, `stages`, `startTime`.
- [skin-temperature](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-skin-temperature/index.html) : `endTime`, `max`, `min`, `skinTemperature`, `startTime`.
- [swimming-log](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-swimming-log/index.html) : `poolLength`, `poolLengthUnit`, `swimmingIntervals`, `totalDistance`, `totalDuration`.
- [swimming-interval](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-swimming-log/-swimming-interval/index.html) : `duration`, `interval`, `strokeCount`, `strokeType`.

`autoDetected: Boolean?` est confirmé par l'AAR et sa [référence dédiée](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/auto-detected.html). Les débits de calories et VO₂ max restent sans unité normalisée faute de précision sur les pages consultées.

## Preuves et vérifications restantes

Les correspondances Samsung↔HC sont sémantiques. Seule la recette doit confirmer les mêmes événements, valeurs, unités, pertes, origines et retards. La redondance n’autorise pas une fusion automatique. Les compteurs quotidiens provenant d’origines différentes ne se somment pas sans politique explicite.

Sources générales : [release Samsung](https://developer.samsung.com/health/data/release-note.html), [processus/SDK](https://developer.samsung.com/health/data/process.html), [versions HC](https://developer.android.com/jetpack/androidx/releases/health-connect), [historique HC](https://developer.android.com/health-and-fitness/health-connect/read-data), [changements HC](https://developer.android.com/health-and-fitness/health-connect/sync-data). Chaque ligne du JSON référence son API officielle.
