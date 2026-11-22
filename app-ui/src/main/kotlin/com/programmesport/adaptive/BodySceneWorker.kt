package com.programmesport.adaptive

import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Called on Default by the C14 effect. Its exact Job owns every synchronous journal scan,
 * not only the continuation after it: a retired source stops before the next row. */
internal suspend fun readBodyScene(world:SelfWorld,layer:BodyLayer,window:BodyWindow,compare:Boolean):BodyLayerScene {
    val owner=currentCoroutineContext()
    return DigitalBody.scene(world,layer,window,compare) {owner.ensureActive()}
}
