package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Plan
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.TimelineInput
import java.time.ZoneId
import kotlinx.serialization.decodeFromString

/**
 * Les intentions du planning réel (prévu, proposé) et les plans qu'elles ouvriront, lues comme le Fil du temps. Une
 * seule lecture pour l'écran et pour le widget d'écran d'accueil : aucun second calcul du Coach.
 */
internal fun plannedFuture(pack: com.programmesport.Pack, sport: com.programmesport.SportJournalSnapshot?, sessions: List<com.programmesport.Session>,
    now: Long, zoneId: String): Pair<List<com.programmesport.experience.timeline.TimelineEvent>, Map<String, Plan>> {
    val planning = sport?.let { s -> runCatching { SportPlanningBinding.input(pack, s, now, zoneId) }.getOrNull() }
    val adopted = sport?.entries.orEmpty().filter {it.kind=="activity" && !it.deleted}.map {
        com.programmesport.Codec.json.decodeFromString<com.programmesport.Activity>(it.payload)
    }.filter { com.programmesport.ActivityFacts.isIntent(it) && sessions.none { session -> session.id==it.id && session.finished==null } }
    val future = LifeTimeline.events(TimelineInput(adopted, planning = planning?.first, nowAt = now, zone = ZoneId.of(zoneId)))
        .filter { !it.nature.isFact }
        .filterNot { it.nature==com.programmesport.experience.timeline.Nature.PROPOSED && adopted.any {a -> a.state==com.programmesport.ActivityState.PLANNED && a.at==it.at} }
    val plans = adopted.filter {it.state==com.programmesport.ActivityState.PLANNED && it.targets.isNotEmpty()}.associate {it.id to com.programmesport.WeekActions.adoptedPlan(it)} + sessions.associate { it.plan.id to it.plan } +
        planning?.second?.proposals.orEmpty().mapNotNull { p -> p.proposal.plan?.plan?.let { it.id to it } }
    return future to plans
}

/** Le monde de soi de l'hôte, et les plans réels qu'une action « Voir la séance » peut ouvrir. */
internal data class SelfHost(val world: SelfWorld?, val plans: Map<String, Plan>, val book: com.programmesport.experience.chapters.ChapterBook? = null)

/**
 * Calcule, hors du fil principal, ce que le brief, l'orbe et la lentille lisent : le journal, les catalogues et le
 * planning réel (même calcul que l'écran Planning). Pendant un recalcul, aucune ancienne proposition ne reste servie ; tant que
 * rien n'est prêt, `world` est nul et l'orbe garde son geste de toujours.
 */
@Composable
internal fun rememberSelfHost(vm: AppModel, state: Snapshot): SelfHost {
    val sport by vm.sportState.collectAsState()
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); minute = System.currentTimeMillis() / 60_000 } }
    val zoneId = state.settings.timeZoneId ?: ZoneId.systemDefault().id
    val data = computed(state.entries, state.loaded, sport?.revision, minute, zoneId) {
        if (!state.loaded || sport == null || actionVisibleHeads(sport!!.entries) != actionVisibleHeads(state.entries)) return@computed null
        val zone = ZoneId.of(zoneId)
        val now = System.currentTimeMillis()
        val (future, plans) = plannedFuture(vm.pack, sport, state.sessions, now, zoneId)
        val allowed = state.settings.assistantHealthAccess
        SelfHost(SelfWorld(state.activities, state.sessions, state.goals, state.tests, state.pain,
            if (allowed) state.observations else emptyList(), state.routes, vm.pack, TodayAnatomy.shared.catalog, allowed, future, now, zone, plans, knowledge=SelfKnowledgeBinding.read(state,vm.pack,now,zone)), plans)
    }
    // A previous world can contain a now invalid plan. Expose no recommendation while
    // its keyed replacement is being computed; live-session resume remains independent.
    val current = data.value ?: SelfHost(null, emptyMap())
    val projection = remember { com.programmesport.experience.chapters.Chapters.Projection() }
    val world = current.world
    val prepared = computed(world) { world?.let(projection::update) }
    val withBook = current.copy(book = prepared.value)
    return if(state.settings.assistantHealthAccess) withBook else withBook.copy(world=withBook.world?.copy(healthAllowed=false,observations=emptyList()))
}
