package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.programmesport.visual.rig3d.Scene3D

/**
 * La 3D peinte par le pipeline natif de la figure de profil (`NativeDrawOps`) : mêmes opérations,
 * même transformation centrée. La compilation des opérations se fait hors du fil principal
 * ([rememberPreparedScene], idée de Work `94bc84e`) ; seule la peinture reste dans le dessin.
 * Work mesure le coût réel sur le Galaxy (relais CW-PEDAGOGY-004).
 */
internal object NativeScene3DPainter : PreparedScene3DPainter {
    private fun compile(scene: Scene3D) = NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox)

    /** Repli synchrone (aperçus, captures) : compile et peint dans la même image. */
    override fun paint(scope: DrawScope, scene: Scene3D) {
        scope.drawIntoCanvas { c -> compile(scene).draw(c.nativeCanvas, scope.size.width, scope.size.height) }
    }

    @Composable
    override fun rememberFor(scene: Scene3D): Scene3DPainter? {
        val ready = rememberPreparedScene(scene, ::compile) ?: return null
        return remember(ready) {
            Scene3DPainter { scope, _ -> scope.drawIntoCanvas { c -> ready.value.draw(c.nativeCanvas, scope.size.width, scope.size.height) } }
        }
    }
}
