package com.programmesport.adaptive

import com.programmesport.ScreenFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lancer une action d'écran sans pouvoir fermer l'application.
 *
 * ## Pourquoi ce fichier existe
 *
 * `rememberCoroutineScope().launch { … }` est la forme normale d'une action d'écran dans ce
 * projet, et son corps n'est protégé par rien : une exception y remonte jusqu'au gestionnaire
 * d'exceptions du fil principal, et Android ferme le processus. C'est ce qui s'est produit sur
 * la bêta 0.38, `Centre de synchronisation → Vérifier maintenant` : l'écriture du compte rendu
 * jetait une `IllegalArgumentException`, et l'application se fermait.
 *
 * La cause racine de cette écriture est corrigée ailleurs (« sync_run » manquait à
 * [com.programmesport.Journal.kinds]). Ce fichier corrige l'autre moitié : **la frontière
 * absente**. Un défaut de cette famille doit produire un message, pas une fermeture.
 *
 * ## Ce qu'il ne fait pas
 *
 * Il n'avale rien en silence : chaque échec pose une phrase que la personne lit, et une trace
 * bornée que le mode développeur affiche. Un écran qui se tait après un échec est la version
 * discrète du faux succès corrigé au cycle 0.38.
 *
 * Il ne retient pas non plus [VirtualMachineError] : après une `OutOfMemoryError`, prétendre
 * que l'application continue fausserait précisément le diagnostic mémoire dont l'IA locale a
 * besoin. Voir [ScreenFailures.fatal].
 */
internal fun CoroutineScope.launchGuarded(
    report: (String, Throwable) -> Unit,
    action: String,
    block: suspend () -> Unit,
): Job = launch { runGuarded(report, action, block) }

/** La même frontière, pour un écran qui tient déjà le modèle. */
internal fun CoroutineScope.launchGuarded(
    vm: AppModel,
    action: String,
    block: suspend () -> Unit,
): Job = launchGuarded(vm::reportScreenFailure, action, block)

/**
 * La même frontière, à l'intérieur d'une coroutine déjà lancée — typiquement un
 * `LaunchedEffect`, qui lance dans la portée de la composition et n'offre donc pas plus de
 * protection qu'un `onClick`.
 */
internal suspend fun runGuarded(
    report: (String, Throwable) -> Unit,
    action: String,
    block: suspend () -> Unit,
) {
    try {
        block()
    } catch (cancelled: CancellationException) {
        // L'écran s'est refermé, ou une tâche a été remplacée. Ce n'est pas un échec.
        throw cancelled
    } catch (error: Throwable) {
        if (ScreenFailures.fatal(error)) throw error
        report(action, error)
    }
}

/** La même frontière, pour un écran qui tient déjà le modèle. */
internal suspend fun runGuarded(vm: AppModel, action: String, block: suspend () -> Unit) =
    runGuarded(vm::reportScreenFailure, action, block)
