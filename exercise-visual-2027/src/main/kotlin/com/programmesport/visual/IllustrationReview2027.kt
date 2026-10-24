package com.programmesport.visual

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/*
 * Registre de revue des illustrations (L-CL-22, après la bêta Galaxy 0.47).
 *
 * Une illustration d'exercice n'est montrée que si une revue visuelle l'a admise, phase par phase (Départ, Geste,
 * Retour), contre le nom, les consignes écrites, la vue annoncée et les muscles. Un test qui passe ne suffit jamais.
 * Ce qui n'est pas admis n'est pas montré — ni en figure 2027, ni par l'ancienne planche si elle est fausse elle aussi :
 * la fiche garde alors ses consignes écrites, et dit que la démonstration est retirée.
 *
 * Ce registre est une revue VISUELLE (relecteurs et contradicteur), pas une validation biomécanique professionnelle.
 */

/** Ce que la fiche peut montrer pour un exercice. */
enum class IllustrationShow {
    /** Le guide 2027 dédié (cinq exercices). */
    GUIDE,
    /** La posture rédigée en angles articulaires (`poses2027/<id>.json`). */
    AUTHORED,
    /** L'ancienne planche de poses, admise telle quelle. */
    LEGACY,
    /** Rien : aucune démonstration fidèle n'existe encore ; les consignes écrites restent. */
    NONE,
}

@Serializable
data class IllustrationEntry(
    val show: IllustrationShow,
    /** Pourquoi, en une phrase (lisible par l'audit ; jamais montré comme une caution médicale). */
    val reasonFr: String,
    /** Défauts relevés sur ce qui était livré en 0.47 (inventaire). */
    val issuesFr: List<String> = emptyList(),
    /** Ce qui était montré en 0.47 : guide, rig (figure convertie) ou legacy (planche). */
    val shipped047: String = "legacy",
    /** Verdict de la revue sur ce qui était livré en 0.47 : CORRECT, MINOR, MISLEADING, INCORRECT, UNVERIFIABLE. */
    val verdict047: String = "UNVERIFIABLE",
    /** Date de la revue (AAAA-MM-JJ). */
    val reviewed: String,
)

@Serializable
data class IllustrationRegister(val version: String, val methodFr: String, val entries: Map<String, IllustrationEntry>)

@Serializable
private data class IllustrationAdmissions(val sourceSha: String, val historicalRegisterSha256: String,
    val entries: Map<String, IllustrationEntry>)

object IllustrationReview2027 {
    private val json = Json { ignoreUnknownKeys = false }

    val register: IllustrationRegister by lazy {
        val text = IllustrationReview2027::class.java.getResourceAsStream("/illustration-review-2027.json")?.bufferedReader()?.use { it.readText() }
            ?: error("illustration-review-2027.json absent")
        json.decodeFromString(IllustrationRegister.serializer(), text)
    }

    /** Ce que la revue admet pour [exerciseId] ; un exercice absent du registre n'est pas montré. */
    fun show(exerciseId: String): IllustrationShow = entry(exerciseId)?.show ?: IllustrationShow.NONE

    /** Les nouvelles admissions ne modifient ni le snapshot ni ses preuves historiques. */
    val effectiveEntries: Map<String, IllustrationEntry> by lazy {
        val raw = requireNotNull(javaClass.getResourceAsStream("/illustration-admissions-lcl25.json")).use { it.readBytes() }
        val extra = json.decodeFromString(IllustrationAdmissions.serializer(), raw.decodeToString())
        val historical = requireNotNull(javaClass.getResourceAsStream("/illustration-review-2027.json")).use { it.readBytes() }
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(historical).joinToString("") { "%02x".format(it) }
        require(extra.sourceSha == "abb08de0f36db288fe294b619f183f30ed66c3e2" && extra.historicalRegisterSha256 == hash)
        require(extra.entries.size == 54 && extra.entries.all { (id, value) ->
            value.show == IllustrationShow.AUTHORED && value.reasonFr.isNotBlank() && value.reviewed.isNotBlank() &&
                register.entries[id]?.show in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY)
        })
        val lcl25 = register.entries + extra.entries
        // Lot C (Santé, sources et pédagogie 2027) : cinq postures de plus, chaînées à l'admission L-CL-25 par son empreinte.
        val lotC = requireNotNull(javaClass.getResourceAsStream("/illustration-admissions-lcl30.json")).use { it.readBytes() }
        val more = json.decodeFromString(IllustrationAdmissions.serializer(), lotC.decodeToString())
        val previous = java.security.MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { "%02x".format(it) }
        require(more.historicalRegisterSha256 == previous && more.entries.size == 5 && more.entries.all { (id, value) ->
            value.show == IllustrationShow.AUTHORED && value.reasonFr.isNotBlank() && value.reviewed.isNotBlank() &&
                lcl25[id]?.show in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY)
        })
        val withLotC = lcl25 + more.entries
        // Deuxième lot d'illustrations 2027 (machines guidées, haltères) : onze postures, chaînées au lot C par son empreinte.
        val lot2 = requireNotNull(javaClass.getResourceAsStream("/illustration-admissions-lcl31.json")).use { it.readBytes() }
        val second = json.decodeFromString(IllustrationAdmissions.serializer(), lot2.decodeToString())
        val previousLotC = java.security.MessageDigest.getInstance("SHA-256").digest(lotC).joinToString("") { "%02x".format(it) }
        require(second.historicalRegisterSha256 == previousLotC && second.entries.size == 11 && second.entries.all { (id, value) ->
            value.show == IllustrationShow.AUTHORED && value.reasonFr.isNotBlank() && value.reviewed.isNotBlank() &&
                withLotC[id]?.show in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY)
        })
        withLotC + second.entries
    }

    fun entry(exerciseId: String): IllustrationEntry? = effectiveEntries[exerciseId]

    private val figures = ConcurrentHashMap<String, Result<AuthoredFigure>>()

    /** La planche rédigée, si elle existe et ne bloque sur rien (limites, appuis, sol). */
    fun authored(exerciseId: String): AuthoredFigure? = figures.getOrPut(exerciseId) {
        runCatching {
            fun resource(path: String) = IllustrationReview2027::class.java.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() }
            val text = resource("/poses2027/$exerciseId.json") ?: error("aucune posture rédigée pour $exerciseId")
            AuthoredPose2027.build(AuthoredPose2027.parse(text) { resource("/poses2027/" + AuthoredPose2027.specPath(it)) })
                .also { require(it.blocking.isEmpty()) { "posture bloquée : ${it.blocking}" } }
        }
    }.getOrNull()
}
