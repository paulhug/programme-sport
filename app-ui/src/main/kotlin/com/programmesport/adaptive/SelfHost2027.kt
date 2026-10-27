package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Plan
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.TimelineInput
import java.time.ZoneId

/** Le monde de soi de l'hôte, et les plans réels qu'une action « Voir la séance » peut ouvrir. */
internal data class SelfHost(val world: SelfWorld?, val plans: Map<String, Plan>)

/**
 * Calcule, hors du fil principal, ce que le brief, l'orbe et la lentille lisent : le journal, les catalogues et le
 * planning réel (même calcul que l'écran Planning). Pendant un recalcul, la dernière lecture reste servie ; tant que
 * rien n'est prêt, `world` est nul et l'orbe garde son geste de toujours.
 */
@Composable
internal fun rememberSelfHost(vm: AppModel, state: Snapshot): SelfHost {
    val sport by vm.sportState.collectAsState()
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); minute = System.currentTimeMillis() / 60_000 } }
    val zoneId = state.settings.timeZoneId ?: ZoneId.systemDefault().id
    val data = computed(state.entries, state.loaded, sport?.revision, minute, zoneId) {
        if (!state.loaded) return@computed null
        val zone = ZoneId.of(zoneId)
        val now = System.currentTimeMillis()
        val planning = sport?.let { s -> runCatching { SportPlanningBinding.input(vm.pack, s, now, zoneId) }.getOrNull() }
        val future = planning?.let { LifeTimeline.events(TimelineInput(emptyList(), planning = it.first, nowAt = now, zone = zone)) }.orEmpty()
            .filter { !it.nature.isFact }
        val plans = state.sessions.associate { it.plan.id to it.plan } +
            planning?.second?.proposals.orEmpty().mapNotNull { p -> p.proposal.plan?.plan?.let { it.id to it } }
        val allowed = state.settings.assistantHealthAccess
        SelfHost(SelfWorld(state.activities, state.sessions, state.goals, state.tests, state.pain,
            if (allowed) state.observations else emptyList(), state.routes, vm.pack, TodayAnatomy.shared.catalog, allowed, future, now, zone, plans, knowledge=SelfKnowledgeBinding.read(state,vm.pack,now,zone)), plans)
    }
    var last by remember { mutableStateOf<SelfHost?>(null) }
    data.value?.let { last = it }
    val ready = data.value ?: last ?: SelfHost(null, emptyMap())
    val current = if(data.value == null) ready.copy(world=ready.world?.copy(knowledge=null)) else ready
    return if(state.settings.assistantHealthAccess) current else current.copy(world=current.world?.copy(healthAllowed=false,observations=emptyList()))
}
