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
    data class PackMeta(val pack: String, val version: Int, val sha256: String, val bytes: Long, val dataDate: LocalDate,
                        val sourceSha256: String, val licence: String, val attributionFr: String)
    data class Entry(val active: PackMeta, val previous: PackMeta?)
    enum class Health { OK, MISSING, CORRUPT, UNREADABLE }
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
    private fun packFile(m: PackMeta) = File(root, "packs/${m.pack}/${m.version}.gnx")

    @Synchronized fun manifest(): Map<String, Entry> {
        if (!manifestFile.isFile) return emptyMap()
        val o = try { Json.parseToJsonElement(manifestFile.readText()).jsonObject } catch (e: Exception) { return emptyMap() }
        fun meta(x: JsonObject?) = x?.let {
            fun s(k: String) = it[k]!!.jsonPrimitive.content
            PackMeta(s("pack"), s("version").toInt(), s("sha256"), s("bytes").toLong(), LocalDate.parse(s("dataDate")), s("sourceSha256"), s("licence"), s("attributionFr"))
        }
        return o["packs"]!!.jsonObject.mapValues { (_, v) -> Entry(meta(v.jsonObject["active"]?.jsonObject)!!, meta(v.jsonObject["previous"] as? JsonObject)) }
    }

    private fun writeManifest(m: Map<String, Entry>) {
        root.mkdirs()
        fun JsonObject.Companion.of(p: PackMeta) = buildJsonObject {
            put("pack", p.pack); put("version", p.version.toString()); put("sha256", p.sha256); put("bytes", p.bytes.toString())
            put("dataDate", p.dataDate.toString()); put("sourceSha256", p.sourceSha256); put("licence", p.licence); put("attributionFr", p.attributionFr)
        }
        val json = buildJsonObject {
            put("format", "programme-sport-place-index/1"); put("writtenAt", clock().toString())
            putJsonObject("packs") { m.toSortedMap().forEach { (k, e) -> put(k, buildJsonObject { put("active", JsonObject.of(e.active)); e.previous?.let { put("previous", JsonObject.of(it)) } }) } }
        }
        val tmp = File(root, "manifest.json.tmp")
        tmp.outputStream().use { it.write(json.toString().toByteArray()); it.fd.sync() }
        Files.move(tmp.toPath(), manifestFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun sha(f: File): String = MessageDigest.getInstance("SHA-256").let { md -> f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }; md.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } }

    /** Installe un pack ; `expected` vient du catalogue (empreinte, version, date…). Atomique : succès complet ou aucun changement. */
    @Synchronized fun install(data: InputStream, expected: PackMeta, maxBytes: Long = 200L shl 20): Install {
        require(Regex("^[A-Za-z0-9_-]{1,32}$").matches(expected.pack)) { "Nom de pack invalide" }
        val cur = manifest()[expected.pack]
        if (cur != null && expected.version <= cur.active.version) return Install.Rejected("Version ${expected.version} non plus récente que ${cur.active.version}")
        val dir = File(root, "packs/${expected.pack}").apply { mkdirs() }
        val tmp = File(dir, "${expected.version}.gnx.part")
        try {
            var n = 0L
            tmp.outputStream().use { o -> val b = ByteArray(1 shl 16); while (true) { val r = data.read(b); if (r < 0) break; n += r; if (n > maxBytes) return Install.Rejected("Pack trop volumineux (> $maxBytes octets)"); o.write(b, 0, r) }; o.fd.sync() }
            if (n != expected.bytes) return Install.Rejected("Taille $n ≠ ${expected.bytes} annoncée")
            val h = sha(tmp); if (h != expected.sha256) return Install.Rejected("Empreinte SHA-256 différente : pack refusé")
            try { GeoNamesIndex.map(tmp) } catch (e: Exception) { return Install.Rejected("Index illisible : ${e.message}") }
            val target = packFile(expected)
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            val m = manifest().toMutableMap(); m[expected.pack] = Entry(expected, cur?.active); writeManifest(m)
            // Purge : seules l'active et la précédente restent.
            dir.listFiles()?.filter { f -> f.name != "${expected.version}.gnx" && f.name != "${cur?.active?.version}.gnx" }?.forEach { it.delete() }
            return Install.Installed(expected, cur?.active)
        } finally { tmp.delete() }
    }

    /** Revient à la version précédente si elle est encore intacte. */
    @Synchronized fun rollback(pack: String): Boolean {
        val m = manifest().toMutableMap(); val e = m[pack] ?: return false; val prev = e.previous ?: return false
        val f = packFile(prev); if (!f.isFile || sha(f) != prev.sha256) return false
        m[pack] = Entry(prev, null); writeManifest(m); packFile(e.active).delete(); return true
    }

    /** Ouvre les packs actifs vérifiés ; un pack défaillant est écarté et signalé, jamais chargé « à moitié ». */
    /**
     * `mapped = true` : index projetés en mémoire ([GeoNamesIndex.map]) — tas ≈ 0 au lieu de ≈ taille du fichier.
     * Sûr avec ce magasin : une installation écrit un fichier temporaire puis RENOMME (nouvel inode) ; une purge supprime
     * le chemin, la projection déjà ouverte reste lisible (POSIX/Android) jusqu'à libération.
     */
    @Synchronized fun open(verify: Boolean = true, mapped: Boolean = false): Opened {
        File(root, "manifest.json.tmp").delete()
        val idx = linkedMapOf<String, GeoNamesIndex>(); val health = linkedMapOf<String, Health>(); val notes = mutableListOf<String>()
        manifest().forEach { (k, e) ->
            val f = packFile(e.active)
            health[k] = when {
                !f.isFile -> Health.MISSING
                verify && (f.length() != e.active.bytes || sha(f) != e.active.sha256) -> Health.CORRUPT
                else -> try { idx[k] = if (mapped) GeoNamesIndex.map(f) else f.inputStream().buffered().use { GeoNamesIndex.load(it) }; Health.OK } catch (e2: Exception) { Health.UNREADABLE }
            }
            if (health[k] != Health.OK) notes += "Index hors ligne « $k » ${health[k]!!.name.lowercase()} : écarté, à réinstaller."
        }
        val attr = manifest().filterKeys { it in idx }.values.map { it.active.attributionFr }.distinct()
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
        const val GEONAMES_ATTRIBUTION_FR = "Données de lieux : GeoNames (geonames.org), licence CC BY 4.0"
        fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }
}
