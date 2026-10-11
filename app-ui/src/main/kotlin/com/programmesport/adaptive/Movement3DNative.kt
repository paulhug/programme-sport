package com.programmesport.adaptive

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.*
import com.programmesport.visual.rig3d.Scene3D
import kotlinx.coroutines.*

/**
 * La 3D peinte par le pipeline natif de la figure de profil (`NativeDrawOps`) : mêmes opérations,
 * même transformation centrée. Une scène par image tant que l'orbite ou la phase bouge ; Work mesure
 * le coût réel sur le Galaxy (relais CW-PEDAGOGY-004).
 */
internal val NativeScene3DPainter = Scene3DPainter { scope, scene ->
    scope.drawIntoCanvas { c ->
        NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox).draw(c.nativeCanvas, scope.size.width, scope.size.height)
    }
}

/** The in-flight frame is process-local and bounded to one compilation. Cancellation or a
 * theme/phase/exercise change cannot paint the previous figure into the new scene. */
@Composable
internal fun rememberNative3DPainter(scene: Scene3D): Scene3DPainter? {
    data class Prepared(val scene: Scene3D, val ops: NativeDrawOps)
    val prepared by produceState<Prepared?>(null, scene) {
        value = withContext(Dispatchers.Default) {
            ensureActive()
            val ops = NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox)
            ensureActive()
            Prepared(scene, ops)
        }
    }
    val current = prepared?.takeIf { it.scene === scene } ?: return null
    return remember(current) { Scene3DPainter { scope, requested ->
        if (requested === current.scene) scope.drawIntoCanvas { c ->
            current.ops.draw(c.nativeCanvas, scope.size.width, scope.size.height)
        }
    } }
}
