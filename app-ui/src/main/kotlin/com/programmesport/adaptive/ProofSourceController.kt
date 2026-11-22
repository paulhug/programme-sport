package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ProofInspectionState(val source: ProofSource, val busy: Boolean = false,
    val scene: ProofInspectionScene? = null, val errorFr: String? = null) {
    override fun toString() = "ProofInspectionState(REDACTED)"
}

/** The host keeps the Ambition page in place. Closing only dismisses this consultation. */
internal class ProofSourceController(private val scope: CoroutineScope,
    private val reader: ProofSourceReader, private val pack: Pack) {
    private val mutableState = MutableStateFlow<ProofInspectionState?>(null)
    val state = mutableState.asStateFlow()
    private var work: Job? = null
    private var generation = 0L

    fun open(source: ProofSource) = load(source, false)
    fun openCurrentVersion() { state.value?.scene?.takeIf { it.canOpenCurrent }?.let {
        state.value?.source?.let { source -> load(source, true) }
    } }
    fun close() { ++generation; work?.cancel(); work = null; mutableState.value = null }

    private fun load(source: ProofSource, current: Boolean) {
        val token = ++generation
        work?.cancel()
        mutableState.value = ProofInspectionState(source, busy = true)
        work = scope.launch {
            try {
                reader.observe(SourceRef(source.kind, source.id, source.revision, source.at), current).collect { read ->
                    val scene = withContext(Dispatchers.Default) { scene(read) }
                    if (token == generation) mutableState.value = ProofInspectionState(source, scene = scene)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (token == generation) mutableState.value = ProofInspectionState(source,
                    errorFr = "Cette source ne peut pas être consultée. Elle n’est remplacée par aucune autre mesure.")
            }
        }
    }

    private fun scene(read: ProofSourceRead): ProofInspectionScene {
        val content = read.entry?.let { ProofInspectionScenes.content(read.reference, it, pack) }
        val (status, notice) = when (read.status) {
            ProofSourceStatus.EXACT_CURRENT -> "Version citée · actuelle" to "La version citée a été retrouvée exactement dans le journal. Consultation sans modification."
            ProofSourceStatus.EXACT_ARCHIVED -> "Version citée · historique" to "Cette version est celle de la preuve citée. Une autre version courante existe ; elle n’est pas substituée à ce contenu."
            ProofSourceStatus.CURRENT_DISTINCT -> "Version actuelle · consultation distincte" to "Tu as choisi de consulter la version courante. Elle ne remplace pas la révision de la preuve d’origine."
            ProofSourceStatus.DISTINCT_ARCHIVED -> "Version consultée · historique distinct" to "Une modification a été enregistrée depuis ton choix. La version consultée reste conservée ; aucune nouvelle valeur ne lui est substituée."
            ProofSourceStatus.REFERENCE_UNSPECIFIED -> "Révision de la preuve non fournie" to "La référence ne permet pas d’identifier sa version exacte. Aucune mesure courante n’est ouverte automatiquement."
            ProofSourceStatus.REVISION_UNAVAILABLE -> "Révision citée introuvable" to "La révision n’est pas retrouvée dans le journal local. Une version de protocole n’est pas une révision de mesure."
            ProofSourceStatus.REVISION_MISMATCH -> "Référence non concordante" to "L’identité, la révision ou la date ne correspond pas à la source citée. Aucune autre mesure ne la remplace."
            ProofSourceStatus.DELETED -> "Source supprimée" to "Cette source a été supprimée du journal. La mesure et ses anciennes valeurs ne sont pas rouvertes ici."
            ProofSourceStatus.MISSING -> "Source non disponible" to "Cette source n’est plus présente dans le journal consultable. Elle reste inconnue."
            ProofSourceStatus.INACCESSIBLE -> "Source privée ou domaine non accessible" to "Cette source n’est pas consultable depuis cette feuille. Aucun accès Santé ni consentement supplémentaire n’est demandé."
            ProofSourceStatus.UNSUPPORTED -> "Source non consultable ici" to "Cette référence n’identifie pas une mesure canonique prise en charge. Elle n’est pas remplacée par une mesure voisine."
        }
        return ProofInspectionScene(content?.titleFr ?: "Source de la preuve", status, notice,
            content?.fields.orEmpty(), read.canOpenCurrent,
            read.status in setOf(ProofSourceStatus.EXACT_CURRENT, ProofSourceStatus.EXACT_ARCHIVED))
    }
}
