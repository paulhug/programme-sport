package com.programmesport.visual

import org.junit.Test
import java.io.File
import java.util.Locale

/** Régénère verrous db_step_up après correction marche basse. LOCK_REGEN=1. SYNTHESIS_UNREVIEWED. */
class BiblioLockRegen20261028 {
    @Test fun regen() {
        if (System.getenv("LOCK_REGEN") != "1") return
        val ids = setOf("db_step_up")
        val now = AuthoredRenderLock2027.compute().filterKeys { it in ids }
        val res = File("src/test/resources").takeIf { it.isDirectory } ?: File("exercise-visual-2027/src/test/resources")
        val lock = File(res, "authored-render-lock.json")
        val lines = lock.readLines()
        val headers = lines.filter { it.startsWith("#") }
        val body = lines.filter { !it.startsWith("#") && it.isNotBlank() && it.substringBefore(' ') !in ids }.toMutableList()
        now.forEach { (id, steps) ->
            steps.forEach { (step, s) ->
                body += "$id $step ${s.skeleton} ${s.count} ${"%.4f".format(Locale.ROOT, s.sum)} ${"%.4f".format(Locale.ROOT, s.squares)}"
            }
        }
        body.sort()
        lock.writeText((headers + body).joinToString("\n") + "\n")
        println("render lock patched for $ids")

        // Pixel : ne réécrire que les clés db_step_up
        val pixelFile = File(res, "authored-pixel-baseline.txt")
        val pixelHeaders = pixelFile.readLines().filter { it.startsWith("#") }
        val pixelBody = pixelFile.readLines().filter { !it.startsWith("#") && it.isNotBlank() && !it.startsWith("db_step_up/") }.toMutableList()
        val allPixel = AuthoredPixelLock2027.compute()
        allPixel.filterKeys { it.startsWith("db_step_up/") }.forEach { (k, v) -> pixelBody += "$k $v" }
        pixelBody.sort()
        pixelFile.writeText((pixelHeaders + pixelBody).joinToString("\n") + "\n")
        println("pixel baseline patched for db_step_up (${allPixel.keys.count { it.startsWith("db_step_up/") }} keys)")
    }
}
