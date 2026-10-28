package com.programmesport.visual

import org.junit.Test
import java.io.File

/** Diag Authored farmer/db_step_up — réception biblio. SYNTHESIS_UNREVIEWED. */
class BiblioAuthoredDiag20261028 {
    @Test fun dump() {
        val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory }
            ?: File("exercise-visual-2027/src/main/resources/poses2027")
        val load = { parent: String -> File(dir, AuthoredPose2027.specPath(parent)).takeIf { f -> f.exists() }?.readText() }
        for (id in listOf("farmer", "db_step_up")) {
            val fig = AuthoredPose2027.build(AuthoredPose2027.parse(File(dir, "$id.json").readText(), load))
            println("$id blocking=${fig.blocking.size}")
            assert(fig.blocking.isEmpty()) { "$id ${fig.blocking}" }
        }
    }
}
