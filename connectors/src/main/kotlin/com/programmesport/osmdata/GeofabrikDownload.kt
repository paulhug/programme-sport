package com.programmesport.osmdata

import com.programmesport.MapChannel
import com.programmesport.MapNetworkPolicy
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Téléchargement d'un extrait Geofabrik : reprise par en-tête Range depuis le fichier partiel, débit bridé, contrôle par
 * la somme MD5 publiée à côté du fichier. Un fichier dont la somme ne correspond pas est supprimé, jamais traité.
 */
class GeofabrikDownload(
    private val open: (java.net.URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    /** Débit maximal, en octets par seconde : la carte et l'appli restent fluides pendant le téléchargement. */
    private val maxBytesPerSecond: Long = 4L * 1024 * 1024,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    /** Espace libre réel du disque qui reçoit le fichier : on n'entame jamais la marge du téléphone. */
    private val freeBytes: (File) -> Long = { dir -> generateSequence(dir) { it.parentFile }.firstOrNull { it.exists() }?.usableSpace ?: Long.MAX_VALUE },
) {
    sealed class Result {
        data class Done(val file: File, val md5: String) : Result()
        data class Failed(val reasonFr: String, val retryable: Boolean) : Result()
    }

    /** La somme MD5 publiée (première colonne du fichier .md5). */
    fun publishedMd5(region: OsmRegion): String? = md5OrWhy(region).first

    /** La somme, ou pourquoi elle manque (code, adresse finale) : un échec doit se diagnostiquer depuis l'écran. */
    internal fun md5OrWhy(region: OsmRegion): Pair<String?, String> {
        val c = when (val opened = openChecked(region.md5Url, 30_000, 0)) {
            is Opened.Ready -> opened.connection
            is Opened.Refused -> return null to opened.failure.reasonFr
        }
        return try {
            val code = c.responseCode
            if (code != 200) return null to "réponse $code pour ${c.url.host}${c.url.path}"
            val text = c.inputStream.bufferedReader().use { it.readText() }.trim()
            val sum = text.split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { Regex("^[0-9a-f]{32}$").matches(it) }
            sum to (if (sum == null) "contenu inattendu (${text.take(40)}) depuis ${c.url.path}" else "")
        } catch (e: java.io.IOException) { null to "lecture interrompue (${e.javaClass.simpleName})" }
        finally { c.disconnect() }
    }

    private sealed class Opened {
        class Ready(val connection: HttpURLConnection) : Opened()
        class Refused(val failure: Result.Failed) : Opened()
    }

    /** Ouvre une adresse du catalogue ; Geofabrik redirige « -latest » (301) : chaque saut est revérifié par la politique réseau, trois au plus. */
    private fun openChecked(url: String, readTimeoutMs: Int, rangeFrom: Long): Opened {
        var target = MapNetworkPolicy.url(url, MapChannel.OSM_EXTRACT)
        var hops = 0
        while (true) {
            val c = open(target).apply {
                connectTimeout = 15_000; readTimeout = readTimeoutMs; instanceFollowRedirects = false
                if (rangeFrom > 0) setRequestProperty("Range", "bytes=$rangeFrom-")
            }
            val code = try { c.responseCode } catch (e: java.io.IOException) {
                c.disconnect(); return Opened.Refused(Result.Failed("Téléchargement interrompu : il reprendra où il s'est arrêté.", true))
            }
            if (code !in REDIRECTS) return Opened.Ready(c)
            val location = c.getHeaderField("Location"); c.disconnect()
            if (location == null || ++hops > 3) return Opened.Refused(Result.Failed("Geofabrik redirige sans fin : réessaie plus tard.", true))
            val next = runCatching { java.net.URL(target, location) }.getOrNull()
            target = next?.let { runCatching { MapNetworkPolicy.url(it.toString(), MapChannel.OSM_EXTRACT) }.getOrNull() }
                ?: return Opened.Refused(Result.Failed("Geofabrik renvoie vers une adresse non autorisée (${next?.host ?: "?"}${next?.path ?: ""}).", false))
        }
    }

    suspend fun fetch(region: OsmRegion, partial: File, onProgress: (Long, Long?) -> Unit): Result {
        val (expected, why) = md5OrWhy(region)
        if (expected == null) return Result.Failed("Somme de contrôle Geofabrik illisible ($why) : réessaie plus tard.", true)
        val already = if (partial.isFile) partial.length() else 0L
        val c = when (val opened = openChecked(region.pbfUrl, 60_000, already)) {
            is Opened.Ready -> opened.connection
            is Opened.Refused -> return opened.failure
        }
        try {
            val status = c.responseCode
            if (status == 416) {
                // Partiel déjà complet ou extrait republié plus court : on repart de zéro au prochain essai.
                partial.delete(); return Result.Failed("Extrait Geofabrik mis à jour entre-temps : le téléchargement repart de zéro.", true)
            }
            val resumed = status == 206
            if (status != 200 && !resumed) return Result.Failed("Geofabrik a répondu $status.", status >= 500 || status == 429)
            val total = c.getHeaderField("Content-Length")?.toLongOrNull()?.let { if (resumed) it + already else it }
            if (!resumed && partial.exists()) partial.delete()
            val remaining = total?.let { it - (if (resumed) already else 0L) } ?: 0L
            if (freeBytes(partial.parentFile ?: partial) < remaining + HEADROOM_BYTES)
                return Result.Failed("Pas assez de place libre sur le téléphone : il faut ${(remaining + HEADROOM_BYTES) / (1024 * 1024)} Mo libres.", false)
            partial.parentFile?.mkdirs()
            var done = if (resumed) already else 0L
            java.io.FileOutputStream(partial, resumed).use { out -> copyThrottled(c.inputStream, out) { n -> done += n; onProgress(done, total) } }
            val got = md5(partial)
            if (got != expected) { partial.delete(); return Result.Failed("Fichier reçu altéré (somme MD5 différente) : il a été supprimé.", true) }
            return Result.Done(partial, got)
        } catch (c: kotlinx.coroutines.CancellationException) { throw c }
        catch (e: java.io.IOException) { return Result.Failed("Téléchargement interrompu : il reprendra où il s'est arrêté.", true) }
        finally { c.disconnect() }
    }

    private suspend fun copyThrottled(input: InputStream, out: java.io.OutputStream, onChunk: (Int) -> Unit) {
        val buffer = ByteArray(64 * 1024); var windowStart = System.nanoTime(); var windowBytes = 0L
        input.use {
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = it.read(buffer); if (n < 0) break
                out.write(buffer, 0, n); onChunk(n); windowBytes += n
                val elapsedMs = (System.nanoTime() - windowStart) / 1_000_000
                val allowedMs = windowBytes * 1000 / maxBytesPerSecond
                if (allowedMs > elapsedMs) sleep(allowedMs - elapsedMs)
                if (elapsedMs > 1000) { windowStart = System.nanoTime(); windowBytes = 0 }
            }
        }
    }

    companion object {
        /** Marge laissée libre sur le téléphone, en plus du fichier : base SQLite à construire, sauvegardes, système. */
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)
        const val HEADROOM_BYTES = 1024L * 1024 * 1024
        fun md5(file: File): String {
            val d = MessageDigest.getInstance("MD5")
            file.inputStream().use { s -> val b = ByteArray(256 * 1024); while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) } }
            return d.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
