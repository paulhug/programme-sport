package com.programmesport.adaptive

import androidx.compose.runtime.saveable.Saver
import com.programmesport.Codec
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.security.MessageDigest

/** TEST-ONLY frozen 57467b9 baseline. Key includes the exact exercise, guide and effective timeline (prescription already resolved by Work).
 * Saved data is a small UI checkpoint, never a guide, prescription or user health payload. */
internal class ClaudeLegacySaverBaseline(private val explorer: ExerciseExplorer,private val taxonomy: AnatomyTaxonomy) {
    val key: String = explorer.guide.exerciseId + ":" + MessageDigest.getInstance("SHA-256").digest(
        (Codec.json.encodeToString(explorer.guide) + explorer.timeline.segments.joinToString { "${it.seconds}/${it.from}/${it.to}" }).toByteArray()
    ).joinToString("") { "%02x".format(it) }

    @Serializable private data class Saved(val version: Int=1,val key: String,val t: Float,val layers: List<String>,val roles: List<String>,
        val part: String?,val setup: Boolean,val selection: String?,val id: String?,val zoom: Float,val panX: Float,val panY: Float)
    fun encode(state: ExplorerState): String {
        val selection = state.selection
        return Codec.json.encodeToString(Saved(key=key,t=state.t,layers=state.layers.map { it.name },roles=state.roles.map { it.name },
            part=state.part?.name,setup=state.setup,selection=when(selection) {
                is Selection.Marker->"marker";is Selection.Muscle->"muscle";is Selection.Joint->"joint";is Selection.Error->"error";null->null },
            id=when(selection) {is Selection.Marker->selection.anchor.name;is Selection.Muscle->selection.structure;is Selection.Joint->selection.code;is Selection.Error->selection.id;null->null},
            zoom=state.zoom,panX=state.panX,panY=state.panY))
    }
    fun decode(text: String,reducedMotion: Boolean): ExplorerState? = runCatching {
        val saved=Codec.json.decodeFromString<Saved>(text)
        require(saved.version==1 && saved.key==key && listOf(saved.t,saved.zoom,saved.panX,saved.panY).all { it.isFinite() })
        val duration=explorer.timeline.durationS
        require(duration.isFinite() && duration>0f)
        val selection=saved.id?.let { id -> when(saved.selection) {
            "marker"->Anchor.entries.firstOrNull { it.name==id }?.takeIf { explorer.guide.cuesAt(it).isNotEmpty() }?.let(Selection::Marker)
            "joint"->explorer.guide.joints.firstOrNull { it.code==id }?.let { Selection.Joint(id) }
            "error"->explorer.guide.error(id)?.let { Selection.Error(id) }
            "muscle"->taxonomy.structures.firstOrNull { it.id.value==id }?.let { Selection.Muscle(id) }
            else->null
        } }
        val zoom=saved.zoom.coerceIn(1f,4f)
        val box=explorer.scene(ExplorerState(layers=emptySet())).scene.viewBox
        val mx=box.width/2*(1-1/zoom);val my=box.height/2*(1-1/zoom)
        require(mx.isFinite() && my.isFinite())
        var state=ExplorerState(t=saved.t.coerceIn(0f,(duration-.001f).coerceAtLeast(0f)),
            layers=saved.layers.map(Layer::valueOf).toSet(),roles=saved.roles.map(com.programmesport.anatomy.MuscleRole::valueOf).toSet(),
            part=saved.part?.let(GuidePart::valueOf),setup=saved.setup && explorer.motion.setupPose()!=null,selection=selection,
            zoom=zoom,panX=saved.panX.coerceIn(-mx,mx),panY=saved.panY.coerceIn(-my,my),reducedMotion=reducedMotion)
        if(selection is Selection.Muscle && explorer.scene(state).touch.none { (it.target as? TouchTarget.Muscle)?.structure==selection.structure })
            state=state.copy(selection=null)
        state // playing/scrubbing always false; restoration does not reduce events or replay effects
    }.getOrNull()
    fun saver(reducedMotion: Boolean)=Saver<ExplorerState,String>(save={encode(it)},restore={decode(it,reducedMotion)})
}
