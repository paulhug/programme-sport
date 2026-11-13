package com.programmesport.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.programmesport.*

/** Source geometry is only drawn, never reconnected into a navigation graph. */
internal fun DrawScope.drawOfflineFeatures(features:List<OfflineMapFeature>,position:(GeoPoint)->Offset,density:Float,zoom:Double,fonts:NotoMapTypefaces.Faces?,labelMarkers:List<androidx.compose.ui.geometry.Rect> = emptyList()) {
    val order=listOf(OfflineMapLayer.VEGETATION,OfflineMapLayer.WATER,OfflineMapLayer.BUILDINGS,OfflineMapLayer.CONTOURS,
        OfflineMapLayer.STREAMS,OfflineMapLayer.ROADS)+offlinePoiLayers.toList()
    var labels=0
    val labelBudget=when {
        zoom<13.0 -> 4
        zoom<15.0 -> 10
        zoom<17.0 -> 18
        else -> 28
    }
    val text=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {textSize=11*density;color=android.graphics.Color.rgb(36,50,45)}
    val halo=android.graphics.Paint(text).apply {color=android.graphics.Color.WHITE;style=android.graphics.Paint.Style.STROKE;strokeWidth=3*density}
    for(f in features.sortedBy { order.indexOf(it.layer) }) {
        val color=when(f.layer) {
            OfflineMapLayer.VEGETATION->Color(0xFFC8DDC0)
            OfflineMapLayer.WATER,OfflineMapLayer.STREAMS,OfflineMapLayer.HYDRO_POI->Color(0xFF5B9DC6)
            OfflineMapLayer.BUILDINGS->Color(0xFFB5AEA6)
            OfflineMapLayer.CONTOURS->Color(0xFFB59A70)
            OfflineMapLayer.ROADS->Color(0xFF837363)
            else->Color(0xFF4F6E56)
        }
        val path=Path().apply {
            fillType=PathFillType.EvenOdd
            f.paths.forEach { points->points.forEachIndexed { i,p->val a=position(p);if(i==0)moveTo(a.x,a.y) else lineTo(a.x,a.y) };if(f.geometry.contains("Polygon"))close() }
        }
        when {
            f.geometry.contains("Point")->f.paths.flatten().forEach { drawCircle(Color.White,4*density,position(it));drawCircle(color,3*density,position(it)) }
            f.geometry.contains("Polygon")->drawPath(path,color.copy(alpha=if(f.layer in offlinePoiLayers && f.layer!=OfflineMapLayer.WATER).35f else .8f))
            else->{
                if(f.layer==OfflineMapLayer.ROADS)drawPath(path,Color.White,style=Stroke(4*density))
                drawPath(path,color,style=Stroke(if(f.layer==OfflineMapLayer.CONTOURS).65f*density else 1.6f*density))
            }
        }
        // Les libellés génériques répétés ("aire de détente", "élément naturel"...) rendaient
        // la carte physique Run51 illisible. Les objets restent dessinés et inspectables, mais
        // seuls les POI réellement nommés sont étiquetés, avec une densité liée au zoom.
        val label=when {
            f.layer in offlinePoiLayers && zoom>=12.5 -> f.name?.takeIf { it.isNotBlank() }
            f.layer==OfflineMapLayer.CONTOURS && zoom>=15 -> f.altitudeM?.toInt()?.toString()
            else -> null
        }
        // Geometry stays visible while fonts load; never draw a label with a substitute face.
        if(fonts!=null && label!=null && labels<labelBudget) {
            text.typeface=fonts.forOfflineLayer(f.layer)
            halo.typeface=text.typeface
            val at=position(if(f.geometry.contains("Point"))f.paths.first().first() else GeoPoint((f.bounds.south+f.bounds.north)/2,(f.bounds.west+f.bounds.east)/2))
            if(at.x in 0f..size.width && at.y in 0f..size.height) {
                val shown=label.take(48)
                val actual=android.graphics.Rect()
                text.getTextBounds(shown,0,shown.length,actual)
                val ink=androidx.compose.ui.geometry.Rect(actual.left.toFloat(),actual.top.toFloat(),
                    actual.right.toFloat(),actual.bottom.toFloat()).inflate(halo.strokeWidth/2)
                val baseline=mapLabelBaseline(Offset(at.x+5*density,at.y-5*density),ink,size,labelMarkers)
                labels++;drawContext.canvas.nativeCanvas.apply {
                    this.drawText(shown,baseline.x,baseline.y,halo);this.drawText(shown,baseline.x,baseline.y,text)
                }
            }
        }
    }
}
