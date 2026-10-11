package com.programmesport.adaptive

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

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
