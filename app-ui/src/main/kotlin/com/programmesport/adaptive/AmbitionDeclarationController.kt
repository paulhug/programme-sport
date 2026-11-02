package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import com.programmesport.experience.actions.*
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class AmbitionDeclarationRecord(val id: String, val revision: String,
    val configuration: AmbitionConfiguration, val needsReview: Boolean)

/** Volatile P4 owner. A declaration is never a Goal or an automatically selected source. */
internal class AmbitionDeclarationController(
    private val scope: CoroutineScope, private val repo: Repository, private val pack: Pack,
    private val onReceipt: (ActionReceipt) -> Unit, private val onError: (String) -> Unit,
) {
    val records = MutableStateFlow<List<AmbitionDeclarationRecord>>(emptyList())
    val action = MutableStateFlow<ActionView?>(null)
    val receipt = MutableStateFlow<ActionReceipt?>(null)
    val reading = MutableStateFlow(true)
    val notice = MutableStateFlow<String?>(null)
    private val gateway = AssistantGateway()
    private var review: AmbitionDeclarationReview? = null
    private var generation = 0L
    private var preparing: Job? = null
    val confirmationDigest: String? get() = review?.request?.payloadDigest
    val requiresAuthentication: Boolean get() = review?.request?.operation == AssistantOperation.DELETE
    private val observer = scope.launch {
        repo.visible.map { entries -> entries.filter { it.kind == AmbitionDeclarationDrafts.SOURCE_KIND }.map { it.id }.sorted() }
            .distinctUntilChanged().collectLatest {
                reading.value = true; records.value = emptyList()
                try {
                    records.value = withContext(Dispatchers.IO) {
                        repo.currentKinds(setOf(AmbitionDeclarationDrafts.SOURCE_KIND)).map { entry ->
                            val cfg = Codec.json.decodeFromString<AmbitionConfiguration>(entry.payload)
                            AmbitionDeclarationRecord(entry.entity, entry.id, cfg,
                                runCatching { AmbitionDeclarationDrafts.validate(cfg, pack) }.isFailure)
                        }.sortedWith(compareBy({ it.configuration.phrase }, { it.id }))
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    records.value = emptyList(); notice.value = "Les déclarations ne peuvent pas être relues."
                } finally { reading.value = false }
            }
    }

    fun prepare(label: String, scopeId: String, fields: Map<String, String>, sourceId: String?) = prepareReview {
        repo.prepareAmbitionDeclaration(AmbitionDeclarationDrafts.configure(label, scopeId, fields, pack), pack, sourceId)
    }
    fun prepareDelete(sourceId: String) = prepareReview { repo.prepareDeleteAmbitionDeclaration(sourceId, pack) }

    private fun prepareReview(read: suspend () -> AmbitionDeclarationReview) {
        if (action.value?.phase == ActionPhase.WRITING) return
        dismissReview()
        val token = generation
        preparing = scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) { read() }
                if (token != generation) { repo.cancelAmbitionDeclarationReview(prepared); return@launch }
                review = prepared
                action.value = ActionPresentation.prepared(ActionFacts(prepared.capability, prepared.objectFr,
                    prepared.changes(ZoneId.systemDefault()).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, prepared.keptFr))
                    .copy(verbFr = if (prepared.configurationAfter == null) "Supprimer cette déclaration" else "Enregistrer cette déclaration",
                        provenanceFr = prepared.provenance)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                notice.value = e.message ?: "La déclaration ne peut pas être préparée."
            }
        }
    }

    /** The host captures the current digest before optional system authentication. No old approval is reused. */
    fun confirm(expectedDigest: String, systemAuthenticated: Boolean = false) {
        val checked = review ?: return
        if (checked.request.payloadDigest != expectedDigest || action.value?.phase != ActionPhase.PREPARED) return
        review = null
        action.value = action.value?.let(ActionPresentation::writing)
        scope.launch {
            val receipt = try {
                val permit = gateway.approveReviewed(checked.request, systemAuthenticated)
                withContext(Dispatchers.IO) { repo.confirmAmbitionDeclaration(checked, gateway, permit, pack) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                action.value = action.value?.let { ActionPresentation.refused(it, e.message ?: "Écriture refusée.") }
                return@launch
            }
            this@AmbitionDeclarationController.receipt.value = receipt
            action.value = action.value?.let { ActionPresentation.done(it, receipt.message, 0) }
            notice.value = receipt.message
            try { onReceipt(receipt) } catch (e: Exception) {
                if (e is CancellationException) throw e
                onError("Déclaration enregistrée ; l’affichage doit être relu.")
            }
        }
    }

    fun dismissReview() {
        if (action.value?.phase == ActionPhase.WRITING) return
        generation++; preparing?.cancel(); preparing = null
        val previous = review; review = null
        action.value = null; notice.value = null; receipt.value = null
        previous?.let { scope.launch(Dispatchers.IO) { repo.cancelAmbitionDeclarationReview(it) } }
    }
    fun dispose() { dismissReview(); observer.cancel() }
}
