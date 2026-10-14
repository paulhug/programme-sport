package com.programmesport.experience.health

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Le brief Santé (recette Galaxy 0.46, WC-G46-HEALTH-01) : quelques phrases écrites, datées, qui
 * suivent l'heure — le matin la nuit et le cœur, l'après-midi le mouvement en cours, le soir la
 * journée — et les séances récentes. Il ne lit que la scène d'accueil déjà composée (faits sourcés,
 * changements démontrables, silences) : **aucun calcul nouveau, aucun score, aucune cause, aucun
 * diagnostic**. Au plus une ouverture vers une lecture (vos nuits, votre récupération) ou une séance
 * douce existante, toujours facultative ; rien quand les faits ne la soutiennent pas.
 */
enum class BriefMoment(val titleFr: String) { MORNING("Ce matin"), AFTERNOON("Cet après-midi"), EVENING("Ce soir") }

/** Une séance d'entraînement terminée récemment, lue dans le journal de l'application. */
data class TrainingFact(val nameFr: String, val endedAt: Instant, val durationFr: String)

data class BriefLine(val textFr: String, val family: HealthFamily?)

enum class BriefOpening { SLEEP, RECOVERY, MOBILITY }

data class BriefSuggestion(val textFr: String, val actionFr: String, val opening: BriefOpening)

data class HealthBriefScene(
    val moment: BriefMoment,
    val titleFr: String,
    /** « samedi 11 octobre, 10:00 » : un brief est daté, il vieillit. */
    val datedFr: String,
    val lines: List<BriefLine>,
    val suggestion: BriefSuggestion?,
    /** Sur quoi il repose, et ce qui manque. */
    val basisFr: String,
    val boundaryFr: String,
)

object HealthBrief {
    private val STAMP = DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm", Locale.FRENCH)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    /** Phrase de l'accueil répétée à chaque écart : dite une fois, dans la base du brief. */
    private const val UNUSUAL = " Inhabituel pour vous, sans autre conclusion."
    const val BOUNDARY_FR = "Une lecture de vos données reçues, pas un avis médical. En cas de doute sur votre santé, parlez-en à un professionnel."

    fun moment(now: ZonedDateTime): BriefMoment = when (now.hour) {
        in 4..11 -> BriefMoment.MORNING
        in 12..17 -> BriefMoment.AFTERNOON
        else -> BriefMoment.EVENING
    }

    /** `null` : rien de reçu, ou lecture limitée — l'accueil dit déjà pourquoi, le brief ne répète pas. */
    fun scene(home: HealthHomeScene, training: List<TrainingFact>, now: ZonedDateTime, zone: ZoneId): HealthBriefScene? {
        if (home.emptyFr != null || home.limitedFr != null) return null
        val at = now.withZoneSameInstant(zone)
        val moment = moment(at)
        val night = home.objects.filterIsInstance<HomeObject.Night>().firstOrNull()
        val heart = home.objects.filterIsInstance<HomeObject.Heart>().firstOrNull()
        val move = home.objects.filterIsInstance<HomeObject.Movement>().firstOrNull()
        val recent = training.filter { !it.endedAt.isAfter(at.toInstant()) && java.time.Duration.between(it.endedAt, at.toInstant()).toHours() < 36 }
            .sortedByDescending { it.endedAt }

        // Un changement démontrable qui porte sur la même série rejoint sa ligne au lieu d'être répété.
        fun changeOf(key: SeriesKey?) = home.changes.firstOrNull { key != null && it.key == key }
        val foldedNotes = mutableSetOf<HomeNote>()
        fun folded(note: HomeNote?) = note?.also { foldedNotes += it }?.let { " — " + it.textFr.substringAfter(" : ").replaceFirstChar { c -> c.lowercase() }.removeSuffix(".") } ?: ""
        fun nightLine() = night?.let { n ->
            val what = n.night.providedFr?.let { "$it de sommeil fournies" } ?: "une nuit reçue, sans durée fournie"
            val change = home.changes.firstOrNull { it.nightId == n.night.id }
            BriefLine("${n.whenFr} : $what (${n.night.titleFr.lowercase(Locale.FRENCH)})${folded(change)}.", HealthFamily.SLEEP)
        }
        fun stepsChange() = move?.days?.key?.let(::changeOf)
        fun heartLine() = heart?.resting?.let { r ->
            BriefLine("FC au repos ${r.valueFr}, ${r.whenFr} (${r.sourceFr.substringBefore(" · ")})${folded(changeOf(r.key))}.", HealthFamily.CARDIO)
        }
        fun stepsLine() = move?.today?.let { d -> BriefLine("${d.valueFr} reçus aujourd’hui" + (if (moment == BriefMoment.EVENING) "" else ", journée en cours") + "${folded(stepsChange())}.", HealthFamily.ACTIVITY) }
        fun sessionLine() = recent.firstOrNull()?.let { s ->
            val day = s.endedAt.atZone(zone).toLocalDate()
            val whenFr = when (day) { at.toLocalDate() -> "aujourd’hui à ${TIME.format(s.endedAt.atZone(zone))}"; at.toLocalDate().minusDays(1) -> "hier"; else -> "récemment" }
            BriefLine("Séance « ${s.nameFr} » terminée $whenFr, ${s.durationFr}.", null)
        } ?: move?.lastSession?.takeIf { it.whenFr.startsWith("aujourd") || it.whenFr.startsWith("hier") }?.let { s ->
            BriefLine("Activité reçue : ${s.titleFr}, ${s.whenFr}, ${s.durationFr}.", HealthFamily.ACTIVITY)
        }
        val ordered = when (moment) {
            BriefMoment.MORNING -> listOf(nightLine(), heartLine(), sessionLine())
            BriefMoment.AFTERNOON -> listOf(stepsLine(), sessionLine(), nightLine())
            BriefMoment.EVENING -> listOf(stepsLine(), sessionLine(), heartLine())
        }.filterNotNull()
        // Ce qui a changé, tel que l'accueil le démontre : ce qui n'a pas rejoint une ligne (au plus deux), puis rien d'autre.
        val changes = home.changes.filter { it !in foldedNotes }.take(2).map { n -> BriefLine(if (" : " in n.textFr) n.textFr.substringBefore(" : ") + " : " + n.textFr.substringAfter(" : ").replaceFirstChar { it.lowercase() } else n.textFr, n.family) }
        val lines = (ordered + changes).ifEmpty { listOf(BriefLine("Rien de nouveau reçu depuis la dernière lecture.", null)) }
            .map { it.copy(textFr = it.textFr.replace(UNUSUAL, "").replace('\'', '’')) }

        // Direction indifférente (plus longue ou plus courte) : le brief ne juge pas, il ouvre la lecture.
        val nightChanged = home.changes.any { it.family == HealthFamily.SLEEP }
        val heartChanged = home.changes.any { it.family == HealthFamily.CARDIO || it.family == HealthFamily.RECOVERY }
        val suggestion = when {
            nightChanged -> BriefSuggestion("Votre nuit sort de vos habitudes récentes.", "Voir vos nuits", BriefOpening.SLEEP)
            heartChanged -> BriefSuggestion("Un signal de récupération sort de vos habitudes récentes, sans cause connue ici.", "Voir la récupération", BriefOpening.RECOVERY)
            recent.isNotEmpty() && moment != BriefMoment.MORNING ->
                BriefSuggestion("Après la séance, une mobilité douce est possible si l’envie est là.", "Ouvrir « Mobilité et contrôle »", BriefOpening.MOBILITY)
            else -> null
        }
        val basis = listOfNotNull(night?.let { "nuit" }, heart?.resting?.let { "FC au repos" }, move?.today?.let { "pas" },
            (recent.isNotEmpty() || move?.lastSession != null).takeIf { it }?.let { "séances" })
        // Bêta 0.46 : « 13 silences dans vos sources » comptait aussi la note de lecture. On compte les mesures qui se taisent.
        val quiet = home.missing.count { it.kind == NoteKind.MISSING }
        val core = (if (basis.isEmpty()) "Fondé sur peu de données reçues" else "Fondé sur : ${basis.joinToString(", ")}") +
            if (quiet > 0) " · $quiet mesure${if (quiet > 1) "s" else ""} sans nouvelles, détaillée${if (quiet > 1) "s" else ""} plus bas." else "."
        // L'écart est dit une fois pour toutes, pas à chaque ligne.
        val basisFr = core + if (home.changes.isNotEmpty()) " Les écarts sont comparés à vos propres mesures récentes, sans autre conclusion." else ""
        return HealthBriefScene(moment, moment.titleFr, STAMP.format(at), lines, suggestion, basisFr, BOUNDARY_FR)
    }
}
