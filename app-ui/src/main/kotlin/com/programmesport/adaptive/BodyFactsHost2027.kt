package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Pack
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import kotlinx.coroutines.*

/** Only immutable, already decoded facts. This does not call the planner, knowledge projection or a model. */
internal fun bodyFactsWorld(state: Snapshot, pack: Pack, anatomy: ExerciseAnatomyCatalog?, now: Long, zone: ZoneId): SelfWorld? {
    if (!state.loaded) return null
    val allowed = state.settings.assistantHealthAccess
    return SelfWorld(state.activities, state.sessions, state.goals, state.tests, state.pain,
        if (allowed) state.observations else emptyList(), state.routes, pack, anatomy, allowed,
        now = now, zone = zone)
}

/** Factual journal readiness and public atlas readiness are independent. */
internal data class BodyFactsRead(val world:SelfWorld?,val anatomyPending:Boolean)
internal val LocalBodyAnatomyPending=compositionLocalOf {false}

/** Public resource work is independent from journal snapshots. A late cold asset can
 * enrich only the current immutable facts; it never captures or republishes an old world. */
@Composable internal fun rememberBodyFactsRead(state:Snapshot,pack:Pack,readyAnatomy:ExerciseAnatomyCatalog?=null,
    now:()->Long=System::currentTimeMillis,
    readAnatomy:()->ExerciseAnatomyCatalog={TodayAnatomy.shared.catalog}):BodyFactsRead {
    val clock=rememberCivilClock(state.settings,now=now)
    val loaded=state.loaded
    val asset=remember(BodySourceOwner(pack),readAnatomy) {mutableStateOf(Computed(readyAnatomy))}
    val available=readyAnatomy ?: asset.value.value
    // A newer explicitly supplied public atlas wins over a cold worker already in flight.
    SideEffect {if(readyAnatomy!=null && asset.value.value!==readyAnatomy)asset.value=Computed(readyAnatomy)}
    LaunchedEffect(asset,loaded) {
        if(!loaded || asset.value.value!=null || asset.value.error!=null)return@LaunchedEffect
        try {
            val prepared=withContext(Dispatchers.Default) {readAnatomy()}
            ensureActive()
            if(asset.value.value==null)asset.value=Computed(prepared)
        } catch(cancelled:CancellationException) {throw cancelled}
          catch(_:Exception) {if(asset.value.value==null)asset.value=Computed(error="Catalogue anatomique indisponible.")}
    }
    val world=remember(BodySourceOwner(state),BodySourceOwner(pack),clock.now/60_000,clock.zone.id,clock.refresh,
        BodySourceOwner(available)) {bodyFactsWorld(state,pack,available,clock.now,clock.zone)}
    return BodyFactsRead(world,loaded && available==null && asset.value.error==null)
}

/** Compatibility for callers that need an atlas-complete world. The main host uses the
 * explicit phase API above to show its already decoded facts during public preparation. */
@Composable internal fun rememberBodyFactsWorld(state:Snapshot,pack:Pack,readyAnatomy:ExerciseAnatomyCatalog?=null,
    now:()->Long=System::currentTimeMillis,
    readAnatomy:()->ExerciseAnatomyCatalog={TodayAnatomy.shared.catalog}):SelfWorld? {
    val read=rememberBodyFactsRead(state,pack,readyAnatomy,now,readAnatomy)
    return read.world.takeUnless {read.anatomyPending}
}
