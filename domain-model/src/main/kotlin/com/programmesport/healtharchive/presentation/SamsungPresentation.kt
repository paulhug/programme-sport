package com.programmesport.healtharchive.presentation

import com.programmesport.healtharchive.RawHealthRecord
import java.time.ZoneId
import kotlinx.serialization.json.*

/** Human labels over the already persisted SDK 1.1.0 projection. Unknown fields remain visible as unknown. */
object SamsungPresentation {
    val sports: Map<String, String> = """
UNDEFINED=Sport non renseigné
OTHER=Autre sport
WALKING=Marche
RUNNING=Course à pied
STAIR_CLIMBING=Montée d’escaliers
TRACK_RUNNING=Course sur piste
BASEBALL=Baseball
SOFTBALL=Softball
CRICKET=Cricket
GOLF=Golf
BOWLING=Bowling
HOCKEY=Hockey
RUGBY=Rugby
BASKETBALL=Basket-ball
SOCCER=Football
HANDBALL=Handball
AMERICAN_FOOTBALL=Football américain
VOLLEYBALL=Volley-ball
BEACH_VOLLEYBALL=Beach-volley
SQUASH=Squash
TENNIS=Tennis
BADMINTON=Badminton
TABLE_TENNIS=Tennis de table
RACQUETBALL=Racquetball
BOXING=Boxe
MARTIAL_ARTS=Arts martiaux
BALLET=Danse classique
DANCING=Danse
BALLROOM_DANCING=Danse de salon
PILATES=Pilates
YOGA=Yoga
STRETCHING=Étirements
JUMP_ROPE=Corde à sauter
HULA_HOOPING=Hula-hoop
PUSH_UPS=Pompes
PULL_UPS=Tractions
SIT_UPS=Redressements du buste
CIRCUIT_TRAINING=Entraînement en circuit
MOUNTAIN_CLIMBERS=Mountain climbers
JUMPING_JACKS=Sauts avec écart
BURPEES=Burpees
BENCH_PRESS=Développé couché
SQUATS=Squats
LUNGES=Fentes
LEG_PRESSES=Presse à cuisses
LEG_EXTENSIONS=Extensions des jambes
LEG_CURLS=Flexions des jambes
BACK_EXTENSIONS=Extensions du dos
LAT_PULLDOWNS=Tirage vertical
DEADLIFTS=Soulevé de terre
SHOULDER_PRESSES=Développé épaules
FRONT_RAISES=Élévations frontales
LATERAL_RAISES=Élévations latérales
CRUNCH=Crunchs
LEG_RAISES=Relevés de jambes
PLANK=Gainage
ARM_CURLS=Flexions des bras
ARM_EXTENSIONS=Extensions des bras
SKATERS=Sauts du patineur
HIGH_KNEES=Montées de genoux
INLINE_SKATING=Roller en ligne
HANG_GLIDING=Deltaplane
ARCHERY=Tir à l’arc
HORSEBACK_RIDING=Équitation
BIKING=Vélo
FLYING_DISC=Disque volant
ROLLER_SKATING=Patin à roulettes
AEROBICS=Aérobic
HIKING=Randonnée
ROCK_CLIMBING=Escalade
BACKPACKING=Randonnée avec sac
MOUNTAIN_BIKING=VTT
ORIENTEERING=Course d’orientation
POOL_SWIMMING=Natation en piscine
AQUA_AEROBICS=Aquagym
CANOEING=Canoë
SAILING=Voile
SCUBA_DIVING=Plongée sous-marine
SNORKELING=Randonnée palmée
KAYAKING=Kayak
KITESURFING=Kitesurf
RAFTING=Rafting
ROWING=Aviron
WINDSURFING=Planche à voile
YACHTING=Navigation de plaisance
WATER_SKIING=Ski nautique
STEP_MACHINE=Stepper
WEIGHT_MACHINE=Musculation sur machine
STATIONARY_BIKING=Vélo d’intérieur
ROWING_MACHINE=Rameur
TREADMILL=Tapis de course
ELLIPTICAL=Vélo elliptique
STAIR_CLIMBING_MACHINE=Escalier mécanique de sport
CROSS_COUNTRY_SKIING=Ski de fond
SKIING=Ski
ICE_DANCING=Danse sur glace
ICE_SKATING=Patinage sur glace
ICE_HOCKEY=Hockey sur glace
SNOWBOARDING=Snowboard
ALPINE_SKIING=Ski alpin
SNOWSHOEING=Raquettes à neige
TRIATHLON=Triathlon
DUATHLON=Duathlon
AQUATHLON=Aquathlon
AQUABIKE=Aquabike
CROSS_TRIATHLON=Cross triathlon
CROSS_DUATHLON=Cross duathlon
BREAK=Pause
COOL_DOWN=Retour au calme
WARM_UP=Échauffement
TRANSITION=Transition
ZUMBA=Zumba
OPEN_WATER_SWIMMING=Natation en eau libre
""".trimIndent().lines().associate { it.substringBefore('=') to it.substringAfter('=') }
    private val labels = """
exerciseType=Sport
customTitle=Titre personnalisé
sessions=Séances et segments
duration=Durée
calories=Énergie dépensée
distance=Distance
count=Nombre
countType=Type de comptage
comment=Commentaire
altitudeGain=Dénivelé positif
altitudeLoss=Dénivelé négatif
maxAltitude=Altitude maximale
minAltitude=Altitude minimale
inclineDistance=Distance en montée
declineDistance=Distance en descente
maxSpeed=Vitesse maximale
meanSpeed=Vitesse moyenne
maxPower=Puissance maximale
meanPower=Puissance moyenne
maxHeartRate=FC maximale
meanHeartRate=FC moyenne
minHeartRate=FC minimale
maxCadence=Cadence maximale
meanCadence=Cadence moyenne
maxRpm=Rotation maximale
meanRpm=Rotation moyenne
maxCalorieBurnRate=Dépense énergétique maximale
meanCalorieBurnRate=Dépense énergétique moyenne
vo2Max=VO₂ max
autoDetected=Détection automatique
log=Série temporelle d’effort
swimmingLog=Détails de natation
route=Points GPS
routePolicy=Accès GPS
routeStatus=État du GPS
startTime=Début
endTime=Fin
timestamp=Horodatage
heartRate=Fréquence cardiaque
cadence=Cadence
power=Puissance
speed=Vitesse
latitude=Latitude
longitude=Longitude
altitude=Altitude
accuracy=Précision GPS
min=Minimum
max=Maximum
oxygenSaturation=SpO₂
minOxygenSaturation=SpO₂ minimale
maxOxygenSaturation=SpO₂ maximale
skinTemperature=Température cutanée
minSkinTemperature=Température cutanée minimale
maxSkinTemperature=Température cutanée maximale
bodyTemperature=Température corporelle
glucose=Glycémie
glucoseLevel=Glycémie
seriesData=Série temporelle
systolic=Pression systolique
diastolic=Pression diastolique
mean=Pression moyenne
pulseRate=Pouls
weight=Poids
height=Taille
bodyFat=Masse grasse (proportion)
skeletalMuscle=Muscle squelettique (proportion)
muscleMass=Masse musculaire (proportion)
basalMetabolicRate=Métabolisme de base
bodyFatMass=Masse grasse
fatFreeMass=Masse maigre
fatFree=Masse maigre (proportion)
skeletalMuscleMass=Masse musculaire squelettique
totalBodyWater=Eau corporelle
bodyMassIndex=IMC
energyScore=Energy Score
floor=Étages
amount=Hydratation
sleepScore=Score de sommeil
stages=Stades du sommeil
stage=Stade
poolLength=Longueur de bassin
poolLengthUnit=Unité du bassin
totalDistance=Distance totale
totalDuration=Durée totale
intervals=Intervalles
interval=Intervalle
strokeCount=Nombre de mouvements
strokeType=Nage
mealType=Type de repas
title=Titre
totalFat=Lipides
saturatedFat=Graisses saturées
polysaturatedFat=Graisses polyinsaturées
monosaturatedFat=Graisses monoinsaturées
transFat=Graisses trans
carbohydrate=Glucides
dietaryFiber=Fibres
sugar=Sucres
protein=Protéines
cholesterol=Cholestérol
sodium=Sodium
potassium=Potassium
vitaminA=Vitamine A
vitaminC=Vitamine C
calcium=Calcium
iron=Fer
value=Valeur
hrv=Variabilité de fréquence cardiaque
samples=Mesures horodatées
beatsPerMinute=Fréquence cardiaque
heartRateVariabilityMillis=HRV RMSSD
revolutionsPerMinute=Cadence de pédalage
percentage=Proportion
mass=Masse
temperature=Température
volume=Volume
energy=Énergie
time=Heure de mesure
deltas=Écarts horodatés
delta=Écart de température
baseline=Température de référence
segments=Segments
laps=Tours
length=Longueur
rate=Fréquence
velocity=Vitesse
""".trimIndent().lines().associate { canonical(it.substringBefore('=')) to it.substringAfter('=') }
    val healthConnectFamilies = mapOf(
    "ExerciseSessionRecord" to "Activités sportives","DistanceRecord" to "Distance","HeartRateRecord" to "Fréquence cardiaque",
    "SleepSessionRecord" to "Sommeil et stades","StepsRecord" to "Pas","StepsCadenceRecord" to "Cadence des pas",
    "CyclingPedalingCadenceRecord" to "Cadence de pédalage","SpeedRecord" to "Vitesse","PowerRecord" to "Puissance",
    "ElevationGainedRecord" to "Dénivelé positif","FloorsClimbedRecord" to "Étages","WeightRecord" to "Poids",
    "BodyFatRecord" to "Masse grasse (%)","LeanBodyMassRecord" to "Masse maigre","BodyWaterMassRecord" to "Eau corporelle",
    "BoneMassRecord" to "Masse osseuse","HeightRecord" to "Taille","HeartRateVariabilityRmssdRecord" to "Variabilité cardiaque",
    "RestingHeartRateRecord" to "Fréquence cardiaque au repos","OxygenSaturationRecord" to "Saturation en oxygène",
    "SkinTemperatureRecord" to "Température cutanée","BodyTemperatureRecord" to "Température corporelle",
    "BasalBodyTemperatureRecord" to "Température basale","BloodPressureRecord" to "Tension","BloodGlucoseRecord" to "Glycémie",
    "RespiratoryRateRecord" to "Respiration","Vo2MaxRecord" to "Consommation maximale d’oxygène","HydrationRecord" to "Hydratation",
    "NutritionRecord" to "Nutrition","ActiveCaloriesBurnedRecord" to "Calories actives","TotalCaloriesBurnedRecord" to "Calories totales",
    "BasalMetabolicRateRecord" to "Métabolisme basal","WheelchairPushesRecord" to "Poussées de fauteuil",
    "MindfulnessSessionRecord" to "Pleine conscience","MenstruationPeriodRecord" to "Période menstruelle",
    "MenstruationFlowRecord" to "Flux menstruel","IntermenstrualBleedingRecord" to "Saignement intermenstruel",
    "CervicalMucusRecord" to "Glaire cervicale","OvulationTestRecord" to "Test d’ovulation","SexualActivityRecord" to "Activité sexuelle"
)
    private val families = mapOf("ExerciseType" to "Séance sportive", "HeartRateType" to "Fréquence cardiaque",
        "SleepType" to "Sommeil", "BodyCompositionType" to "Composition corporelle", "BloodGlucoseType" to "Glycémie",
        "BloodOxygenType" to "SpO₂", "BloodPressureType" to "Tension", "WaterIntakeType" to "Hydratation",
        "EnergyScoreType" to "Energy Score", "SkinTemperatureType" to "Température cutanée",
        "BodyTemperatureType" to "Température corporelle", "NutritionType" to "Nutrition", "FloorsClimbedType" to "Étages",
        "ProviderAggregate" to "Total fourni par Samsung", "UserProfileObservation" to "Profil Samsung (observation)")
    private fun canonical(key: String) = key.replace("_", "").lowercase(java.util.Locale.ROOT)
    fun label(key: String): String = labels[canonical(key)] ?: "$key (champ non interprété)"
    fun sport(value: String) = sports[value] ?: "Sport non interprété ($value)"
    fun title(record: RawHealthRecord): String = if(record.key.type=="ExerciseSessionRecord")com.programmesport.healtharchive.EventProjection.hcTitle(record)
        else if(record.key.type=="SleepSessionRecord")"Sommeil" else (record.fields["EXERCISE_TYPE"] as? JsonPrimitive)?.contentOrNull?.let(::sport)
        ?: families[record.key.type] ?: healthConnectFamilies[record.key.type] ?: "${record.key.type} (type non interprété)"
    fun summary(record: RawHealthRecord): List<Pair<String, com.programmesport.healtharchive.presentation.DisplayEvidence>> {
        val sessions = record.fields["SESSIONS"] as? JsonArray ?: return emptyList()
        if (sessions.size != 1) return emptyList() // No invented totals across segments.
        val single = sessions.single() as? JsonObject ?: return emptyList()
        val names = listOf("duration", "distance", "calories", "meanHeartRate", "maxHeartRate", "meanSpeed", "maxSpeed",
            "meanCadence", "maxCadence", "meanRpm", "meanPower", "maxPower", "altitudeGain", "altitudeLoss", "minAltitude", "maxAltitude")
        return names.mapNotNull { key -> (single[key] as? JsonObject)?.let {
            TrustedHealthDisplay.quantity(record, "fields.SESSIONS[0].$key", it, (single["startTime"] as? JsonPrimitive)?.contentOrNull ?: record.time.start)?.let { e -> label(key) to e }
        } }
    }
    fun application(record: RawHealthRecord) = when (val app = record.provenance.application) {
        "com.sec.android.app.shealth" -> "Samsung Health ($app)"
        null -> "Application source non fournie"
        else -> app
    }
    fun scalar(key: String, value: JsonPrimitive, zone: ZoneId, sourceType: String?=null): String = when (canonical(key)) {
        "exercisetype" -> if(sourceType=="ExerciseSessionRecord")com.programmesport.healtharchive.EventProjection.hcSport(value.content) else sport(value.content)
        "starttime", "endtime", "timestamp", "time" -> TrustedHealthDisplay.localTime(value.content, zone)
        "routestatus" -> when(value.content) {
            "EXCLUDED_BY_POLICY" -> "GPS non demandé"
            "AUTHORIZED_READ_NULL_MEANS_NOT_RETURNED" -> "Lecture GPS autorisée ; seuls les points renvoyés figurent ci-dessous"
            else -> "Non interprété (${value.content})"
        }
        "routepolicy" -> when(value.content) {
            "EXCLUDED" -> "GPS non demandé"
            "EXPLICITLY_AUTHORIZED" -> "GPS demandé explicitement"
            else -> "Non interprété (${value.content})"
        }
        "autodetected" -> when(value.booleanOrNull) { true -> "Oui"; false -> "Non"; null -> "Non interprété (${value.content})" }
        "customtitle", "comment", "title" -> value.content
        else -> "${value.content} (valeur source non interprétée)"
    }
    fun visible(element: JsonElement) = element != JsonNull
    /** All fields remain in the complete archived envelope, including nulls, IDs, times and provenance. */
    fun technicalJson(record: RawHealthRecord): String = Json.encodeToString(RawHealthRecord.serializer(), record)
}
