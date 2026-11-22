package com.programmesport.adaptive

import kotlin.math.roundToInt

/** CW078's vector witness, deliberately separate from CW069's historical raster calibration.
 * Pixels must differ from the actual style background and be non-uniform. Native evidence
 * additionally requires rendered experience-vector features and an unchanged style/camera
 * around PixelCopy; labels/markers/UI alone cannot certify a basemap.
 */
object NativeOpeningVectorPixels {
    const val FIXTURE = "omt-public-45-6-effective-background-nonuniform-geography-v1"
    data class Sample(val sampledPixels:Int,val opaquePixels:Int,val nonBackgroundPixels:Int,val atLeastTwoColors:Boolean) {
        val visible:Boolean get() = sampledPixels>0 && opaquePixels==sampledPixels && nonBackgroundPixels>0 && atLeastTwoColors
    }
    /** Style JSON may preserve hex or serialize the same color as CSS rgb/rgba. */
    fun opaqueBackground(value:String):Int? {
        val text=value.trim()
        if(Regex("#[0-9a-fA-F]{6}").matches(text))return 0xff000000.toInt() or text.substring(1).toInt(16)
        val match=Regex("""(rgb|rgba)\(([^)]+)\)""").matchEntire(text) ?: return null
        val values=match.groupValues[2].split(',').map {it.trim().toDoubleOrNull() ?: return null}
        if(values.size!=(if(match.groupValues[1]=="rgba")4 else 3) || values.any {!it.isFinite()})return null
        if(values.take(3).any {it !in 0.0..255.0} || (values.size==4 && values[3]!=1.0))return null
        return 0xff000000.toInt() or (values[0].roundToInt() shl 16) or (values[1].roundToInt() shl 8) or values[2].roundToInt()
    }

    data class PixelRoi(val left:Int,val top:Int,val right:Int,val bottom:Int)
    data class QueryRoi(val left:Float,val top:Float,val right:Float,val bottom:Float)
    data class ViewRoi(val left:Double,val top:Double,val right:Double,val bottom:Double) {
        fun contains(x:Double,y:Double)=x>=left && x<right && y>=top && y<bottom
        /** RectF is float-based. Round inward only, never admit a feature outside the pixel ROI. */
        fun queryRoi():QueryRoi {
            fun lower(value:Double):Float=value.toFloat().let {if(it.toDouble()<value)Math.nextUp(it) else it}
            fun upper(value:Double):Float=value.toFloat().let {if(it.toDouble()>value)Math.nextDown(it) else it}
            return QueryRoi(lower(left),lower(top),upper(right),upper(bottom))
        }
    }
    fun pixelRoi(width:Int,height:Int):PixelRoi {
        require(width>=64 && height>=64) {"CW078_PIXEL_GEOMETRY_TOO_SMALL"}
        return PixelRoi(width*NativeOpeningRasterPixels.ROI_LEFT_PERCENT/100,
            height*NativeOpeningRasterPixels.ROI_TOP_PERCENT/100,
            width*NativeOpeningRasterPixels.ROI_RIGHT_PERCENT/100,
            height*NativeOpeningRasterPixels.ROI_BOTTOM_PERCENT/100)
    }
    /** Map exactly the inspected bitmap pixels back to the visible view rectangle.
     * Integer ROI rounding happens in bitmap space, before either scale/offset.
     */
    fun viewRoi(visibleLeft:Int,visibleTop:Int,visibleWidth:Int,visibleHeight:Int,
        witnessWidth:Int,witnessHeight:Int):ViewRoi {
        require(visibleWidth>0 && visibleHeight>0) {"CW078_VISIBLE_VIEW_GEOMETRY_REQUIRED"}
        val pixels=pixelRoi(witnessWidth,witnessHeight)
        return ViewRoi(visibleLeft+pixels.left.toDouble()*visibleWidth/witnessWidth,
            visibleTop+pixels.top.toDouble()*visibleHeight/witnessHeight,
            visibleLeft+pixels.right.toDouble()*visibleWidth/witnessWidth,
            visibleTop+pixels.bottom.toDouble()*visibleHeight/witnessHeight)
    }

    fun inspect(width:Int,height:Int,backgroundArgb:Int,argb:(Int,Int)->Int):Sample {
        require(width>=64 && height>=64) {"CW078_PIXEL_GEOMETRY_TOO_SMALL"}
        require(backgroundArgb ushr 24==255) {"CW078_OPAQUE_STYLE_BACKGROUND_REQUIRED"}
        var count=0;var opaque=0;var different=0
        var first:Int?=null;var varied=false
        val roi=pixelRoi(width,height)
        for(y in roi.top until roi.bottom) {
            for(x in roi.left until roi.right) {
                val color=argb(x,y);count++
                if(color ushr 24==255) {
                    opaque++
                    if((color and 0xffffff) != (backgroundArgb and 0xffffff))different++
                }
                if(first==null)first=color else if(color!=first)varied=true
            }
        }
        return Sample(count,opaque,different,varied)
    }
}
