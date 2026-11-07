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
    /** Le guide 2027 dédié. */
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

/** Lot D3 : pourquoi un exercice n'a pas de posture rédigée (ancienne planche gardée, ou aucune démonstration). */
@Serializable
data class IllustrationDeclarations(val methodFr: String, val entries: Map<String, String>)

@Serializable
private data class IllustrationAdmissions(val sourceSha: String, val historicalRegisterSha256: String,
    val entries: Map<String, IllustrationEntry>, val poseSha256: Map<String, String> = emptyMap(),
    val reviewedRendersSha256: Map<String, String> = emptyMap(), val reviewers: List<String> = emptyList())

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
    val postureEntries: Map<String, IllustrationEntry> by lazy {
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
        // Admissions suivantes (illustrations 2027) : chacune chaînée à la précédente par son empreinte SHA-256, de taille
        // déclarée, AUTHORED seulement, et pour des exercices jusque-là sans posture rédigée (NONE ou LEGACY).
        CHAINED_ADMISSIONS.fold(raw to lcl25) { (previousBytes, entries), (file, size) ->
            val bytes = requireNotNull(javaClass.getResourceAsStream("/$file")) { "$file absent" }.use { it.readBytes() }
            val next = json.decodeFromString(IllustrationAdmissions.serializer(), bytes.decodeToString())
            val previous = java.security.MessageDigest.getInstance("SHA-256").digest(previousBytes).joinToString("") { "%02x".format(it) }
            require(next.historicalRegisterSha256 == previous && next.entries.size == size && next.entries.all { (id, value) ->
                value.show == IllustrationShow.AUTHORED && value.reasonFr.isNotBlank() && value.reviewed.isNotBlank() &&
                    (entries[id]?.show in setOf(IllustrationShow.NONE, IllustrationShow.LEGACY) ||
                        (file == "illustration-admissions-lcl34.json" && id in setOf("combat_shadow", "swim_freestyle") && id !in entries) ||
                        (file == "illustration-admissions-d35-b6.json" && id in D35_SKETCH_IDS && id !in entries))
            }) { "$file : chaîne d'admission rompue" }
            if(file == "illustration-admissions-d35-b6.json") {
                require(next.entries.keys == D35_SKETCH_IDS && next.poseSha256.keys == D35_SKETCH_IDS &&
                    next.reviewedRendersSha256.keys == D35_SKETCH_IDS && next.reviewers.toSet().size >= 2)
                next.poseSha256.forEach { (id,expected) ->
                    val pose=requireNotNull(javaClass.getResourceAsStream("/poses2027/$id.json")).use { it.readBytes() }
                    val actual=java.security.MessageDigest.getInstance("SHA-256").digest(pose).joinToString("") { "%02x".format(it) }
                    require(actual == expected) { "$id : la posture diffère du document relu" }
                }
                require(next.reviewedRendersSha256.values.all { it.matches(Regex("[0-9a-f]{64}")) })
            }
            bytes to (entries + next.entries)
        }.second
    }

    /** Les postures antérieures restent admises et verrouillées, même si leur fiche reçoit un guide. */
    val effectiveEntries: Map<String, IllustrationEntry> by lazy {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-lcl37.json")).use { it.readBytes() }
        val next = json.decodeFromString(IllustrationAdmissions.serializer(), bytes.decodeToString())
        val previous = requireNotNull(javaClass.getResourceAsStream("/illustration-admissions-lcl36.json")).use { it.readBytes() }
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(previous).joinToString("") { "%02x".format(it) }
        require(next.sourceSha == "26e1fac657119e4b1b5fc8146aa7a0e7584f6c25" && next.historicalRegisterSha256 == hash)
        require(next.entries.keys == setOf("bar_row", "bar_rdl") && next.entries.all { (id, e) ->
            e.show == IllustrationShow.GUIDE && e.reasonFr.isNotBlank() && e.reviewed.isNotBlank() &&
                postureEntries[id]?.show == IllustrationShow.AUTHORED &&
                id in com.programmesport.visual.guide.Guides.IDS &&
                com.programmesport.visual.rig3d.Motions3D.of(id) != null && GuideThumbnails.CHOICES.containsKey(id)
        }) { "L-CL-37 : guide incomplet ou admission inattendue" }
        val accepted = postureEntries + next.entries
        val received = json.decodeFromString(IllustrationAdmissions.serializer(), requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-lcl46.json")).use {it.readBytes().decodeToString()})
        val prior = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        require(received.sourceSha == "77c807ebc93892436630da0e12f5ca1b607220ab" && received.historicalRegisterSha256 == prior)
        require(received.entries.keys == setOf("leg_press", "lat_pulldown"))
        require(received.entries.all { (id,e) -> e.show == IllustrationShow.GUIDE && e.reasonFr.isNotBlank() && e.reviewed.isNotBlank() && id in com.programmesport.visual.guide.Guides.IDS && com.programmesport.visual.rig3d.Motions3D.of(id)!=null && GuideThumbnails.CHOICES.containsKey(id) })
        val group = json.decodeFromString(IllustrationAdmissions.serializer(), requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-lcl47.json")).use { it.readBytes().decodeToString() })
        val machineReceipt = requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-lcl46.json")).use { it.readBytes() }
        val machineHash = java.security.MessageDigest.getInstance("SHA-256").digest(machineReceipt).joinToString("") { "%02x".format(it) }
        require(group.sourceSha == "98d6530d8eabad2ed638a73a1f6509d42195bf4e" && group.historicalRegisterSha256 == machineHash)
        require(group.entries.keys == setOf("farmer", "db_step_up") && group.entries.all { (id,e) ->
            e.show == IllustrationShow.GUIDE && e.reasonFr.isNotBlank() && e.reviewed.isNotBlank() &&
                id in com.programmesport.visual.guide.Guides.IDS && com.programmesport.visual.rig3d.Motions3D.of(id) != null && GuideThumbnails.CHOICES.containsKey(id)
        }) { "L-CL-47 : admission sélective incomplète" }
        val existing = accepted + received.entries + group.entries
        // Claude, 7 novembre 2026 (#285/6699311926) : six guides visuellement admis, huit restent candidats.
        val finalReceipt = requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-lcl47.json")).use { it.readBytes() }
        val finalHash = java.security.MessageDigest.getInstance("SHA-256").digest(finalReceipt).joinToString("") { "%02x".format(it) }
        val claude = json.decodeFromString(IllustrationAdmissions.serializer(),
            requireNotNull(javaClass.getResourceAsStream("/illustration-guide-admissions-claude-20261107.json")).use { it.readBytes().decodeToString() })
        require(claude.sourceSha == "b38b1cf892cbf44fbb204fde7743e9f0283a687c" && claude.historicalRegisterSha256 == finalHash)
        require(claude.entries.keys == setOf("burpee", "box_jump", "front_plank", "goblet_squat", "hip_thrust", "reverse_lunge") && claude.entries.all { (id, entry) ->
            entry.show == IllustrationShow.GUIDE && entry.reasonFr.isNotBlank() && entry.reviewed.isNotBlank() &&
                existing[id]?.show == IllustrationShow.AUTHORED
        }) { "Claude 2026-11-07 : admission historique inattendue" }
        // Claude #285/6699635125 : goblet_squat retourne en réserve V2 ; le verdict historique reste intact.
        val admitted = claude.entries - "goblet_squat"
        require(admitted.all { (id, _) ->
            id in com.programmesport.visual.guide.Guides.IDS && ExerciseMotions.of(id) != null &&
                com.programmesport.visual.rig3d.Motions3D.of(id) != null && GuideThumbnails.CHOICES.containsKey(id)
        }) { "Claude 2026-11-07 : admission sélective incomplète" }
        existing + admitted
    }

    /** Lot C (5), deuxième lot (11), lot D1 (8), lot D2 (16) : dans l'ordre de la chaîne. */
    private val CHAINED_ADMISSIONS = listOf(
        "illustration-admissions-lcl30.json" to 5,
        "illustration-admissions-lcl31.json" to 11,
        "illustration-admissions-lcl32.json" to 8,
        "illustration-admissions-lcl33.json" to 16,
        "illustration-admissions-lcl34.json" to 2,
        "illustration-admissions-lcl36.json" to 9,
        "illustration-admissions-lcl38.json" to 7,
        "illustration-admissions-d35-b6.json" to 4,
    )

    private val D35_SKETCH_IDS = setOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk")

    fun entry(exerciseId: String): IllustrationEntry? = effectiveEntries[exerciseId]

    /** Raison déclarée de chaque exercice sans posture rédigée (LEGACY ou NONE), lot D3. */
    val declarations: IllustrationDeclarations by lazy {
        val text = requireNotNull(javaClass.getResourceAsStream("/illustration-declarations-2027.json")).use { it.readBytes().decodeToString() }
        json.decodeFromString(IllustrationDeclarations.serializer(), text)
    }

    fun declaredLimitFr(exerciseId: String): String? = declarations.entries[exerciseId]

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
