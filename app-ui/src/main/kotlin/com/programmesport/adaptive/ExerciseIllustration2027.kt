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
import com.programmesport.visual.IllustrationReview2027
import com.programmesport.visual.IllustrationShow
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        return when (runCatching { IllustrationReview2027.show(exerciseId) }.getOrDefault(IllustrationShow.NONE)) {
            IllustrationShow.GUIDE -> if (ExplorerGuides.has(exerciseId)) IllustrationKind.GUIDE else IllustrationKind.NONE
            IllustrationShow.AUTHORED -> IllustrationReview2027.authored(exerciseId)
                ?.takeIf { sketch == null || (it.spec.sequence?.size ?: it.spec.frames.size) == sketch.sequence.size }
                ?.let { IllustrationKind.AUTHORED } ?: IllustrationKind.NONE
            IllustrationShow.LEGACY -> if (sketch != null) IllustrationKind.LEGACY else IllustrationKind.NONE
            IllustrationShow.NONE -> IllustrationKind.NONE
        }
    }

    /** La 3D (prototype) d'un guide ne se montre que si la revue a admis ce guide : un guide retiré l'est aussi en 3D. */
    fun shows3D(exerciseId: String) = kind(exerciseId) == IllustrationKind.GUIDE

    /*
     * CV-GUIDES-2 : un exercice sans démonstration (NONE, quelle qu'en soit la cause : retirée par la revue, jamais
     * dessinée comme le crawl, planche absente) dit une seule phrase, la même partout. La raison du registre
     * (`reasonFr`) reste au diagnostic : elle n'est jamais affichée.
     */
    const val ABSENT_FR = "Pas de démonstration dessinée pour cet exercice."
    const val ABSENT_NEXT_FR = "Suivez « Le geste, pas à pas » ci-dessous : c’est la référence."
    const val READ_STEPS_FR = "Lire le geste pas à pas"

    /**
     * CV-GUIDES-3 : une seule forme TalkBack pour une vignette, « <nom>, <étape montrée> » — guide : sa phase retenue ;
     * figure rédigée : « geste » ; ancienne planche : « départ ». Sans figure (NONE), la vignette est décorative : `null`.
     * La phrase d'honnêteté (« relue visuellement… ») reste sur la figure de la fiche, jamais sur la vignette.
     */
    fun thumbnailFr(nameFr: String, kind: IllustrationKind, guidePhaseFr: String? = null): String? = when (kind) {
        IllustrationKind.GUIDE -> "$nameFr, ${guidePhaseFr?.lowercase() ?: "geste"}"
        IllustrationKind.AUTHORED -> "$nameFr, geste"
        IllustrationKind.LEGACY -> "$nameFr, départ"
        IllustrationKind.NONE -> null
    }
}

/** Nom d'un exercice pour la voix d'une vignette, lu une fois dans le catalogue ; jamais son identifiant. */
internal object ExerciseNamesFr {
    private val names: Map<String, String> by lazy { runCatching { com.programmesport.ContentPack.load().exercises.associate { it.id to it.fr } }.getOrDefault(emptyMap()) }
    fun of(exerciseId: String): String = names[exerciseId] ?: "Exercice"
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

/**
 * La figure rédigée d'une étape de la fiche (ou sa vignette), préparée hors du fil principal. [descriptionFr] remplace la
 * description de la scène (vignette, CV-GUIDES-3) ; `null` : celle de la scène, avec sa phrase d'honnêteté (fiche).
 */
@Composable
internal fun AuthoredFigure2027(exerciseId: String, nameFr: String, step: Int, thumbnail: Boolean, modifier: Modifier, descriptionFr: String? = null) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .2f
    val key = AuthoredFigureCache.Key(exerciseId, dark, thumbnail, step, nameFr)
    val figure by produceState(AuthoredFigureCache.peek(key)?.let { Result.success(it) }, key) {
        if (value == null) value = withContext(Dispatchers.Default) {
            try { AuthoredFigureCache.get(key)?.let { Result.success(it) } ?: Result.failure(NoSuchElementException(exerciseId)) }
            catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
        }
    }
    val shape = RoundedCornerShape(percent = if (thumbnail) 24 else 8)
    when (val r = figure) {
        null -> Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
        else -> r.getOrNull()?.let { t ->
            Canvas(modifier.clip(shape).background(Color(t.background)).semantics { contentDescription = descriptionFr ?: t.descriptionFr }) {
                drawIntoCanvas { t.ops.draw(it.nativeCanvas, size.width, size.height) }
            }
        } ?: Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
    }
}
