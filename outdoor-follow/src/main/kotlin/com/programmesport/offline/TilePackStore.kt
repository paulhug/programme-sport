package com.programmesport.offline

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Magasin de packs de tuiles vectorielles PMTiles, mêmes règles que `place/PlaceIndexStore` (corrigé GEO-STORE-01/02/03) :
 * manifeste typé « programme-sport-tile-pack/1 », entrée invalide isolée, chemins canoniques confinés sous `root/packs/<pack>/`,
 * liens symboliques refusés, copie bornée → SHA-256 → archive entièrement validée ([PmTiles.open]) → renommage atomique → manifeste
 * → purge. Licence/attribution ODbL portées PAR PACK et jamais mélangées avec GeoNames/IGN (magasin distinct).
 */
class TilePackStore(private val root: File) {
    private val storeLock = com.programmesport.place.StoreLock.of(root)
    data class PackMeta(val pack: String, val version: Int, val sha256: String, val bytes: Long, val dataDate: LocalDate,
                        val licence: String, val attributionFr: String, val schema: String)
    enum class Health { OK, MISSING, CORRUPT, UNREADABLE, INVALID_ENTRY }
    data class Opened(val archives: Map<String, PmTiles>, val health: Map<String, Health>, val attributionsFr: List<String>, val notesFr: List<String>)
    sealed interface Install { data class Installed(val meta: PackMeta, val replaced: PackMeta?) : Install; data class Rejected(val reasonFr: String) : Install }
    data class Entry(val active: PackMeta, val previous: PackMeta?)
    data class ManifestRead(val entries: Map<String, Entry>, val invalid: Map<String, String>, val schemaErrorFr: String?, internal val raw: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap())

    private val manifestFile get() = File(root, "manifest.json")
    private val packsRoot get() = File(root, "packs")

    private fun packFile(m: PackMeta): File? {
        if (!NAME.matches(m.pack) || m.version !in 1..1_000_000_000) return null
        val base = runCatching { packsRoot.canonicalFile }.getOrNull() ?: return null
        val dir = File(packsRoot, m.pack); val f = File(dir, "${m.version}.pmtiles")
        if (listOf(packsRoot, dir, f).any { Files.isSymbolicLink(it.toPath()) }) return null
        val c = runCatching { f.canonicalFile }.getOrNull() ?: return null
        return f.takeIf { c.parentFile?.parentFile == base && c.parentFile.name == m.pack }
    }
    private fun safeDelete(f: File?) {
        if (f == null || !(f.name.endsWith(".pmtiles") || f.name.endsWith(".pmtiles.part")) || Files.isSymbolicLink(f.toPath())) return
        val base = runCatching { packsRoot.canonicalFile }.getOrNull() ?: return; val c = runCatching { f.canonicalFile }.getOrNull() ?: return
        if (c.parentFile?.parentFile == base && !Files.isSymbolicLink(f.parentFile.toPath())) c.delete()
    }

    fun readManifest(): ManifestRead = storeLock.with {
        if (com.programmesport.place.SafeFiles.isLink(manifestFile)) return ManifestRead(emptyMap(), emptyMap(), "Manifeste des cartes remplacé par un lien : ignoré.")
        if (!manifestFile.isFile) return ManifestRead(emptyMap(), emptyMap(), null)
        val o = try { Json.parseToJsonElement(manifestFile.readText()).jsonObject } catch (e: Exception) { return ManifestRead(emptyMap(), emptyMap(), "Manifeste des cartes illisible : aucune carte ouverte.") }
        val packs = o["packs"] as? JsonObject
        if ((o["format"] as? JsonPrimitive)?.content != FORMAT || packs == null) return ManifestRead(emptyMap(), emptyMap(), "Manifeste des cartes illisible : format inconnu.")
        fun meta(x: JsonObject): PackMeta { fun s(k: String) = (x[k] as? JsonPrimitive)?.content ?: throw IllegalArgumentException("champ « $k » absent")
            return PackMeta(s("pack"), s("version").toIntOrNull() ?: throw IllegalArgumentException("version"), s("sha256"), s("bytes").toLongOrNull() ?: throw IllegalArgumentException("taille"),
                LocalDate.parse(s("dataDate")), s("licence"), s("attributionFr"), s("schema")) }
        val ok = linkedMapOf<String, Entry>(); val bad = linkedMapOf<String, String>(); val raw = linkedMapOf<String, kotlinx.serialization.json.JsonElement>()
        packs.forEach { (k, v) -> try {
            val e = v as? JsonObject ?: throw IllegalArgumentException("entrée non objet")
            val a = meta(e["active"] as? JsonObject ?: throw IllegalArgumentException("actif absent")); val p = (e["previous"] as? JsonObject)?.let(::meta)
            listOfNotNull(a, p).forEach { m -> if (m.pack != k || packFile(m) == null || !SHA.matches(m.sha256) || m.bytes < 0) throw IllegalArgumentException("métadonnées invalides ou chemin hors du magasin") }
            ok[k] = Entry(a, p) } catch (e: Exception) { bad[k] = e.message ?: "invalide"; raw[k] = v } }
        return ManifestRead(ok, bad, null, raw)
    }

    private fun writeManifest(m: Map<String, Entry>, keep: Map<String, kotlinx.serialization.json.JsonElement>) {
        fun of(p: PackMeta) = buildJsonObject { put("pack", p.pack); put("version", p.version.toString()); put("sha256", p.sha256); put("bytes", p.bytes.toString())
            put("dataDate", p.dataDate.toString()); put("licence", p.licence); put("attributionFr", p.attributionFr); put("schema", p.schema) }
        val json = buildJsonObject { put("format", FORMAT); putJsonObject("packs") { keep.filterKeys { it !in m }.forEach { (k, v) -> put(k, v) }
            m.toSortedMap().forEach { (k, e) -> put(k, buildJsonObject { put("active", of(e.active)); e.previous?.let { put("previous", of(it)) } }) } } }
        root.mkdirs(); com.programmesport.place.SafeFiles.writeAtomically(manifestFile, File(root, "manifest.json.tmp")) { it.write(json.toString().toByteArray()) }
    }

    fun install(data: InputStream, expected: PackMeta, maxBytes: Long = 2L shl 30): Install = storeLock.with {
        if (!NAME.matches(expected.pack)) return Install.Rejected("Nom de pack invalide")
        if (!expected.licence.contains("ODbL") || !expected.attributionFr.contains("OpenStreetMap")) return Install.Rejected("Licence/attribution OSM (ODbL) obligatoire pour un pack de tuiles OSM.")
        val read = readManifest()
        read.schemaErrorFr?.let { return Install.Rejected("$it Installation refusée.") }
        if (expected.pack in read.invalid) return Install.Rejected("Entrée de manifeste invalide pour « ${expected.pack} ».")
        val target = packFile(expected) ?: return Install.Rejected("Chemin de pack hors du magasin.")
        val cur = read.entries[expected.pack]
        if (cur != null && expected.version <= cur.active.version) return Install.Rejected("Version ${expected.version} non plus récente que ${cur.active.version}")
        val dir = target.parentFile.apply { mkdirs() }
        if (packFile(expected) != target) return Install.Rejected("Dossier de pack non sûr.")
        val tmp = File(dir, "${expected.version}.pmtiles.part")
        try {
            val md = MessageDigest.getInstance("SHA-256"); var n = 0L
            com.programmesport.place.SafeFiles.createFresh(tmp).use { ch -> val o = java.nio.channels.Channels.newOutputStream(ch); val b = ByteArray(1 shl 16)
                while (true) { val r = data.read(b); if (r < 0) break; n += r
                if (n > maxBytes) return Install.Rejected("Pack trop volumineux"); md.update(b, 0, r); o.write(b, 0, r) }; o.flush(); ch.force(true) }
            if (n != expected.bytes) return Install.Rejected("Taille $n ≠ ${expected.bytes} annoncée")
            if (md.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } != expected.sha256) return Install.Rejected("Empreinte SHA-256 différente : pack refusé")
            try { PmTiles.open(tmp) } catch (e: PmTiles.Invalid) { return Install.Rejected("Archive PMTiles invalide : ${e.message}") }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            writeManifest(read.entries + (expected.pack to Entry(expected, cur?.active)), read.raw)
            dir.listFiles()?.filter { it.name != target.name && it.name != "${cur?.active?.version}.pmtiles" }?.forEach(::safeDelete)
            return Install.Installed(expected, cur?.active)
        } finally { tmp.delete() }
    }

    fun rollback(pack: String): Boolean = storeLock.with {
        val read = readManifest(); val e = read.entries[pack] ?: return false; val prev = e.previous ?: return false
        val f = packFile(prev) ?: return false; if (!f.isFile || sha(f) != prev.sha256) return false
        val old = packFile(e.active); writeManifest(read.entries + (pack to Entry(prev, null)), read.raw); if (old != f) safeDelete(old); return true
    }

    fun open(verify: Boolean = true): Opened = storeLock.with {
        Files.deleteIfExists(File(root, "manifest.json.tmp").toPath())
        packsRoot.listFiles()?.filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) }?.forEach { d -> d.listFiles()?.filter { it.name.endsWith(".pmtiles.part") }?.forEach(::safeDelete) }
        val read = readManifest(); val arch = linkedMapOf<String, PmTiles>(); val health = linkedMapOf<String, Health>(); val notes = mutableListOf<String>()
        read.schemaErrorFr?.let { notes += it }
        read.invalid.forEach { (k, why) -> health[k] = Health.INVALID_ENTRY; notes += "Entrée de carte invalide « $k » ($why) : écartée." }
        read.entries.forEach { (k, e) -> val f = packFile(e.active)!!
            health[k] = when { !f.isFile -> Health.MISSING; verify && (f.length() != e.active.bytes || sha(f) != e.active.sha256) -> Health.CORRUPT
                else -> try { arch[k] = PmTiles.open(f); Health.OK } catch (x: PmTiles.Invalid) { Health.UNREADABLE } }
            if (health[k] != Health.OK) notes += "Carte hors ligne « $k » ${health[k]!!.name.lowercase()} : écartée, à réinstaller." }
        return Opened(arch, health, read.entries.filterKeys { it in arch }.values.map { it.active.attributionFr }.distinct(), notes)
    }

    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").let { md -> f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        md.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } }

    companion object {
        const val FORMAT = "programme-sport-tile-pack/1"
        const val OSM_ATTRIBUTION_FR = "Carte : © les contributeurs d'OpenStreetMap (ODbL) — openstreetmap.org/copyright"
        private val NAME = Regex("^[A-Za-z0-9_-]{1,32}$"); private val SHA = Regex("^[0-9a-f]{64}$")
    }
}
