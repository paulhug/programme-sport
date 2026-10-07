package com.programmesport.map

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/** Contrôles de confidentialité/structure du projet sur des styles JSON : `harness.sh run com.programmesport.map.StyleLintCli f1.json …`. */
object StyleLintCli {
    @JvmStatic
    fun main(args: Array<String>) {
        var failed = 0
        args.forEach { path ->
            val issues = StyleLint.check(Json.parseToJsonElement(File(path).readText()).jsonObject)
            println("${if (issues.isEmpty()) "CONFORME " else "ÉCARTS   "} $path")
            issues.forEach { println("    - $it") }
            if (issues.isNotEmpty()) failed++
        }
        if (failed > 0) System.exit(1)
    }
}
