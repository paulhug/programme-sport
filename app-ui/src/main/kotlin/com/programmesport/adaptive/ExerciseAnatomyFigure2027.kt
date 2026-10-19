package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import com.programmesport.anatomy.AnatomyDetail
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.LegendItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * R22 — la carte des muscles dans la fiche d'un exercice, côté Android : même atlas ([TodayAnatomy.shared]), même mise
 * en page face / dos et même rejeu natif ([NativeDrawOps]) que le focus de séance d'Aujourd'hui (`compileFocus`). Les
 * rôles viennent du catalogue anatomique validé, celui de la liste écrite de la fiche : aucun rôle inventé.
 */

private class PreparedFigure(val ops: NativeDrawOps, val legend: List<LegendItem>)

/**
 * La carte de [exerciseId], préparée hors fil principal ; null tant qu'elle se prépare, si l'exercice n'a pas
 * d'anatomie connue ou si l'atlas est illisible — la fiche garde alors sa liste écrite.
 */
@Composable
internal fun rememberExerciseAnatomyFigure(exerciseId: String): ExerciseAnatomyFigure? {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val prepared by produceState<PreparedFigure?>(null, exerciseId, dark) {
        value = withContext(Dispatchers.Default) { runCatching { prepare(exerciseId, dark) }.getOrNull() }
    }
    return remember(prepared) {
        prepared?.let { p ->
            ExerciseAnatomyFigure(p.legend) { m -> Canvas(m) { drawIntoCanvas { p.ops.draw(it.nativeCanvas, size.width, size.height) } } }
        }
    }
}

private fun prepare(exerciseId: String, dark: Boolean): PreparedFigure? {
    val anatomy = TodayAnatomy.shared
    val entry = anatomy.catalog[exerciseId] ?: return null
    val highlights = AnatomyV2.default.highlighter.forExercise(entry)
    if (highlights.isEmpty()) return null
    val theme = if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
    val scenes = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).map { anatomy.renderer.render(it, AnatomyLayerMode.MUSCLES, theme, highlights, AnatomyDetail.LIGHT) }
    val box = scenes.first().viewBox
    val ops = NativeDrawOps.compile(scenes.map { it.ops }, listOf(0f to 0f, 420f to 0f), Bounds(0f, 0f, 420f + box.width, box.height))
    return PreparedFigure(ops, scenes.flatMap { it.legend }.distinctBy { it.role }.sortedBy { it.role })
}
