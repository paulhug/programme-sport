package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.GuideThumbnails
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Vignette d'un exercice guidé (WC-G46-PED-01) : la figure de sa fiche à la phase retenue
 * (`GuideThumbnails`), compilée une fois hors du fil principal et gardée pour la durée du processus
 * (cinq guides × deux thèmes au plus). Un échec rend la main à [fallback] — la planche de poses de
 * l'exercice — jamais un autre exercice ni une pose de substitution.
 */
@Composable
internal fun GuideThumbnail2027(exerciseId: String, modifier: Modifier, fallback: @Composable () -> Unit) {
    androidx.compose.runtime.key(exerciseId, MaterialTheme.colorScheme.surface) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .2f
    val thumb by produceState(GuideThumbnailCache.peek(exerciseId, dark)?.let { Result.success(it) }, exerciseId, dark) {
        // The host continuation interceptor may resume on the calculation worker.
        // Own publication on Android Main; compilation and shaping stay off Main.
        if (value == null) withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) {
                try { Result.success(GuideThumbnailCache.get(exerciseId, dark)) }
                catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
            }
        }
    }
    val shape = RoundedCornerShape(percent = 24)
    when (val r = thumb) {
        // Le fond seul pendant la préparation (une fraction de seconde, une fois par thème) : pas de dessin de remplacement.
        null -> Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
        else -> r.getOrNull()?.let { t ->
            Canvas(modifier.clip(shape).background(Color(t.background)).semantics { contentDescription = t.descriptionFr }) {
                drawIntoCanvas { t.ops.draw(it.nativeCanvas, size.width, size.height) }
            }
        } ?: fallback()
    }
    }
}

internal class GuideThumb(val ops: NativeDrawOps, val background: Int, val descriptionFr: String)

internal object GuideThumbnailCache {
    private val cache = ConcurrentHashMap<Pair<String, Boolean>, GuideThumb>()
    fun peek(exerciseId: String, dark: Boolean): GuideThumb? = cache[exerciseId to dark]
    fun get(exerciseId: String, dark: Boolean): GuideThumb = cache.getOrPut(exerciseId to dark) {
        val a = AnatomyV2.default
        val scene = requireNotNull(GuideThumbnails.scene(ExerciseVisual2027(a.taxonomy, a.exercises), exerciseId,
            if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT)) { "Aucun guide pour $exerciseId" }
        val choice = GuideThumbnails.CHOICES.getValue(exerciseId)
        GuideThumb(NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox), scene.background.value.toInt(),
            "${ExerciseMotions.of(exerciseId)?.nameFr ?: exerciseId}, ${choice.phaseFr.lowercase()}")
    }
}
