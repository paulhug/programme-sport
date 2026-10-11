package com.programmesport.place

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Magasin local d'index de lieux versionnés par pack (base mondiale, FR, FJ…), candidat pour Work (java.io seul, JVM/Android).
 * - manifeste JSON = seule vérité de l'actif ; écrit en fichier temporaire puis renommé (ATOMIC_MOVE) ;
 * - installation : copie bornée → empreinte SHA-256 vérifiée → index réellement chargeable → bascule ; sinon rien ne change ;
 * - version précédente conservée pour retour arrière ; anciennes versions au-delà purgées ;
 * - vérification à l'ouverture : un pack corrompu/absent est écarté et signalé, les autres restent utilisables ;
 * - péremption : date des données source + catalogue distant facultatif (fourni par Work, aucun réseau ici) ;
 * - attribution par pack (licence CC BY 4.0 GeoNames, ODbL si pack OSM) toujours renvoyée avec les index ouverts.
 */
class PlaceIndexStore(private val root: File, private val clock: () -> Instant = Instant::now) {
    private val storeLock = StoreLock.of(root)
    data class PackMeta(val pack: String, val version: Int, val sha256: String, val bytes: Long, val dataDate: LocalDate,
                        val sourceSha256: String, val licence: String, val attributionFr: String)
    data class Entry(val active: PackMeta, val previous: PackMeta?)
    enum class Health { OK, MISSING, CORRUPT, UNREADABLE, INVALID_ENTRY }
    data class Opened(val indexes: Map<String, GeoNamesIndex>, val health: Map<String, Health>, val attributionsFr: List<String>, val notesFr: List<String>) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(notesFr)
    }
    sealed interface Install {
        data class Installed(val meta: PackMeta, val replaced: PackMeta?) : Install
        data class Rejected(val reasonFr: String) : Install {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(listOf(reasonFr))
    }
    }
    enum class Freshness { CURRENT, UPDATE_AVAILABLE, STALE, NOT_INSTALLED }

    private val manifestFile get() = File(root, "manifest.json")

    /** Lecture TYPÉE du manifeste (GEO-STORE-01/02) : jamais d'exception ; chaque entrée validée isolément. */
    data class ManifestRead(val entries: Map<String, Entry>, val invalidEntries: Map<String, String>, val schemaErrorFr: String?,
                            internal val rawInvalid: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap())

    private val packsRoot: File get() = File(root, "packs")

    /**
     * Chemin d'un pack CONFINÉ (GEO-STORE-03) : nom et version revalidés (aussi pour les métadonnées relues du disque),
     * chemin canonique strictement sous `root/packs`, aucun lien symbolique sur le chemin. Null = refus.
     */
    private fun packFile(m: PackMeta): File? {
        if (!PACK_NAME.matches(m.pack) || m.version !in 1..1_000_000_000) return null
        val base = try { packsRoot.canonicalFile } catch (e: java.io.IOException) { return null }
        val dir = File(packsRoot, m.pack); val f = File(dir, "${m.version}.gnx")
        for (x in listOf(packsRoot, dir, f)) if (Files.isSymbolicLink(x.toPath())) return null
        val c = try { f.canonicalFile } catch (e: java.io.IOException) { return null }
        return f.takeIf { c.parentFile?.parentFile == base && c.parentFile.name == m.pack }
    }
    /** Suppression seulement d'un fichier d'index (.gnx / .gnx.part) confiné sous `root/packs/<pack>/`, jamais d'un lien. */
    private fun safeDelete(f: File?) {
        if (f == null || !(f.name.endsWith(".gnx") || f.name.endsWith(".gnx.part")) || Files.isSymbolicLink(f.toPath())) return
        val base = try { packsRoot.canonicalFile } catch (e: java.io.IOException) { return }
        val c = try { f.canonicalFile } catch (e: java.io.IOException) { return }
        if (c.parentFile?.parentFile == base && !Files.isSymbolicLink(f.parentFile.toPath())) c.delete()
    }

    private fun validMeta(key: String, m: PackMeta): String? = when {
        !PACK_NAME.matches(m.pack) -> "nom de pack invalide"
        m.pack != key -> "pack « ${m.pack} » rangé sous « $key »"
        m.version < 1 -> "version invalide"
        !Regex("^[0-9a-f]{64}$").matches(m.sha256) -> "empreinte invalide"
        m.bytes < 0 -> "taille invalide"
        packFile(m) == null -> "chemin hors du magasin"
        else -> null
    }

    fun readManifest(): ManifestRead = storeLock.with {
        if (SafeFiles.isLink(manifestFile)) return ManifestRead(emptyMap(), emptyMap(), "Manifeste des index remplacé par un lien : ignoré, aucun index ouvert.")
        if (!manifestFile.isFile) return ManifestRead(emptyMap(), emptyMap(), null)
        val o = try { Json.parseToJsonElement(manifestFile.readText()).jsonObject } catch (e: Exception) {
            return ManifestRead(emptyMap(), emptyMap(), "Manifeste des index illisible : aucun index ouvert, réinstallation nécessaire.") }
        val format = (o["format"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val packs = o["packs"] as? JsonObject
        if (format != FORMAT || packs == null)
            return ManifestRead(emptyMap(), emptyMap(), "Manifeste des index illisible : format inconnu (${format ?: "absent"}), aucun index ouvert.")
        fun meta(x: JsonObject): PackMeta {
            fun s(k: String) = (x[k] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: throw IllegalArgumentException("champ « $k » absent")
            return PackMeta(s("pack"), s("version").toIntOrNull() ?: throw IllegalArgumentException("version"), s("sha256"),
                s("bytes").toLongOrNull() ?: throw IllegalArgumentException("taille"), LocalDate.parse(s("dataDate")), s("sourceSha256"), s("licence"), s("attributionFr"))
        }
        val ok = linkedMapOf<String, Entry>(); val bad = linkedMapOf<String, String>(); val raw = linkedMapOf<String, kotlinx.serialization.json.JsonElement>()
        packs.forEach { (k, v) ->
            val reason = try {
                val e = v as? JsonObject ?: throw IllegalArgumentException("entrée non objet")
                val act = meta(e["active"] as? JsonObject ?: throw IllegalArgumentException("actif absent"))
                val prev = e["previous"]?.let { it as? JsonObject ?: throw IllegalArgumentException("précédent invalide") }?.let(::meta)
                (validMeta(k, act) ?: prev?.let { validMeta(k, it) })?.let { throw IllegalArgumentException(it) }
                ok[k] = Entry(act, prev); null
            } catch (e: Exception) { e.message ?: e.javaClass.simpleName }
            if (reason != null) { bad[k] = reason; raw[k] = v }
        }
        return ManifestRead(ok, bad, null, raw)
    }

    /** Entrées VALIDES seulement (compatibilité) ; voir [readManifest] pour les entrées écartées. */
    fun manifest(): Map<String, Entry> = storeLock.with { readManifest().entries }

    private fun writeManifest(m: Map<String, Entry>, keepInvalid: Map<String, kotlinx.serialization.json.JsonElement> = readManifest().rawInvalid) {
        root.mkdirs()
        fun JsonObject.Companion.of(p: PackMeta) = buildJsonObject {
            put("pack", p.pack); put("version", p.version.toString()); put("sha256", p.sha256); put("bytes", p.bytes.toString())
            put("dataDate", p.dataDate.toString()); put("sourceSha256", p.sourceSha256); put("licence", p.licence); put("attributionFr", p.attributionFr)
        }
        val json = buildJsonObject {
            put("format", FORMAT); put("writtenAt", clock().toString())
            // Entrées invalides recopiées telles quelles (preuve conservée, jamais « réparées » en silence).
            putJsonObject("packs") { keepInvalid.filterKeys { it !in m }.forEach { (k, v) -> put(k, v) }
                m.toSortedMap().forEach { (k, e) -> put(k, buildJsonObject { put("active", JsonObject.of(e.active)); e.previous?.let { put("previous", JsonObject.of(it)) } }) } }
        }
        SafeFiles.writeAtomically(manifestFile, File(root, "manifest.json.tmp")) { it.write(json.toString().toByteArray()) }
    }

    private fun sha(f: File): String = MessageDigest.getInstance("SHA-256").let { md -> f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }; md.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } }

    /** Installe un pack ; `expected` vient du catalogue (empreinte, version, date…). Atomique : succès complet ou aucun changement. */
    fun install(data: InputStream, expected: PackMeta, maxBytes: Long = 200L shl 20): Install = storeLock.with {
        require(PACK_NAME.matches(expected.pack)) { "Nom de pack invalide" }
        val read = readManifest()
        if (read.schemaErrorFr != null) return Install.Rejected(read.schemaErrorFr + " Installation refusée pour ne pas écraser le manifeste.")
        if (expected.pack in read.invalidEntries) return Install.Rejected("Entrée de manifeste invalide pour « ${expected.pack} » : installation refusée.")
        val target = packFile(expected) ?: return Install.Rejected("Chemin de pack hors du magasin : refusé.")
        val cur = read.entries[expected.pack]
        if (cur != null && expected.version <= cur.active.version) return Install.Rejected("Version ${expected.version} non plus récente que ${cur.active.version}")
        val dir = target.parentFile.apply { mkdirs() }
        if (Files.isSymbolicLink(dir.toPath()) || packFile(expected) != target) return Install.Rejected("Dossier de pack non sûr : refusé.")
        val tmp = File(dir, "${expected.version}.gnx.part")
        try {
            var n = 0L
            SafeFiles.createFresh(tmp).use { ch -> val o = java.nio.channels.Channels.newOutputStream(ch); val b = ByteArray(1 shl 16)
                while (true) { val r = data.read(b); if (r < 0) break; n += r; if (n > maxBytes) return Install.Rejected("Pack trop volumineux (> $maxBytes octets)"); o.write(b, 0, r) }; o.flush(); ch.force(true) }
            if (n != expected.bytes) return Install.Rejected("Taille $n ≠ ${expected.bytes} annoncée")
            val h = sha(tmp); if (h != expected.sha256) return Install.Rejected("Empreinte SHA-256 différente : pack refusé")
            try { GeoNamesIndex.map(tmp) } catch (e: Exception) { return Install.Rejected("Index illisible : ${e.message}") }
            if (packFile(expected) != target) return Install.Rejected("Chemin de pack modifié pendant l'installation : refusé.")
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            val m = manifest().toMutableMap(); m[expected.pack] = Entry(expected, cur?.active); writeManifest(m)
            // Purge : seules l'active et la précédente restent.
            dir.listFiles()?.filter { f -> !Files.isSymbolicLink(f.toPath()) && f.name != "${expected.version}.gnx" && f.name != "${cur?.active?.version}.gnx" }?.forEach(::safeDelete)
            return Install.Installed(expected, cur?.active)
        } finally { tmp.delete() }
    }

    /** Revient à la version précédente si elle est encore intacte. */
    fun rollback(pack: String): Boolean = storeLock.with {
        val m = manifest().toMutableMap(); val e = m[pack] ?: return false; val prev = e.previous ?: return false
        val f = packFile(prev) ?: return false; if (!f.isFile || sha(f) != prev.sha256) return false
        val old = packFile(e.active)
        m[pack] = Entry(prev, null); writeManifest(m)
        // Suppression seulement si confiné ET non utilisé par le précédent (même version) ; manifeste écrit AVANT : une
        // interruption ici laisse au pire un fichier orphelin, jamais un manifeste pointant vers un fichier supprimé.
        if (old != null && old != f) safeDelete(old); return true
    }

    /** Ouvre les packs actifs vérifiés ; un pack défaillant est écarté et signalé, jamais chargé « à moitié ». */
    /**
     * `mapped = true` : index projetés en mémoire ([GeoNamesIndex.map]) — tas ≈ 0 au lieu de ≈ taille du fichier.
     * Sûr avec ce magasin : une installation écrit un fichier temporaire puis RENOMME (nouvel inode) ; une purge supprime
     * le chemin, la projection déjà ouverte reste lisible (POSIX/Android) jusqu'à libération.
     */
    fun open(verify: Boolean = true, mapped: Boolean = false): Opened = storeLock.with {
        Files.deleteIfExists(File(root, "manifest.json.tmp").toPath())
        // Restes d'une installation interrompue : fichiers « .part » confinés supprimés.
        packsRoot.listFiles()?.filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) }?.forEach { d -> d.listFiles()?.filter { it.name.endsWith(".gnx.part") }?.forEach(::safeDelete) }
        val idx = linkedMapOf<String, GeoNamesIndex>(); val health = linkedMapOf<String, Health>(); val notes = mutableListOf<String>()
        val read = readManifest()
        read.schemaErrorFr?.let { notes += it }
        read.invalidEntries.forEach { (k, why) -> health[k] = Health.INVALID_ENTRY; notes += "Entrée de manifeste invalide « $k » ($why) : écartée, autres index utilisables." }
        read.entries.forEach { (k, e) ->
            val f = packFile(e.active)!!
            health[k] = when {
                !f.isFile -> Health.MISSING
                verify && (f.length() != e.active.bytes || sha(f) != e.active.sha256) -> Health.CORRUPT
                else -> try { idx[k] = if (mapped) GeoNamesIndex.map(f) else f.inputStream().buffered().use { GeoNamesIndex.load(it) }; Health.OK } catch (e2: Exception) { Health.UNREADABLE }
            }
            if (health[k] != Health.OK) notes += "Index hors ligne « $k » ${health[k]!!.name.lowercase()} : écarté, à réinstaller."
        }
        val attr = read.entries.filterKeys { it in idx }.values.map { it.active.attributionFr }.distinct()
        return Opened(idx, health, attr, notes)
    }

    /** Péremption : catalogue (version disponible) si connu, sinon âge des données. */
    fun freshness(pack: String, catalogVersion: Int?, today: LocalDate, maxAgeDays: Long = 400): Freshness {
        val e = manifest()[pack] ?: return Freshness.NOT_INSTALLED
        return when {
            catalogVersion != null && catalogVersion > e.active.version -> Freshness.UPDATE_AVAILABLE
            e.active.dataDate.plusDays(maxAgeDays).isBefore(today) -> Freshness.STALE
            else -> Freshness.CURRENT
        }
    }

    companion object {
        const val FORMAT = "programme-sport-place-index/1"
        private val PACK_NAME = Regex("^[A-Za-z0-9_-]{1,32}$")
        const val GEONAMES_ATTRIBUTION_FR = "Données de lieux : GeoNames (geonames.org), licence CC BY 4.0"
        fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }
}
