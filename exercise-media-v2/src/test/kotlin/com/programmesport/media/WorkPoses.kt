package com.programmesport.media

import com.programmesport.media.figure.Pose2D

/**
 * Poses recopiées À L'IDENTIQUE des séquences de Work (app-ui, HEAD b771707 :
 * ExerciseDetails.kt `standing`, « squat », « pushup », « bridge » ; MoreSketches.kt « low_row »,
 * « front_plank », « pullup »). Elles servent de jeu d'essai au rendu volumique ; la source de
 * vérité des poses reste chez Work.
 */
object WorkPoses {
    val standing = Pose2D.percent(49, 14, 49, 27, 49, 54, 48, 42, 48, 58, 47, 71, 47, 88, 53, 43, 54, 58, 56, 72, 59, 88)
    val squatBottom = Pose2D.percent(57, 30, 52, 43, 34, 67, 67, 43, 81, 43, 61, 67, 51, 88, 65, 45, 79, 45, 65, 70, 58, 88)
    val pushupTop = Pose2D.percent(79, 42, 68, 49, 43, 65, 68, 68, 68, 88, 26, 77, 11, 88)
    val pushupBottom = Pose2D.percent(82, 67, 70, 72, 43, 79, 61, 80, 68, 88, 27, 83, 11, 88)
    val bridgeDown = Pose2D.percent(14, 82, 27, 83, 52, 83, 35, 86, 46, 87, 66, 58, 83, 88)
    val bridgeUp = Pose2D.percent(14, 82, 27, 83, 52, 63, 35, 86, 46, 87, 72, 48, 83, 88)
    val rowStart = Pose2D.percent(43, 26, 42, 38, 42, 70, 58, 44, 76, 49, 61, 75, 80, 87)
    val rowEnd = Pose2D.percent(43, 26, 42, 38, 42, 70, 28, 53, 45, 54, 61, 75, 80, 87)
    val plankStart = Pose2D.percent(79, 47, 69, 55, 47, 72, 68, 89, 87, 89, 26, 87, 10, 88)
    val plankEnd = Pose2D.percent(79, 42, 69, 50, 46, 65, 68, 89, 87, 89, 27, 77, 10, 89)
    val pullupTop = Pose2D.percent(50, 8, 50, 23, 50, 48, 26, 35, 22, 10, 44, 63, 44, 79, 74, 35, 78, 10, 56, 63, 56, 79)
}
