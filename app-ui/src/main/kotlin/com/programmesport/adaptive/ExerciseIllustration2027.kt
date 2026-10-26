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
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.AuthoredPose2027
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.FigurePainter
import com.programmesport.visual.IllustrationCoverage2027
import com.programmesport.visual.IllustrationCoverageOrigin
import com.programmesport.visual.IllustrationReview2027
import com.programmesport.visual.IllustrationShow
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException

/*
 * Ce que la fiche et les vignettes montrent d'un exercice (L-CL-22, retour Galaxy 0.47.0) : seulement ce que la revue
 * visuelle a admis (registre `illustration-review-2027.json`). La conversion automatique des planches n'est plus
 * montrée : elle pliait des genoux à l'envers et dessinait la course en fente. Une figure rédigée en angles
 * articulaires et relue la remplace ; à défaut l'ancienne planche si elle est juste ; sinon rien, et la fiche le dit.
 */
internal enum class IllustrationKind { GUIDE, AUTHORED, LEGACY, NONE }

internal object ExerciseIllustration2027 {
    /** Ce qui est montré pour [exerciseId], en tenant compte de ce qui existe vraiment (guide, posture, planche). */
    fun kind(exerciseId: String): IllustrationKind {
        val sketch = ExerciseSketches[exerciseId]
        return when (runCatching { IllustrationCoverage2027.resolve(exerciseId).show }.getOrDefault(IllustrationShow.NONE)) {
            IllustrationShow.GUIDE -> if (ExplorerGuides.has(exerciseId)) IllustrationKind.GUIDE else IllustrationKind.NONE
            IllustrationShow.AUTHORED -> IllustrationReview2027.authored(exerciseId)
                // SketchCard and thumbnails use the admitted spec's own sequence. A legacy
                // storyboard with fewer steps must not suppress a reviewed authored figure.
                ?.let { IllustrationKind.AUTHORED } ?: IllustrationKind.NONE
            IllustrationShow.LEGACY -> if (sketch != null) IllustrationKind.LEGACY else IllustrationKind.NONE
            IllustrationShow.NONE -> IllustrationKind.NONE
        }
    }

    /** La 3D (prototype) d'un guide ne se montre que si la revue a admis ce guide : un guide retiré l'est aussi en 3D. */
    fun shows3D(exerciseId: String) = kind(exerciseId) == IllustrationKind.GUIDE

    fun unavailableReason(exerciseId: String): String = runCatching {
        IllustrationReview2027.declaredLimitFr(exerciseId)?.let {
            return@runCatching "$WITHDRAWN_FR ${it.removePrefix("NONE — ")}" 
        }
        val coverage = IllustrationCoverage2027.resolve(exerciseId)
        if (coverage.origin == IllustrationCoverageOrigin.HISTORICAL_REVIEW) WITHDRAWN_FR else coverage.reasonFr
    }.getOrDefault("Aucune illustration admise pour cet exercice. Les consignes écrites restent la référence.")

    /** Pourquoi rien n'est montré, en une phrase pour la fiche (jamais une caution). */
    const val WITHDRAWN_FR = "Démonstration retirée : l'illustration de ce mouvement ne le montrait pas fidèlement. Les consignes écrites restent la référence."
}

private object AuthoredFigureCache {
    data class Key(val id: String, val dark: Boolean, val thumbnail: Boolean, val step: Int, val nameFr: String)
    private val cache = ConcurrentHashMap<Key, GuideThumb>()
    fun peek(k: Key) = cache[k]
    fun get(k: Key): GuideThumb? {
        cache[k]?.let { return it }
        val figure = IllustrationReview2027.authored(k.id) ?: return null
        val a = AnatomyV2.default
        val theme = if (k.dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
        val scene = AuthoredPose2027.scene(ExerciseVisual2027(a.taxonomy, a.exercises), FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme)),
            figure, k.nameFr, theme, k.step, k.thumbnail)
        return GuideThumb(NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox), scene.background.value.toInt(), scene.contentDescriptionFr)
            .also { cache[k] = it }
    }
}

/** La figure rédigée d'une étape de la fiche (ou sa vignette), préparée hors du fil principal. */
@Composable
internal fun AuthoredFigure2027(exerciseId: String, nameFr: String, step: Int, thumbnail: Boolean, modifier: Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .2f
    val key = AuthoredFigureCache.Key(exerciseId, dark, thumbnail, step, nameFr)
    val figure by produceState(AuthoredFigureCache.peek(key)?.let { Result.success(it) }, key) {
        if (value == null) prepareVisual({
            try { AuthoredFigureCache.get(key)?.let { Result.success(it) } ?: Result.failure(NoSuchElementException(exerciseId)) }
            catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
        }) { value = it }
    }
    val shape = RoundedCornerShape(percent = if (thumbnail) 24 else 8)
    when (val r = figure) {
        null -> Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
        else -> r.getOrNull()?.let { t ->
            Canvas(modifier.clip(shape).background(Color(t.background)).semantics { contentDescription = t.descriptionFr }) {
                drawIntoCanvas { t.ops.draw(it.nativeCanvas, size.width, size.height) }
            }
        } ?: Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
    }
}
