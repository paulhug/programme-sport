package com.programmesport

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Bounded follow-up after a demonstrated access ban. Three requests at most, and only against
 * BRouter parameters checked on 2026-10-26: `alternativeidx` 1, the other bicycle profile this
 * engine already calls, and one `nogos` circle on the refused stretch. No new provider, no
 * straight line, and a banned length is never rewritten as allowed.
 */
object RouteAlternativeSearch {
    const val MAX_FOLLOW_UPS = 3
    const val MAX_NOGOS = 4
    const val BUDGET_MS = 20_000L

    class Budget(var left: Int = MAX_FOLLOW_UPS, private val nanoTime: () -> Long = System::nanoTime) {
        private var started: Long? = null
        /**
         * A hostile answer stops the follow-up search for the whole compute: no other
         * alternative request is sent, and the remaining deadline is closed.
         */
        var stopped: Boolean = false
            private set
        /**
         * The leg being searched refuses its own request after a hostile answer observed
         * on that leg. Another leg of the same itinerary is independent and still attempts
         * its own primary request.
         */
        var legRefused: Boolean = false
            private set

        fun remainingMs(): Long {
            val now = nanoTime()
            val start = started ?: now.also { started = it }
            return if (stopped) 0 else (BUDGET_MS - (now - start) / 1_000_000).coerceAtLeast(0)
        }

        fun stop() { stopped = true; legRefused = true }

        /** A new leg owns its primary request: another leg's failure does not refuse it. */
        fun beginLeg() { legRefused = false }
    }

    enum class Kind { SERVICE_ALTERNATIVE, OTHER_PROFILE, JUSTIFIED_NOGO }

    data class FollowUp(
        val kind: Kind,
        val url: String,
        val request: RouteRequest,
        val profile: String,
        val nogoRadii: List<Int> = emptyList(),
    )

    data class Reply(val status: Int?, val body: String?, val interrupted: Boolean)

    data class Session(
        val request: RouteRequest,
        val points: List<GeoPoint>,
        val ban: BicycleRoutes.AccessBan,
        val pending: List<FollowUp>,
        val tried: List<String>,
    )

    sealed class Open {
        data class Begin(val session: Session) : Open()
        data object NotApplicable : Open()
    }

    sealed class Step {
        data class Ask(val followUp: FollowUp, val session: Session) : Step()
        data class Publish(val route: RunningRoute, val session: Session) : Step()
        data class Exhausted(val session: Session) : Step()
    }

    sealed class Result {
        data class Found(val route: RunningRoute) : Result()
        data class Denied(val message: String) : Result()
        data object NotThis : Result()
    }

    /** Half the tagged length plus 18 m, never under 25 m (the verified foot probe) nor over 80 m. */
    fun nogoRadiusM(metres: Double): Int {
        if (!metres.isFinite() || metres <= 0.0) return 25
        return (metres / 2.0 + 18.0).roundToInt().coerceIn(25, 80)
    }

    fun open(request: RouteRequest, points: List<GeoPoint>, body: String, fetchedUrl: String, at: Long): Open {
        if (points.size !in 2..17 || points.any { !it.valid() }) return Open.NotApplicable
        val ban = runCatching { BicycleRoutes.accessBan(body, request) }.getOrNull() ?: return Open.NotApplicable
        val pending = followUps(request, points, ban, fetchedUrl)
        return Open.Begin(Session(request, points, ban, pending, emptyList()))
    }

    fun followUps(
        request: RouteRequest,
        points: List<GeoPoint>,
        ban: BicycleRoutes.AccessBan,
        alreadyUrl: String,
    ): List<FollowUp> {
        val planned = mutableListOf<FollowUp>()
        fun add(item: FollowUp) {
            if (planned.size >= MAX_FOLLOW_UPS) return
            if (item.url == alreadyUrl || planned.any { it.url == item.url }) return
            planned += item
        }
        add(FollowUp(Kind.SERVICE_ALTERNATIVE, endpoint(request, points, 1, null), request, profileOf(request)))
        if (request.travel == TravelMode.BIKE) {
            val mode = if (request.mode == RunMode.ROAD) RunMode.EASY else RunMode.ROAD
            val other = request.copy(mode = mode)
            add(FollowUp(Kind.OTHER_PROFILE, endpoint(other, points, 0, null), other, BicycleRoutes.profile(mode)))
        }
        val chosen = ban.segments.filter { it.metres > 0.0 && it.latitude.isFinite() && it.longitude.isFinite() }
            .sortedByDescending { it.metres }
            .take(MAX_NOGOS)
        if (chosen.isNotEmpty()) {
            val radii = chosen.map { nogoRadiusM(it.metres) }
            val nogos = chosen.zip(radii).joinToString("|") { (segment, radius) ->
                String.format(Locale.US, "%.6f,%.6f,%d", segment.longitude, segment.latitude, radius)
            }
            add(FollowUp(Kind.JUSTIFIED_NOGO, endpoint(request, points, 0, nogos), request, ban.profile, radii))
        }
        return planned
    }

    fun first(session: Session): Step =
        session.pending.firstOrNull()?.let { Step.Ask(it, session) } ?: Step.Exhausted(session)

    fun stop(session: Session, line: String): Step.Exhausted =
        Step.Exhausted(session.copy(pending = emptyList(), tried = session.tried + line))

    fun receive(session: Session, follow: FollowUp, reply: Reply, at: Long): Step {
        if (hostile(reply)) {
            return stop(session, "${label(follow)} : demande interrompue ou indisponible (HTTP ${reply.status ?: "—"}). La recherche s'arrête.")
        }
        val body = reply.body
        if (reply.status != 200 || body.isNullOrBlank()) {
            return continueWith(session, "${label(follow)} : pas de géométrie (HTTP ${reply.status ?: "—"}).")
        }
        val parsed = try {
            if (follow.request.travel == TravelMode.BIKE) BicycleRoutes.parse(body, follow.request, at)
            else BicycleRoutes.parseHiking(body, follow.request, at)
        } catch (error: IllegalArgumentException) {
            val again = runCatching { BicycleRoutes.accessBan(body, follow.request) }.getOrNull()
            val why = if (again != null) "${label(follow)} refusée : ${again.metres} m annoncés interdits."
            else "${label(follow)} non retenue : ${error.message?.take(140) ?: "réponse refusée"}."
            return continueWith(session, why)
        }
        val aligned = parsed.copy(mode = session.request.mode, travel = session.request.travel)
        if (RouteVariantSearch.carriageTrailRefused(session.request, aligned)) {
            return continueWith(session, "${label(follow)} : ${RouteVariantSearch.CARRIAGE_TRAIL_LIMIT}")
        }
        val notes = (aligned.notes + publishNotes(session, follow)).distinct()
        return Step.Publish(aligned.copy(notes = notes), session)
    }

    fun message(session: Session): String {
        val who = if (session.request.travel == TravelMode.BIKE) "au vélo" else "à pied"
        val attempts = session.tried.joinToString(" ")
        return "Aucune alternative autorisée. Le premier tracé reste refusé : ${session.ban.metres} m sont annoncés interdits $who, profil ${session.ban.profile}. $attempts Ces mètres ne sont pas autorisés. Aucun tracé n'est inventé."
            .replace(Regex(" +"), " ")
            .trim()
    }

    private fun continueWith(session: Session, line: String): Step {
        val next = session.copy(pending = session.pending.drop(1), tried = session.tried + line)
        return next.pending.firstOrNull()?.let { Step.Ask(it, next) } ?: Step.Exhausted(next)
    }

    private fun publishNotes(session: Session, follow: FollowUp): List<String> {
        val who = if (session.request.travel == TravelMode.BIKE) "au vélo" else "à pied"
        return session.tried + listOf(
            "Le premier calcul n'est pas présenté : ${session.ban.metres} m annoncés interdits $who, profil ${session.ban.profile}. Ces mètres ne sont pas réécrits comme autorisés.",
            when (follow.kind) {
                Kind.SERVICE_ALTERNATIVE ->
                    "Alternative retenue : autre tracé calculé par le service (alternativeidx 1, profil ${follow.profile}). Aucune ligne n'est inventée."
                Kind.OTHER_PROFILE ->
                    "Alternative retenue : autre profil vélo déjà utilisé ici (${follow.profile}), après refus du profil ${session.ban.profile}. Aucune ligne n'est inventée."
                Kind.JUSTIFIED_NOGO ->
                    "Alternative retenue : nouveau calcul du profil ${follow.profile}, qui évite les coordonnées du tronçon refusé (nogo ${follow.nogoRadii.joinToString(" et ") { "$it m" }}). Aucune ligne n'est inventée."
            },
            "Ce n'est pas une autorisation de passage.",
        )
    }

    private fun label(follow: FollowUp) = when (follow.kind) {
        Kind.SERVICE_ALTERNATIVE -> "Alternative du service (alternativeidx 1, profil ${follow.profile})"
        Kind.OTHER_PROFILE -> "Autre profil ${follow.profile}"
        Kind.JUSTIFIED_NOGO -> "Calcul évitant le tronçon refusé (nogo ${follow.nogoRadii.joinToString(" et ") { "$it m" }})"
    }

    fun hostile(reply: Reply): Boolean {
        val status = reply.status
        return reply.interrupted || status == null || status == 0 || status == 408 || status == 429 || status >= 500
    }

    private fun endpoint(request: RouteRequest, points: List<GeoPoint>, alternativeIndex: Int, nogos: String?) =
        if (request.travel == TravelMode.BIKE) BicycleRoutes.url(points, request.mode, alternativeIndex, nogos)
        else BicycleRoutes.hikingUrl(points, alternativeIndex, nogos)

    private fun profileOf(request: RouteRequest) =
        if (request.travel == TravelMode.BIKE) BicycleRoutes.profile(request.mode) else BicycleRoutes.HIKING_PROFILE
}
