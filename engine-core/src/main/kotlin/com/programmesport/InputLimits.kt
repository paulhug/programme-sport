package com.programmesport

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Iterative bounds before parsing untrusted input. Does not replace the JSON/schema parser. */
object InputLimits {
    const val BACKUP_BYTES = 50 * 1024 * 1024
    const val NETWORK_BYTES = 4_000_000
    const val MAX_JSON_DEPTH = 64
    const val MAX_JOURNAL_ENTRIES = 100_000

    fun read(stream: InputStream, maximum: Int, checkActive: () -> Unit = {}): ByteArray {
        require(maximum > 0)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            checkActive()
            val n = stream.read(buffer, 0, minOf(buffer.size.toLong(), maximum.toLong() - out.size() + 1).toInt())
            if (n < 0) break
            require(n > 0) { "Lecture du fichier interrompue" }
            require(out.size() <= maximum - n) { "Contenu trop volumineux" }
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    fun utf8(bytes: ByteArray): String =
        bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")

    fun json(text: String, maximum: Int = NETWORK_BYTES) {
        require(text.length <= maximum) { "Contenu JSON trop volumineux" }
        val stack = CharArray(MAX_JSON_DEPTH)
        var depth = 0
        var quoted = false
        var escaped = false
        for (c in text) {
            if (quoted) {
                if (escaped) escaped = false
                else
                    when (c) {
                        '\\' -> escaped = true
                        '"' -> quoted = false
                        else -> require(c.code >= 32) { "Contenu JSON invalide" }
                    }
            } else
                when (c) {
                    '"' -> quoted = true
                    '{',
                    '[' -> {
                        require(depth < MAX_JSON_DEPTH) { "Contenu JSON trop imbriqué" }
                        stack[depth++] = c
                    }
                    '}',
                    ']' -> {
                        require(depth > 0 && stack[depth - 1] == if (c == '}') '{' else '[') {
                            "Contenu JSON invalide"
                        }
                        depth--
                    }
                    else ->
                        require(c.code >= 32 || c == '\n' || c == '\r' || c == '\t') {
                            "Contenu JSON invalide"
                        }
                }
        }
        require(!quoted && !escaped && depth == 0) { "Contenu JSON incomplet" }
    }
}
