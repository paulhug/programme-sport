package com.programmesport.adaptive

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat

/** D48 local bitmap labels. Official Noto Sans 2.008 TTFs; no synthetic italic or network fallback.
 * The renderer calls load off Main alongside shaping; ResourcesCompat owns the font resource cache.
 */
internal object NotoMapTypefaces {
    data class Faces(val regular: Typeface, val bold: Typeface, val italic: Typeface) {
        fun select(italic: Boolean, bold: Boolean): Typeface = when {
            italic -> this.italic
            bold -> this.bold
            else -> regular
        }
        fun forOfflineLayer(layer: com.programmesport.OfflineMapLayer): Typeface = when (layer) {
            com.programmesport.OfflineMapLayer.SUMMIT_POI, com.programmesport.OfflineMapLayer.WATER,
            com.programmesport.OfflineMapLayer.STREAMS, com.programmesport.OfflineMapLayer.HYDRO_POI -> italic
            com.programmesport.OfflineMapLayer.SETTLEMENTS, com.programmesport.OfflineMapLayer.LOCALITIES -> bold
            else -> regular
        }
    }
    fun load(context: Context): Faces = Faces(
        requireNotNull(ResourcesCompat.getFont(context.applicationContext, R.font.map_noto_sans_regular)),
        requireNotNull(ResourcesCompat.getFont(context.applicationContext, R.font.map_noto_sans_bold)),
        requireNotNull(ResourcesCompat.getFont(context.applicationContext, R.font.map_noto_sans_italic)),
    )
}
