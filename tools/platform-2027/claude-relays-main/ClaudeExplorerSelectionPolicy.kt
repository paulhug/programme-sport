package com.programmesport.adaptive

import com.programmesport.anatomy.*
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.TouchTarget

/** CANDIDAT — NON INTÉGRÉ. Snapshot adapter for the existing reducer's public catalogue facts.
 * The native host accepts a neutral predicate; Claude may replace it with a pure SelectTarget.
 * Caller must supply the SAME taxonomy/catalogue used to construct its ExerciseExplorer. */
internal class ClaudeCatalogSelectionPolicy(exerciseId: String,private val taxonomy: AnatomyTaxonomy,
    anatomy: ExerciseAnatomyCatalog): (ExplorerState,TouchTarget)->Boolean {
    private val muscles=anatomy[exerciseId]?.muscles
    private fun descends(id: StructureId,group: StructureId):Boolean=
        taxonomy.parts(group).any {it.id==id || descends(id,it.id)}
    override fun invoke(state: ExplorerState,target: TouchTarget):Boolean {
        if(target !is TouchTarget.Muscle)return true
        if(Layer.MUSCLES !in state.layers)return false
        val id=StructureId(target.structure)
        val role=muscles?.get(id) ?: muscles?.entries?.firstOrNull {descends(id,it.key)}?.value
        return role==null || role in state.roles
    }
}
