package com.programmesport.export

/** `tools/v2/harness.sh run com.programmesport.export.ExportBench` — JVM de développement, pas un téléphone. */
object ExportBench {
    @JvmStatic fun main(args: Array<String>) {
        val trek = PublicTrek.route
        for (options in listOf(ExportOptions(ExportFormat.GPX_TRACK), ExportOptions(ExportFormat.GPX_ROUTE), ExportOptions(ExportFormat.GEOJSON),
            ExportOptions(ExportFormat.GPX_TRACK, maxPointsPerLeg = 500), ExportOptions(ExportFormat.GPX_TRACK, maxPointsPerLeg = 200))) {
            repeat(20) { RouteExport.export(trek, options) }
            val t0 = System.nanoTime(); val r = RouteExport.export(trek, options); val ms = (System.nanoTime() - t0) / 1e6
            val v0 = System.nanoTime()
            val errors = if (options.format == ExportFormat.GEOJSON) GeoJsonValidator.validate(r.text) else GpxValidator.validate(r.text)
            val vms = (System.nanoTime() - v0) / 1e6
            println("${options.format} plafond=${options.maxPointsPerLeg} : ${r.bytes.size / 1024} Ko, ${r.stats.pointsOut} points, écart ${r.stats.simplificationMaxErrorM?.let { "%.1f m".format(it) } ?: "—"}, export ${"%.1f".format(ms)} ms, validation ${"%.1f".format(vms)} ms, erreurs ${errors.size}")
        }
    }
}
