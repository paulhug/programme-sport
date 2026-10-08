package com.programmesport.adaptive

/** Same transform for native replay and inverse hit-test. No renderer or pedagogy dependency. */
internal data class AndroidSceneViewport private constructor(val scale: Float, val tx: Float, val ty: Float) {
    fun model(x: Float, y: Float): Pair<Float, Float>? = point((x.toDouble() - tx) / scale, (y.toDouble() - ty) / scale)
    fun screen(x: Float, y: Float): Pair<Float, Float>? = point(x.toDouble() * scale + tx, y.toDouble() * scale + ty)
    fun delta(dx: Float, dy: Float): Pair<Float, Float>? = point(dx.toDouble() / scale, dy.toDouble() / scale)
    private fun point(x: Double, y: Double): Pair<Float, Float>? =
        (x.toFloat() to y.toFloat()).takeIf { it.first.isFinite() && it.second.isFinite() }

    companion object {
        fun create(left: Float, top: Float, right: Float, bottom: Float, width: Float, height: Float,
                   zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f): AndroidSceneViewport? {
            if (!listOf(left, top, right, bottom, width, height, zoom, panX, panY).all { it.isFinite() } ||
                right <= left || bottom <= top || width <= 0f || height <= 0f || zoom !in 1f..4f) return null
            val w = right.toDouble() - left; val h = bottom.toDouble() - top
            val s = minOf(width / w, height / h) * zoom
            val tx = width / 2.0 - ((left.toDouble() + right) / 2 + panX) * s
            val ty = height / 2.0 - ((top.toDouble() + bottom) / 2 + panY) * s
            return AndroidSceneViewport(s.toFloat(), tx.toFloat(), ty.toFloat()).takeIf {
                it.scale.isFinite() && it.scale > 0f && it.tx.isFinite() && it.ty.isFinite()
            }
        }
    }
}
