package com.programmesport.adaptive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Le calcul reste hors Main ; sa continuation et la publication appartiennent au propriétaire UI.
 * Le dispatcher non confiné du banc Compose peut sinon reprendre la frame sur le worker qui termine.
 * Aucune mutation globale de Dispatchers.Main, aucun résultat publié après annulation.
 */
internal suspend fun <T> prepareVisual(calculate: suspend () -> T, publish: (T) -> Unit) =
    withContext(Dispatchers.Main.immediate) {
        val prepared = withContext(Dispatchers.Default) { calculate() }
        currentCoroutineContext().ensureActive()
        publish(prepared)
    }
