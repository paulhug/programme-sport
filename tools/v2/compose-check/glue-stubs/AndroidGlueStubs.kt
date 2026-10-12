package com.programmesport.adaptive

import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.ExerciseAnatomyCatalog

/*
 * Stubs de BANC pour vérifier les types du code Android seulement (ExerciseAnatomyFigure2027.kt), jamais compilés dans
 * l'application : signatures recopiées de NativeDrawOps.kt et Today2027.kt, Canvas Skia au lieu d'android.graphics.
 * compose-check.sh types app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseAnatomyFigure2027.kt tools/v2/compose-check/glue-stubs
 */
internal class NativeDrawOps private constructor() {
    fun draw(canvas: org.jetbrains.skia.Canvas, width: Float, height: Float, zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f) {}
    companion object { fun compile(layers: List<List<DrawOp>>, offsets: List<Pair<Float, Float>>, viewBox: Bounds): NativeDrawOps = TODO() }
}
internal class TodayAnatomy private constructor(val catalog: ExerciseAnatomyCatalog, val renderer: AnatomyRenderer2027) {
    companion object { val shared: TodayAnatomy get() = TODO() }
}
