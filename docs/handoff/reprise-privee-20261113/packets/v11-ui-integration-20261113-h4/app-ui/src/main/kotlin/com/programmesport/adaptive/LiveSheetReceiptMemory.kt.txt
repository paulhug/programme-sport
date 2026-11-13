package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmesport.Session
import com.programmesport.experience.training.LiveReceiptEpochs
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Only an opaque key enters saveable state. Source and accepted-write receipts stay in the Activity VM's RAM. */
internal class LiveSheetReceiptMemory : ViewModel() {
    internal class Record(val key: String, val source: Session, val kind: String, val epoch: Long) {
        var pending by mutableStateOf(false)
        var saved by mutableStateOf(false)
        var error by mutableStateOf<String?>(null)
        var attempt: Any? = null
    }
    internal class Attempt(val record: Record, val token: Any)
    private val epoch = LiveReceiptEpochs()
    private var epochs: StateFlow<Long>? = null
    private var epochJob: Job? = null
    private val records = linkedMapOf<String, Record>()
    private fun ensureEpoch(value: Long): Boolean = when (epoch.observe(value)) {
        LiveReceiptEpochs.Observation.STALE -> false
        LiveReceiptEpochs.Observation.CURRENT -> true
        LiveReceiptEpochs.Observation.ADVANCED -> { records.clear(); true }
    }
    fun bindEpoch(flow: StateFlow<Long>) {
        if (epochs === flow) return
        epochJob?.cancel(); epochs = flow
        if (epoch.bind(flow)) records.clear()
        epochJob = viewModelScope.launch { flow.collect { ensureEpoch(it) } }
    }
    fun record(key: String, source: Session, kind: String, currentEpoch: Long): Record {
        if (!ensureEpoch(currentEpoch)) return Record(key, source, kind, currentEpoch)
        return records.getOrPut(key) { Record(key, source, kind, currentEpoch) }.also {
            while (records.size > 8) records.remove(records.keys.first())
        }
    }
    /** Reading an opaque opening key never creates a source or retires a newer epoch. */
    fun find(key: String, currentEpoch: Long): Record? {
        if (!ensureEpoch(currentEpoch)) return null
        return records[key]?.takeIf { it.epoch == currentEpoch }
    }
    fun owns(record: Record, currentEpoch: Long) = records[record.key] === record && record.epoch == currentEpoch
    fun begin(record: Record, currentEpoch: Long): Attempt? {
        if (!owns(record, currentEpoch) || record.pending || record.saved) return null
        val token = Any()
        record.attempt = token; record.pending = true; record.error = null
        return Attempt(record, token)
    }
    fun complete(attempt: Attempt, currentEpoch: Long, error: String? = null) {
        val record = attempt.record
        if (records[record.key] !== record || record.epoch != currentEpoch || record.attempt !== attempt.token) return
        record.attempt = null; record.pending = false; record.error = error; record.saved = error == null
    }
    fun retire(record: Record) { if (records[record.key] === record) records.remove(record.key) }
}

internal class LiveSheetReceipt(private val memory: LiveSheetReceiptMemory, val record: LiveSheetReceiptMemory.Record,
    private val epoch: () -> Long, private val replaceKey: () -> Unit, private val admittedEpoch: Long = record.epoch) {
    val source get() = record.source
    val pending get() = record.pending
    val saved get() = record.saved
    val error get() = record.error
    fun belongs(session: Session, kind: String) = record.source.id == session.id && record.kind == kind &&
        memory.owns(record, epoch()) && admittedEpoch == epoch()
    fun begin() = if (admittedEpoch == epoch()) memory.begin(record, epoch()) else null
    fun saved(attempt: LiveSheetReceiptMemory.Attempt) = memory.complete(attempt, epoch())
    fun failed(attempt: LiveSheetReceiptMemory.Attempt, error: String) = memory.complete(attempt, epoch(), error)
    fun retire() {
        val currentEpoch = epoch()
        if (admittedEpoch == currentEpoch && memory.owns(record, currentEpoch)) {
            memory.retire(record); replaceKey()
        }
    }
}

@Composable
internal fun rememberLiveSheetReceipt(vm: AppModel, session: Session, kind: String): LiveSheetReceipt {
    val memory: LiveSheetReceiptMemory = viewModel(key = "training-live-sheet-receipts")
    memory.bindEpoch(vm.dataEpoch)
    val epoch by vm.dataEpoch.collectAsStateWithLifecycle()
    val observedEpoch by vm.dataEpoch.collectAsState()
    val currentEpoch = maxOf(epoch, observedEpoch)
    var key by rememberSaveable(session.id, kind) { mutableStateOf(UUID.randomUUID().toString()) }
    var openingEpoch by rememberSaveable(session.id, kind) { mutableLongStateOf(currentEpoch) }
    val record = if (openingEpoch == currentEpoch) memory.record(key, session, kind, currentEpoch)
        else remember(key, session.id, kind, openingEpoch, currentEpoch) { LiveSheetReceiptMemory.Record(key, session, kind, openingEpoch) }
    return remember(memory, record, vm, openingEpoch) { LiveSheetReceipt(memory, record, { vm.dataEpoch.value }, {
        key = UUID.randomUUID().toString(); openingEpoch = vm.dataEpoch.value
    }, openingEpoch) }
}
