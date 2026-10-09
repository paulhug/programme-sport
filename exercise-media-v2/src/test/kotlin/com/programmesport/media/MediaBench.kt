package com.programmesport.media

import com.programmesport.anatomy.AnatomyV2
import com.programmesport.media.figure.FigureSvg
import com.programmesport.media.figure.PosedFigure
import java.io.File

/** Aperçus et mesures du rendu volumique : `tools/v2/harness.sh run com.programmesport.media.MediaBench <dossier>`. */
object MediaBench {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.firstOrNull() ?: "media-bench").apply { mkdirs() }
        val anatomy = AnatomyV2.load()
        val cases = listOf(
            Triple("squat", WorkPoses.standing to WorkPoses.squatBottom, "Squat au poids du corps"),
            Triple("pushup", WorkPoses.pushupTop to WorkPoses.pushupBottom, "Pompes au sol"),
            Triple("bridge", WorkPoses.bridgeDown to WorkPoses.bridgeUp, "Pont fessier"),
            Triple("low_row", WorkPoses.rowStart to WorkPoses.rowEnd, "Tirage horizontal à la poulie"),
            Triple("front_plank", WorkPoses.plankStart to WorkPoses.plankEnd, "Gainage sur avant-bras"),
        )
        cases.forEach { (id, poses, name) ->
            listOf("dark" to FigureSvg.DARK, "light" to FigureSvg.LIGHT).forEach { (theme, palette) ->
                File(out, "figure-$id-$theme.svg").writeText(FigureSvg.render(anatomy, poses.first, poses.second, anatomy.exercises[id], palette, "$name : départ en transparence, arrivée, muscles sollicités"))
            }
        }
        val s = System.nanoTime()
        repeat(500) { PosedFigure.build(WorkPoses.squatBottom) }
        println("construction d'une figure : %.0f µs".format((System.nanoTime() - s) / 1e3 / 500))
        val scene = PosedFigure.build(WorkPoses.squatBottom)
        println("parties : ${scene.parts.size}")
    }
}
