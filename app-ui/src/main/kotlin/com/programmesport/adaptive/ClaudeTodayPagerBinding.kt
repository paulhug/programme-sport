// ADOPTÉ PAR CLAUDE (2026-10-09) : préparation Work `57467b9`, relue et intégrée au produit.

package com.programmesport.adaptive

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.*
import com.programmesport.experience.today.TodayScene

/** Restore a logical page after async composition, without treating restoration as a user swipe.
 * A user tab request is cancellable on motion/lifecycle changes: background completion snaps, never catches up. */
@Composable internal fun bindClaudeTodayPager(pager: PagerState,scene: TodayScene,checkpoint: ClaudeTodayCheckpoint,
    motion: Boolean,settled: (Int)->Unit): (Int)->Unit {
    var syncing by remember(checkpoint.key) {mutableStateOf(true)}
    var request by remember(checkpoint.key) {mutableStateOf<Int?>(null)}
    val currentSettled by rememberUpdatedState(settled)
    LaunchedEffect(scene.pages.map {it.key},checkpoint.key) {
        syncing=true
        try {
            val desired=checkpoint.resolve(scene).page
            if(!pager.isScrollInProgress && pager.currentPage!=desired) pager.scrollToPage(desired)
        } finally {syncing=false}
    }
    LaunchedEffect(pager.settledPage,syncing) {
        if(!syncing && pager.settledPage!=checkpoint.resolve(scene).page) currentSettled(pager.settledPage)
    }
    LaunchedEffect(request,motion) {
        request?.let {page->
            val target=page.coerceIn(scene.pages.indices)
            if(motion) pager.animateScrollToPage(target) else pager.scrollToPage(target)
            request=null
        }
    }
    return {request=it}
}
