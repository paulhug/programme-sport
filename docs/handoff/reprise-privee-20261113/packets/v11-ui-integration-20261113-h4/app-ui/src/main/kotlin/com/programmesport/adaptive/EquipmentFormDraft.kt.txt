package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*

/** Existing equipment identity, explicit comparison conventions and private per-convention drafts. */
internal class EquipmentFormDraft(val source: Equipment) {
    private data class Values(val mode: String, val values: String, val minimum: String, val maximum: String,
        val tare: String, val bands: String)
    var kind by mutableStateOf(source.kind)
        private set
    var mode by mutableStateOf(if (source.hasRange || source.values.isEmpty()) "range" else "list")
        private set
    var values by mutableStateOf(source.values.joinToString(" ; ", transform = ObservationFormValues::editableValue))
        private set
    var minimum by mutableStateOf((source.minKg ?: source.values.minOrNull())?.let(ObservationFormValues::editableValue).orEmpty())
        private set
    var maximum by mutableStateOf((source.maxKg ?: source.values.maxOrNull())?.let(ObservationFormValues::editableValue).orEmpty())
        private set
    var tare by mutableStateOf(source.tare?.let(ObservationFormValues::editableValue).orEmpty())
        private set
    var bands by mutableStateOf(source.bands.joinToString(" ; "))
        private set
    var confirmed by mutableStateOf(source.confirmed)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var discard by mutableStateOf(false)
    val canUseRange get() = kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN)
    val useRange get() = canUseRange && mode == "range"
    private val byKind = mutableMapOf<LoadKind, Values>()
    private val byTare = mutableMapOf<String, Values>()
    private val initial = signature()
    val changed get() = signature() != initial
    private fun signature() = listOf(kind.name, mode, values, minimum, maximum, tare, bands, confirmed.toString())
    private fun current() = Values(mode, values, minimum, maximum, tare, bands)
    private fun restore(value: Values) {
        mode = value.mode; values = value.values; minimum = value.minimum; maximum = value.maximum
        tare = value.tare; bands = value.bands
    }
    private fun recheck(text: String) { confirmed = false; notice = text; error = null }
    fun selectKind(value: String) {
        val selected = LoadKind.valueOf(value)
        if (selected == kind) return
        byKind[kind] = current()
        kind = selected
        restore(byKind[selected] ?: Values("list", "", "", "", "", ""))
        recheck("Cette convention garde son propre brouillon. Aucune charge par main, charge totale ou résistance d’élastique n’a été convertie. Vérifie à nouveau ce matériel.")
    }
    fun selectMode(value: String) {
        if (value == mode) return
        require(value in setOf("range", "list"))
        mode = value
        recheck("Une plage et une liste de paliers précis décrivent des disponibilités différentes. Vérifie ce choix avant de le confirmer.")
    }
    fun updateTare(value: String) {
        if (value == tare) return
        if (decimal(value) != null && decimal(value) == decimal(tare)) { tare = value; return }
        byTare[tare] = current()
        val kept = byTare[value]
        tare = value; values = kept?.values.orEmpty(); minimum = kept?.minimum.orEmpty(); maximum = kept?.maximum.orEmpty()
        recheck("La tare a changé. Renseigne ou relis les charges totales pour cette barre ; aucune masse n’a été ajoutée ou soustraite aux anciennes valeurs.")
    }
    // An explicitly edited list for the SAME convention/tare keeps the acquired on-site state.
    fun updateValues(value: String) { values = value; error = null }
    fun updateMinimum(value: String) { minimum = value; error = null }
    fun updateMaximum(value: String) { maximum = value; error = null }
    fun updateBands(value: String) {
        if (value != bands) { bands = value; recheck("Les élastiques identifiés ont changé. Vérifie à nouveau les niveaux réellement disponibles ; aucun équivalent en kg n’est calculé.") }
    }
    fun value(): Equipment {
        val newTare = when {
            kind == LoadKind.BAR_TOTAL -> requireNotNull(decimal(tare)?.takeIf { it > 0 }) {
                "Indique la masse connue de la barre seule ; sinon choisis les disques ajoutés, tare inconnue."
            }
            kind == LoadKind.ADDED_UNKNOWN_TARE -> null
            kind == source.kind -> source.tare
            else -> null
        }
        val sameDefinition = kind == source.kind && newTare == source.tare
        val sourceMode = if (source.hasRange || source.values.isEmpty()) "range" else "list"
        val sameCharges = sameDefinition && mode == sourceMode &&
            values == source.values.joinToString(" ; ", transform = ObservationFormValues::editableValue) &&
            minimum == (source.minKg ?: source.values.minOrNull())?.let(ObservationFormValues::editableValue).orEmpty() &&
            maximum == (source.maxKg ?: source.values.maxOrNull())?.let(ObservationFormValues::editableValue).orEmpty()
        val numeric = canUseRange
        val typedValues = if (!numeric || useRange || values.isBlank()) emptyList() else values.split(';').map {
            requireNotNull(decimal(it)) { "Relis chaque palier en kg, séparé par ;" }.also { kg ->
                require(kg >= 0) { "Une charge ne peut pas être négative." }
                require(kind != LoadKind.BAR_TOTAL || kg >= requireNotNull(newTare)) { "Une charge totale ne peut pas être inférieure à la tare connue." }
            }
        }.distinct().sorted()
        val levels = if (kind == source.kind && bands == source.bands.joinToString(" ; ")) source.bands
            else bands.split(';').map { it.trim() }.filter(String::isNotBlank).distinct()
        val result = source.copy(kind = kind, tare = newTare,
            values = if (sameCharges) source.values else typedValues,
            minKg = if (sameCharges) source.minKg else if (useRange) minimum.takeIf(String::isNotBlank)?.let {
                requireNotNull(decimal(it)) { "Vérifie la charge minimale." }
            } else null,
            maxKg = if (sameCharges) source.maxKg else if (useRange) maximum.takeIf(String::isNotBlank)?.let {
                requireNotNull(decimal(it)) { "Vérifie la charge maximale." }
            } else null,
            bands = if (kind == LoadKind.BAND || kind == source.kind) levels else emptyList(), confirmed = confirmed)
        require(result.valid()) { "Vérifie les bornes, les charges et la tare connue." }
        require(!confirmed || when (kind) {
            LoadKind.BODYWEIGHT, LoadKind.EQUIPMENT_UNKNOWN -> true
            LoadKind.BAND -> levels.isNotEmpty() && levels.all(String::isNotBlank)
            else -> if (useRange) result.hasRange else result.values.isNotEmpty()
        }) { "Renseigne les charges ou niveaux réellement disponibles avant de confirmer leur vérification." }
        return result
    }
    companion object {
        val kinds = linkedMapOf(
            LoadKind.BAR_TOTAL.name to "Barre · charge totale, barre comprise",
            LoadKind.ADDED_UNKNOWN_TARE.name to "Barre · disques ajoutés, tare inconnue",
            LoadKind.PAIR.name to "Paire · kg par main",
            LoadKind.MACHINE.name to "Machine · charge affichée",
            LoadKind.OBJECT.name to "Objet · masse de l’objet",
            LoadKind.BAND.name to "Élastiques · niveaux identifiés",
            LoadKind.BODYWEIGHT_PLUS.name to "Lest ajouté au poids du corps",
            LoadKind.BODYWEIGHT.name to "Poids du corps · sans charge chiffrée",
            LoadKind.EQUIPMENT_UNKNOWN.name to "Matériel identifié · convention inconnue")
    }
}
