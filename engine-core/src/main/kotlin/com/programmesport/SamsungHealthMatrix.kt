package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Samsung Health → Health Connect → Programme Sport : ce qui passe, ce qui ne passe pas, et ce
 * que l'application en fait aujourd'hui.
 *
 * ## Pourquoi cette matrice est du code et pas seulement un document
 *
 * Elle répond à une question de produit qui revient à chaque cycle — « faut-il une intégration
 * Samsung directe, ou Health Connect suffit-il ? » — et la réponse dépend de faits qui changent.
 * Écrite en données, elle est testée, affichable dans l'application, et une ligne qui devient
 * fausse se corrige à un endroit.
 *
 * ## Provenance de ces lignes, et ce qu'elles ne sont pas
 *
 * Elles viennent d'une recherche menée pendant ce cycle sur la documentation Samsung et
 * Android, et **aucune n'a été vérifiée sur un appareil** : `developer.samsung.com` et
 * `dl.google.com` sont hors de la politique d'égress de l'environnement de développement, donc
 * ni le SDK ni sa documentation n'y sont joignables directement. [verifiedOnDevice] le dit
 * pour chaque ligne, et la recette physique est ce qui peut le changer.
 *
 * C'est la même règle que pour les modèles locaux : une information non vérifiée reste
 * étiquetée comme telle plutôt que d'être présentée comme un fait mesuré.
 */
@Serializable
enum class SamsungBridge(val label: String) {
    /** Passe par Health Connect, et l'application la lit déjà. */
    VIA_HEALTH_CONNECT_USED("via Health Connect · lue par l'application"),

    /** Passe par Health Connect, mais l'application ne la lit pas encore. */
    VIA_HEALTH_CONNECT_UNUSED("via Health Connect · non lue aujourd'hui"),

    /** Reste dans Samsung Health : Health Connect ne l'expose pas. */
    SAMSUNG_ONLY("Samsung Health seulement"),
}

@Serializable
data class SamsungDataLine(
    val id: String,
    val label: String,
    val bridge: SamsungBridge,
    /** La catégorie de l'application qui la porte, ou `null` si aucune ne la porte encore. */
    val categoryName: String? = null,
    /** Différence de finesse entre la source d'origine et ce qui arrive. Jamais inventée. */
    val granularity: String = "",
    /** Ce que cette ligne apporterait à Programme Sport. Vide si rien de clair. */
    val value: String = "",
    /** Vrai seulement une fois constaté sur un appareil. Faux tant que ce n'est pas le cas. */
    val verifiedOnDevice: Boolean = false,
) {
    val category: HealthCategory?
        get() = HealthCategory.entries.firstOrNull { it.name == categoryName }
}

object SamsungHealthMatrix {

    /** Le paquet de l'application Samsung Health, déjà utilisé par [HealthSourcePriority]. */
    const val PACKAGE = HealthSourcePriority.SAMSUNG

    val lines: List<SamsungDataLine> = listOf(
        SamsungDataLine("steps", "Pas quotidiens", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.STEPS.name,
            granularity = "Agrégat journalier côté application ; Health Connect expose aussi des intervalles fins.",
            value = "Charge quotidienne et contexte d'activité hors séance."),
        SamsungDataLine("sleep", "Sommeil et stades", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.SLEEP.name,
            granularity = "Durée totale par journée côté application ; les stades existent dans Health Connect et ne sont pas lus.",
            value = "Récupération : la variable la plus demandée par la recette."),
        SamsungDataLine("exercise", "Séances sportives", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.EXERCISE.name,
            granularity = "Séance, sport, durée. Le tracé GPS n'est pas lu aujourd'hui.",
            value = "Historique d'entraînement importé sans saisie."),
        SamsungDataLine("resting_hr", "Fréquence cardiaque au repos", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.RESTING_HEART_RATE.name,
            value = "Tendance de fatigue et de forme."),
        SamsungDataLine("hrv", "Variabilité cardiaque (RMSSD)", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.HRV.name,
            value = "Récupération, complément direct du sommeil."),
        SamsungDataLine("weight", "Poids", SamsungBridge.VIA_HEALTH_CONNECT_USED,
            HealthCategory.WEIGHT.name,
            value = "Mesures corporelles, et base des charges relatives."),

        SamsungDataLine("body_composition", "Composition corporelle (masse grasse, eau, masse maigre)",
            SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            granularity = "Exposée par Health Connect ; l'application n'a pas encore de catégorie pour elle.",
            value = "Le sujet Boditrax : les mesures de composition ont déjà un pont, il reste à le lire."),
        SamsungDataLine("skin_temperature", "Température cutanée", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            granularity = "Exposée par Health Connect.",
            value = "Signal de récupération et d'état inhabituel."),
        SamsungDataLine("spo2", "Saturation en oxygène", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            value = "Contexte de récupération ; intérêt sportif limité au quotidien."),
        SamsungDataLine("calories", "Calories actives et totales", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            granularity = "Estimation de l'appareil, pas une mesure. À traiter comme telle.",
            value = "Faible : le moteur raisonne en charge, pas en calories."),
        SamsungDataLine("distance", "Distance quotidienne", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            value = "Redondant avec les séances pour l'usage actuel."),
        SamsungDataLine("floors", "Étages montés", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            value = "Faible."),
        SamsungDataLine("blood_pressure", "Tension artérielle", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED,
            value = "Hors du périmètre sportif ; donnée médicale, à ne pas interpréter."),
        SamsungDataLine("hydration", "Hydratation", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED),
        SamsungDataLine("nutrition", "Nutrition", SamsungBridge.VIA_HEALTH_CONNECT_UNUSED),

        SamsungDataLine("stress", "Score de stress", SamsungBridge.SAMSUNG_ONLY,
            granularity = "Calculé par Samsung, non exposé à Health Connect.",
            value = "Récupération : ce que Health Connect ne peut pas donner."),
        SamsungDataLine("vo2max", "VO2 max estimée", SamsungBridge.SAMSUNG_ONLY,
            granularity = "Estimation Samsung, non exposée à Health Connect.",
            value = "Repère d'endurance, comparable dans le temps sur le même appareil."),
        SamsungDataLine("ecg", "ECG", SamsungBridge.SAMSUNG_ONLY,
            value = "Aucun : donnée médicale, hors du rôle de cette application."),
        SamsungDataLine("cycle_prediction", "Prédictions de cycle", SamsungBridge.SAMSUNG_ONLY,
            value = "Aucun pour ce produit."),
    )

    /** Ce qu'une intégration directe apporterait réellement, et rien d'autre. */
    fun samsungOnly(): List<SamsungDataLine> = lines.filter { it.bridge == SamsungBridge.SAMSUNG_ONLY }

    /** Déjà lu : la part que Health Connect couvre aujourd'hui. */
    fun alreadyRead(): List<SamsungDataLine> =
        lines.filter { it.bridge == SamsungBridge.VIA_HEALTH_CONNECT_USED }

    /** Accessible sans rien demander à Samsung, et pourtant pas encore lu. */
    fun reachableWithoutSamsung(): List<SamsungDataLine> =
        lines.filter { it.bridge == SamsungBridge.VIA_HEALTH_CONNECT_UNUSED }

    /**
     * La conclusion que ces lignes portent, en une phrase, pour l'écran comme pour la
     * passation : l'essentiel passe déjà par Health Connect, et ce qui n'y passe pas a une
     * valeur sportive réelle mais étroite.
     */
    fun verdict(): String =
        "Sur ${lines.size} familles de données, ${alreadyRead().size} sont déjà lues via " +
            "Health Connect, ${reachableWithoutSamsung().size} y sont accessibles sans rien " +
            "demander à Samsung, et ${samsungOnly().size} n'existent que dans Samsung Health. " +
            "Une intégration directe ne se justifie que par ces dernières."

    /** Aucune ligne n'est confirmée tant qu'elle ne l'a pas été sur un appareil. */
    fun unverified(): List<SamsungDataLine> = lines.filterNot { it.verifiedOnDevice }
}
