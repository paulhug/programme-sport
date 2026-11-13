package com.programmesport

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

data class HealthImportState(
    val access: HealthAccess? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
    val review: HealthImportReview? = null,
    val categories: Set<HealthCategory> = emptySet(),
    val window: HealthWindow? = null,
    val omitted: Int = 0,
    val resumable: Boolean = false,
    val checkedAt: Long? = null,
    /**
     * Vrai quand la derniere operation demandee n'a PAS eu lieu : une autre lecture tenait le
     * verrou partage. Distinct de [error], et distinct d'un resultat.
     *
     * Sans ce drapeau, un appelant ne peut pas faire la difference entre « la source a
     * repondu qu'elle est indisponible » et « on n'a pas regarde ». Le Centre de
     * synchronisation consignait le premier alors que le second s'etait produit : une
     * affirmation non mesuree, exactement ce que la regle de provenance interdit.
     */
    val skipped: Boolean = false,
)

/** Foreground import only. Missing permissions never silently broaden the requested read. */
class HealthImporter(
    private val gateway: HealthGateway,
    private val snapshot: suspend () -> HealthJournalSnapshot,
    private val commit: suspend (HealthImportReview, Map<String, HealthImportChoice>) -> Int,
    private val sync: HealthSynchronizer? = null,
    private val gate: Mutex = Mutex(),
) {
    private val mutable = MutableStateFlow(HealthImportState(resumable = sync != null))
    val state = mutable.asStateFlow()

    private val presentationLock = Any()
    private var presentationRevision = 0L
    private var operationRevision = 0L // Only changed by the owner of gate.
    private class PresentationRetired : CancellationException()

    private fun requirePresentation() = synchronized(presentationLock) {
        if (operationRevision != presentationRevision) throw PresentationRetired()
    }
    private suspend fun publish(next: HealthImportState) {
        currentCoroutineContext().ensureActive()
        synchronized(presentationLock) {
            requirePresentation()
            mutable.value = next
        }
    }
    private fun retirePreview() = synchronized(presentationLock) {
        presentationRevision = Math.addExact(presentationRevision, 1L)
        mutable.value = mutable.value.copy(review = null, message = null, error = false, omitted = 0, skipped = true)
    }
    /** Closing/replacing a source retires pending presentation even while the read gate is held.
     * It never releases that gate or cancels an already admitted journal transaction. */
    fun discardPreview() = retirePreview()

    fun discardPreviewAfterErasure() = retirePreview()

    suspend fun refresh() = operation {
        val access = gateway.access()
        currentCoroutineContext().ensureActive()
        // Retire a known-revoked preview before pending cleanup or the journal snapshot
        // can suspend. Cancellation of that work must not restore the old presentation.
        observeAccess(access)
        val old = mutable.value
        if (sync != null && access.availability == HealthAvailability.AVAILABLE) {
            val pending = sync.pending(access.granted)
            requirePresentation()
            val review = withContext(Dispatchers.Default) { sync.review(pending, snapshot()) }
            val currentAccess = verifyAccess(pending.state.selected)
            val hasPending = review.records.isNotEmpty() || review.deletions.isNotEmpty()
            publish(
                old.copy(
                    access = currentAccess,
                    // Une actualisation qui aboutit efface l'echec de la precedente. Sans
                    // cela l'indicateur est collant : une source reparee continuait d'etre
                    // presentee comme en panne, et un compte rendu de synchronisation lu sur
                    // cet indicateur affirmait un echec qui n'avait plus lieu.
                    error = false,
                    review = if (hasPending) review else null,
                    categories = pending.state.selected,
                    window = pending.state.window,
                    checkedAt = pending.state.checkedAt,
                    message =
                        pending.state.notice
                            ?: if (hasPending)
                                "Aperçu enregistré retrouvé. Vérifiez les changements avant de confirmer."
                            else old.message,
                ))
            return@operation
        }
        val revoked = old.review != null && !access.granted.containsAll(old.categories)
        publish(
            old.copy(
                access = access,
                error = false,
                review = if (revoked) null else old.review,
                message =
                    if (revoked)
                        "Une autorisation a été retirée. L’aperçu est fermé ; le journal est conservé."
                    else old.message,
            ))
    }

    suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) = operation {
        publish(
            mutable.value.copy(
                review = null,
                message = null,
                error = false,
                categories = categories.toSet(),
                window = window,
                omitted = 0,
            ))
        require(categories.isNotEmpty())
        verifyAccess(categories)
        if (sync != null) {
            sync.pending(requireNotNull(mutable.value.access).granted)
            val (checkpoint, omitted) =
                sync.collect(categories, window, snapshot()) {
                    verifyAccess(categories)
                }
            verifyAccess(categories)
            val review = withContext(Dispatchers.Default) { sync.review(checkpoint, snapshot()) }
            verifyAccess(categories) // The journal snapshot/review may have suspended after the prior check.
            publish(
                mutable.value.copy(
                    review = review,
                    omitted = omitted,
                    checkedAt = checkpoint.state.checkedAt,
                    message =
                        checkpoint.state.notice
                            ?: if (review.records.isEmpty() && review.deletions.isEmpty())
                                "Aucun nouveau changement accessible. Aucune valeur n’a été créée."
                            else
                                "Changements enregistrés pour vérification. L’aperçu peut être repris après fermeture.",
                ))
            return@operation
        }
        val result = gateway.read(categories, window)
        require(
            result.records.all {
                it.category in categories && it.at >= window.from && it.at < window.until
            }
        )
        verifyAccess(categories)
        val currentJournal = snapshot()
        val review =
            withContext(Dispatchers.Default) { HealthImport.review(result.records, currentJournal) }
        verifyAccess(categories)
        publish(
            mutable.value.copy(
                review = review,
                omitted = result.omitted,
                message =
                    if (result.records.isEmpty())
                        "Aucune donnée accessible sur cette période. Aucune valeur n’a été créée."
                    else "Lecture terminée. Vérifiez les éléments avant l’import.",
            ))
    }

    suspend fun confirm(choices: Map<String, HealthImportChoice>) = confirm(choices, mutable.value.review)

    /** A UI gesture owns the exact rendered preview, even if the next read has equal entities. */
    suspend fun confirm(choices: Map<String, HealthImportChoice>, expectedReview: HealthImportReview?) = operation {
        fun currentPreview(): Boolean = expectedReview != null && mutable.value.review === expectedReview
        suspend fun retired() {
            publish(mutable.value.copy(skipped = true,
                message = "L’aperçu a changé. Relisez les données puis confirmez l’aperçu actuel."))
        }
        if (!currentPreview()) { retired(); return@operation }
        val current = mutable.value
        val review = requireNotNull(expectedReview)
        verifyAccess(current.categories)
        currentCoroutineContext().ensureActive()
        if (!currentPreview()) { retired(); return@operation }
        require(sync != null || choices.values.any { it.action != HealthImportAction.SKIP })
        val count = commit(review, choices)
        if (sync != null) {
            try {
                sync.acknowledge(review)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                publish(
                    mutable.value.copy(
                        review = null,
                        error = true,
                        message =
                            "Le journal a été enregistré. Le suivi doit être repris : actualisez l’aperçu ; les éléments déjà présents ne seront pas comptés deux fois.",
                    ))
                return@operation
            }
        }
        publish(
            mutable.value.copy(
                review = null,
                message =
                    "Import confirmé : $count ${if (count == 1) "élément enregistré ou associé" else "éléments enregistrés ou associés"}.",
                error = false,
            ))
    }

    suspend fun resetSync() = operation {
        sync?.clear()
        publish(
            mutable.value.copy(
                review = null,
                checkedAt = null,
                message =
                    "Suivi réinitialisé. Le journal est conservé ; la prochaine lecture reprendra la période choisie.",
                error = false,
            ))
    }

    suspend fun disconnect() = operation {
        sync?.clear()
        publish(mutable.value.copy(review = null))
        gateway.disconnect()
        publish(
            HealthImportState(
                access = gateway.access(),
                busy = true,
                resumable = sync != null,
                message =
                    "Accès retiré. Les données déjà importées restent dans votre journal local.",
            ))
    }

    private suspend fun observeAccess(access: HealthAccess) {
        val old = mutable.value
        val revoked = old.review != null &&
            (access.availability != HealthAvailability.AVAILABLE || !access.granted.containsAll(old.categories))
        publish(old.copy(
            access = access,
            review = if (revoked) null else old.review,
            omitted = if (revoked) 0 else old.omitted,
            message = if (revoked)
                "Une autorisation a été retirée. L’aperçu est fermé ; le journal est conservé."
            else old.message,
        ))
    }

    private suspend fun verifyAccess(categories: Set<HealthCategory>): HealthAccess {
        requirePresentation()
        val access = gateway.access()
        currentCoroutineContext().ensureActive()
        observeAccess(access)
        if (
            access.availability != HealthAvailability.AVAILABLE ||
                !access.granted.containsAll(categories)
        )
            throw SecurityException()
        return access
    }

    private suspend fun operation(block: suspend () -> Unit) {
        currentCoroutineContext().ensureActive()
        if (!gate.tryLock()) {
            synchronized(presentationLock) {
                mutable.value = mutable.value.copy(
                    skipped = true,
                    message =
                        "Une lecture est déjà en cours. Réessayez après sa fin ; le journal reste disponible."
                )
            }
            return
        }
        synchronized(presentationLock) {
            operationRevision = presentationRevision
            mutable.value = mutable.value.copy(busy = true, skipped = false)
        }
        try {
            block()
        } catch (_: PresentationRetired) {
            // retirePreview already removed the old presentation and marked this attempt skipped.
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            if (synchronized(presentationLock) {operationRevision != presentationRevision}) return
            var purgeIncomplete = false
            if (e is SecurityException && sync != null) {
                try {
                    val access = gateway.access()
                    publish(mutable.value.copy(access = access))
                    if (access.availability == HealthAvailability.AVAILABLE)
                        sync.pending(access.granted)
                    else purgeIncomplete = true
                } catch (cleanup: Exception) {
                    if (cleanup is CancellationException) throw cleanup
                    purgeIncomplete = true
                }
            }
            val message =
                when {
                    e is SecurityException ->
                        "Autorisation absente ou retirée. Vérifiez les catégories autorisées ; la saisie manuelle reste disponible."
                    e is TimeoutCancellationException ->
                        "Lecture interrompue après le délai prévu. Les changements déjà enregistrés restent disponibles ; réessayez."
                    e.message?.startsWith("Le journal a changé depuis l’aperçu") == true ||
                        e.message?.startsWith("Le suivi Health Connect a changé") == true ->
                        e.message!!
                    sync != null ->
                        "Lecture interrompue. Les changements déjà enregistrés sont conservés pour reprise. Actualisez les autorisations pour retrouver l’aperçu, ou relancez la lecture. Le journal confirmé reste disponible."
                    else ->
                        "Lecture ou import impossible. Aucune écriture partielle. Réessayez, réduisez la période ou utilisez la saisie manuelle."
                }
            publish(
                mutable.value.copy(
                    message =
                        message +
                            if (purgeIncomplete)
                                " Le nettoyage des données en attente n’a pas pu être terminé : actualisez les autorisations ou réinitialisez le suivi."
                            else "",
                    error = true,
                    review = null,
                ))
        } finally {
            // The old operation still owns gate; a skipped contender never became its owner.
            synchronized(presentationLock) { mutable.value = mutable.value.copy(busy = false) }
            gate.unlock()
        }
    }
}
