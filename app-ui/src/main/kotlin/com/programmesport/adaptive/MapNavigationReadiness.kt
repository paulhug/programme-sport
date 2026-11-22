package com.programmesport.adaptive

/** Camera callbacks and frame callbacks run on Main. A former viewport's complete frame
 * cannot authorize anticipation for the next one; only a complete frame after idle can. */
internal data class MapNavigationReadiness(val epoch:Long=0,val moving:Boolean=false,val complete:Boolean=false) {
    val ready get()=!moving && complete
    fun move()=MapNavigationReadiness(epoch+1,moving=true)
    fun idle()=copy(moving=false,complete=false)
    fun frame(fullyRendered:Boolean)=if(moving)this else copy(complete=fullyRendered)
    fun reset()=MapNavigationReadiness(epoch+1)
}
