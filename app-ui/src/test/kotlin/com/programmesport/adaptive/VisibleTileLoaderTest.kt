package com.programmesport.adaptive

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class VisibleTileLoaderTest {
    @Test fun slowTileDoesNotBlockOtherVisibleTilesAndCancelledViewportCannotPublishLateResult()=runBlocking {
        val slow=CompletableDeferred<Unit>();val fast=CompletableDeferred<Unit>();val seen=mutableListOf<Int>()
        val viewport=launch {
            loadVisibleTiles(listOf(1,2,2),fetch={ key -> if(key==1)slow.await();key },ready={ key,_ -> seen+=key;fast.complete(Unit) })
        }
        withTimeout(2000) { fast.await() }
        assertEquals(listOf(2),seen)
        viewport.cancelAndJoin();slow.complete(Unit);yield()
        assertEquals(listOf(2),seen)
    }
}
