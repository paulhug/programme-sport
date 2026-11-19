package com.programmesport.adaptive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Le jeu d'icônes de l'application, dessiné ici.
 *
 * ## Pourquoi
 *
 * Jusqu'à la 0.37, chaque icône était un caractère typographique : « ◷ » pour Aujourd'hui,
 * « ◈ » pour Objectifs, « ✦ » pour l'Assistant, « ○ » pour Plus. C'est le signal le plus
 * immédiat qu'une application n'est pas finie — un glyphe emprunté à une police n'a ni le
 * poids de trait, ni l'alignement optique, ni la taille du reste, et rend différemment selon
 * la police système de l'appareil. La barre de navigation étant la première chose que l'on
 * voit, c'est aussi la plus rentable à corriger.
 *
 * ## Pourquoi dessinées et non importées
 *
 * Aucune dépendance ajoutée, aucun fichier binaire au dépôt, aucune licence à vérifier : des
 * vecteurs Compose se teintent, s'adaptent au thème clair et sombre et suivent l'échelle de
 * texte sans image à fournir en plusieurs densités.
 *
 * ## La grammaire, pour que les suivantes s'y conforment
 *
 * Grille de 24, trait de 1,8, extrémités et jonctions arrondies, aucune diagonale sous 30°,
 * un seul poids de trait par icône. Les formes pleines sont réservées à ce qui désigne un
 * état plutôt qu'un objet.
 */
object SportIcons {

    val Protection: ImageVector by lazy { stroked("protection") {
        moveTo(12f, 3f)
        lineTo(20f, 6f)
        lineTo(20f, 11f)
        curveTo(20f, 16f, 16.5f, 19.3f, 12f, 21f)
        curveTo(7.5f, 19.3f, 4f, 16f, 4f, 11f)
        lineTo(4f, 6f)
        close()
        moveTo(8.5f, 11.5f)
        lineTo(11f, 14f)
        lineTo(16f, 9f)
    } }

    val ChevronDown: ImageVector by lazy { stroked("chevron-down") {
        moveTo(7f, 9.5f); lineTo(12f, 14.5f); lineTo(17f, 9.5f)
    } }

    val ChevronForward: ImageVector by lazy { stroked("chevron-forward") {
        moveTo(9.5f, 7f); lineTo(14.5f, 12f); lineTo(9.5f, 17f)
    } }

    private const val STROKE = 1.8f

    private fun stroked(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun filled(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathBuilder = block)
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    /** Aujourd'hui : une page de calendrier, le jour marqué. */
    val Today: ImageVector = stroked("today") {
        moveTo(4f, 6.5f)
        lineTo(20f, 6.5f)
        lineTo(20f, 20f)
        lineTo(4f, 20f)
        close()
        moveTo(4f, 10.5f)
        lineTo(20f, 10.5f)
        moveTo(8.5f, 3.5f)
        lineTo(8.5f, 8f)
        moveTo(15.5f, 3.5f)
        lineTo(15.5f, 8f)
        circle(12f, 15.5f, 1.9f)
    }

    /** Objectifs : une cible. Le sens est immédiat et ne dépend d'aucune convention locale. */
    val Goals: ImageVector = stroked("goals") {
        circle(12f, 12f, 8.5f)
        circle(12f, 12f, 4.3f)
        circle(12f, 12f, 0.9f)
    }

    /** Assistant : une étincelle à quatre branches, pleine — c'est un état, pas un objet. */
    val Assistant: ImageVector = filled("assistant") {
        moveTo(12f, 2.4f)
        curveTo(13.1f, 8.2f, 15.8f, 10.9f, 21.6f, 12f)
        curveTo(15.8f, 13.1f, 13.1f, 15.8f, 12f, 21.6f)
        curveTo(10.9f, 15.8f, 8.2f, 13.1f, 2.4f, 12f)
        curveTo(8.2f, 10.9f, 10.9f, 8.2f, 12f, 2.4f)
        close()
    }

    /** Progrès : une courbe qui monte, terminée par une pointe. */
    val Progress: ImageVector = stroked("progress") {
        moveTo(3.5f, 17.5f)
        lineTo(9f, 12f)
        lineTo(13f, 15.5f)
        lineTo(20.5f, 7.5f)
        moveTo(15.5f, 7.5f)
        lineTo(20.5f, 7.5f)
        lineTo(20.5f, 12.5f)
    }

    /** Plus : une grille de quatre, c'est-à-dire « le reste ». */
    val More: ImageVector = stroked("more") {
        moveTo(4.5f, 4.5f)
        lineTo(10f, 4.5f)
        lineTo(10f, 10f)
        lineTo(4.5f, 10f)
        close()
        moveTo(14f, 4.5f)
        lineTo(19.5f, 4.5f)
        lineTo(19.5f, 10f)
        lineTo(14f, 10f)
        close()
        moveTo(4.5f, 14f)
        lineTo(10f, 14f)
        lineTo(10f, 19.5f)
        lineTo(4.5f, 19.5f)
        close()
        moveTo(14f, 14f)
        lineTo(19.5f, 14f)
        lineTo(19.5f, 19.5f)
        lineTo(14f, 19.5f)
        close()
    }

    /** Paramètres : un curseur de réglage, pas une roue dentée — plus lisible en petit. */
    val Settings: ImageVector = stroked("settings") {
        moveTo(3.5f, 7.5f)
        lineTo(20.5f, 7.5f)
        moveTo(3.5f, 16.5f)
        lineTo(20.5f, 16.5f)
        circle(9f, 7.5f, 2.4f)
        circle(15.5f, 16.5f, 2.4f)
    }

    /** Exercices : une barre chargée. */
    val Library: ImageVector = stroked("library") {
        moveTo(2.8f, 9.5f)
        lineTo(2.8f, 14.5f)
        moveTo(6f, 7.5f)
        lineTo(6f, 16.5f)
        moveTo(18f, 7.5f)
        lineTo(18f, 16.5f)
        moveTo(21.2f, 9.5f)
        lineTo(21.2f, 14.5f)
        moveTo(6f, 12f)
        lineTo(18f, 12f)
    }

    /** Programmes : des semaines empilées. */
    val Programs: ImageVector = stroked("programs") {
        moveTo(3.5f, 6f)
        lineTo(20.5f, 6f)
        moveTo(3.5f, 12f)
        lineTo(20.5f, 12f)
        moveTo(3.5f, 18f)
        lineTo(14f, 18f)
    }

    /** Tests guidés : un chronomètre. */
    val Tests: ImageVector = stroked("tests") {
        circle(12f, 13.5f, 7.5f)
        moveTo(12f, 13.5f)
        lineTo(12f, 9.5f)
        moveTo(9.5f, 3.2f)
        lineTo(14.5f, 3.2f)
        moveTo(12f, 3.2f)
        lineTo(12f, 6f)
    }

    /** Parcours : un tracé et son repère d'arrivée. */
    val Routes: ImageVector = stroked("routes") {
        moveTo(5f, 19.5f)
        curveTo(5f, 13.5f, 13f, 15f, 13f, 9.5f)
        curveTo(13f, 6.2f, 15.5f, 4.5f, 18f, 4.5f)
        circle(5f, 19.5f, 1.6f)
        circle(18f, 4.5f, 1.6f)
    }

    /** Carte corporelle : une silhouette. */
    val Body: ImageVector = stroked("body") {
        circle(12f, 4.6f, 2.3f)
        moveTo(12f, 7.4f)
        lineTo(12f, 14f)
        moveTo(6.5f, 10f)
        lineTo(17.5f, 10f)
        moveTo(12f, 14f)
        lineTo(8.5f, 20.5f)
        moveTo(12f, 14f)
        lineTo(15.5f, 20.5f)
    }

    /** Profil : une personne. */
    val Profile: ImageVector = stroked("profile") {
        circle(12f, 8f, 3.6f)
        moveTo(4.8f, 20f)
        curveTo(4.8f, 15.8f, 8f, 14f, 12f, 14f)
        curveTo(16f, 14f, 19.2f, 15.8f, 19.2f, 20f)
    }

    /** Synchronisation : deux flèches qui se répondent. */
    val Sync: ImageVector = stroked("sync") {
        moveTo(4f, 9f)
        lineTo(17f, 9f)
        lineTo(13.5f, 5.5f)
        moveTo(20f, 15f)
        lineTo(7f, 15f)
        lineTo(10.5f, 18.5f)
    }

    /** Rechercher une fonction. */
    val Search: ImageVector = stroked("search") {
        circle(10.5f, 10.5f, 6.3f)
        moveTo(15.2f, 15.2f)
        lineTo(20.5f, 20.5f)
    }

    /** Modifier. */
    val Edit: ImageVector = stroked("edit") {
        moveTo(4.5f, 19.5f)
        lineTo(8.5f, 18.5f)
        lineTo(19f, 8f)
        lineTo(16f, 5f)
        lineTo(5.5f, 15.5f)
        close()
    }

    /** Mettre en pause. */
    val Pause: ImageVector = stroked("pause") {
        moveTo(9.5f, 5f)
        lineTo(9.5f, 19f)
        moveTo(14.5f, 5f)
        lineTo(14.5f, 19f)
    }

    /** Reprendre. */
    val Resume: ImageVector = stroked("resume") {
        moveTo(7.5f, 4.8f)
        lineTo(18.5f, 12f)
        lineTo(7.5f, 19.2f)
        close()
    }

    /** Archiver : ranger dans une boîte. */
    val Archive: ImageVector = stroked("archive") {
        moveTo(3.5f, 5f)
        lineTo(20.5f, 5f)
        lineTo(20.5f, 9f)
        lineTo(3.5f, 9f)
        close()
        moveTo(5f, 9f)
        lineTo(5f, 19.5f)
        lineTo(19f, 19.5f)
        lineTo(19f, 9f)
        moveTo(9.5f, 13f)
        lineTo(14.5f, 13f)
    }

    /** Désarchiver : en ressortir. */
    val Unarchive: ImageVector = stroked("unarchive") {
        moveTo(3.5f, 5f)
        lineTo(20.5f, 5f)
        lineTo(20.5f, 9f)
        lineTo(3.5f, 9f)
        close()
        moveTo(5f, 9f)
        lineTo(5f, 19.5f)
        lineTo(19f, 19.5f)
        lineTo(19f, 9f)
        moveTo(12f, 17f)
        lineTo(12f, 12f)
        moveTo(9.5f, 14.5f)
        lineTo(12f, 12f)
        lineTo(14.5f, 14.5f)
    }

    /** Supprimer. */
    val Delete: ImageVector = stroked("delete") {
        moveTo(4.5f, 6.5f)
        lineTo(19.5f, 6.5f)
        moveTo(9.5f, 6.5f)
        lineTo(9.5f, 4.2f)
        lineTo(14.5f, 4.2f)
        lineTo(14.5f, 6.5f)
        moveTo(6.5f, 6.5f)
        lineTo(7.5f, 20f)
        lineTo(16.5f, 20f)
        lineTo(17.5f, 6.5f)
        moveTo(10.5f, 10f)
        lineTo(10.5f, 16.5f)
        moveTo(13.5f, 10f)
        lineTo(13.5f, 16.5f)
    }

    // ------------------------------------------------------------------ Outdoor 2027 (carte, panneaux)

    /** Couches de carte : trois feuilles superposées. */
    val Layers: ImageVector by lazy { stroked("layers") {
        moveTo(12f, 4f); lineTo(20f, 8.5f); lineTo(12f, 13f); lineTo(4f, 8.5f); close()
        moveTo(4f, 12.5f); lineTo(12f, 17f); lineTo(20f, 12.5f)
        moveTo(4f, 16.5f); lineTo(12f, 21f); lineTo(20f, 16.5f)
    } }

    /** Ma position : la flèche de navigation. */
    val Locate: ImageVector by lazy { stroked("locate") {
        moveTo(20f, 4f); lineTo(4f, 11f); lineTo(11f, 13f); lineTo(13f, 20f); close()
    } }

    /** Fermer. */
    val Close: ImageVector by lazy { stroked("close") {
        moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f); moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
    } }

    /** Zoom avant (carte). */
    val ZoomIn: ImageVector by lazy { stroked("zoom-in") {
        moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f)
    } }

    /** Zoom arrière (carte). */
    val ZoomOut: ImageVector by lazy { stroked("zoom-out") {
        moveTo(5f, 12f); lineTo(19f, 12f)
    } }

    /** Retour. */
    val Back: ImageVector by lazy { stroked("back") {
        moveTo(19.5f, 12f); lineTo(5f, 12f); moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
    } }

    /** Télécharger pour hors ligne : une flèche dans un cercle. */
    val Download: ImageVector by lazy { stroked("download") {
        circle(12f, 12f, 8.5f)
        moveTo(12f, 7.5f); lineTo(12f, 15.5f); moveTo(8.5f, 12.5f); lineTo(12f, 16f); lineTo(15.5f, 12.5f)
    } }

    /** Boucle : un tracé qui revient à son départ. */
    val Loop: ImageVector by lazy { stroked("loop") {
        moveTo(7f, 17f)
        curveTo(3.5f, 14f, 4f, 6f, 11f, 5.5f)
        curveTo(18f, 5f, 21f, 12f, 17f, 16f)
        curveTo(14.5f, 18.5f, 10f, 19f, 7f, 17f)
        circle(7f, 17f, 1.6f)
    } }

    /** D'un point à un autre : deux repères reliés. */
    val PointToPoint: ImageVector by lazy { stroked("point-to-point") {
        circle(5.5f, 18f, 1.8f)
        circle(18.5f, 6f, 1.8f)
        moveTo(7f, 16.8f); curveTo(11f, 15f, 9.5f, 9f, 17f, 7.2f)
    } }

    /** Par étapes : un tracé et ses points de passage. */
    val Stages: ImageVector by lazy { stroked("stages") {
        circle(5f, 18.5f, 1.6f); circle(12f, 12f, 1.6f); circle(19f, 5.5f, 1.6f)
        moveTo(6.3f, 17.4f); lineTo(10.7f, 13.1f); moveTo(13.3f, 10.9f); lineTo(17.7f, 6.6f)
    } }
    // ------------------------------------------------------------------ Refonte 2026-11 (écrans épurés)

    /** Cœur. */
    val Heart: ImageVector by lazy { stroked("heart") {
        moveTo(12f, 20f)
        curveTo(6f, 16f, 3.5f, 12.5f, 3.5f, 9f)
        curveTo(3.5f, 6.3f, 5.6f, 4.5f, 8f, 4.5f)
        curveTo(9.7f, 4.5f, 11.2f, 5.4f, 12f, 7f)
        curveTo(12.8f, 5.4f, 14.3f, 4.5f, 16f, 4.5f)
        curveTo(18.4f, 4.5f, 20.5f, 6.3f, 20.5f, 9f)
        curveTo(20.5f, 12.5f, 18f, 16f, 12f, 20f)
        close()
    } }

    /** Sommeil : un croissant de lune. */
    val Moon: ImageVector by lazy { stroked("moon") {
        moveTo(19.5f, 14.5f)
        arcTo(8f, 8f, 0f, true, true, 9.5f, 4.5f)
        arcTo(6.5f, 6.5f, 0f, false, false, 19.5f, 14.5f)
        close()
    } }

    /** Pas : deux empreintes. */
    val Steps: ImageVector by lazy { stroked("steps") {
        moveTo(8f, 3.5f); curveTo(5.8f, 3.5f, 5f, 6f, 5.3f, 8.5f); curveTo(5.5f, 10.5f, 6.3f, 12f, 8.5f, 12f); curveTo(10.5f, 12f, 10.8f, 10f, 10.5f, 7.5f); curveTo(10.2f, 5f, 9.5f, 3.5f, 8f, 3.5f); close()
        moveTo(6f, 15f); lineTo(9.5f, 14.5f); lineTo(9.5f, 16.5f); curveTo(9.5f, 18f, 6.5f, 18.5f, 6f, 16.5f); close()
        moveTo(16f, 7.5f); curveTo(18.2f, 7.5f, 19f, 10f, 18.7f, 12.5f); curveTo(18.5f, 14.5f, 17.7f, 16f, 15.5f, 16f); curveTo(13.5f, 16f, 13.2f, 14f, 13.5f, 11.5f); curveTo(13.8f, 9f, 14.5f, 7.5f, 16f, 7.5f); close()
        moveTo(18f, 19f); lineTo(14.5f, 18.5f); lineTo(14.5f, 20.5f)
    } }

    /** Énergie, effort : une flamme. */
    val Flame: ImageVector by lazy { stroked("flame") {
        moveTo(12f, 21f)
        curveTo(8f, 21f, 5.5f, 18.2f, 5.5f, 14.8f)
        curveTo(5.5f, 11f, 8.5f, 8.8f, 9.5f, 4f)
        curveTo(12.5f, 6f, 13.5f, 9f, 13.2f, 11f)
        curveTo(14.5f, 10.3f, 15.3f, 9f, 15.5f, 7.8f)
        curveTo(17.3f, 9.6f, 18.5f, 12f, 18.5f, 14.8f)
        curveTo(18.5f, 18.2f, 16f, 21f, 12f, 21f)
        close()
    } }

    /** Envoyer : un avion de papier. */
    val Send: ImageVector by lazy { stroked("send") {
        moveTo(4f, 11.5f); lineTo(20f, 4f); lineTo(14f, 20f); lineTo(11f, 13f); close()
        moveTo(11f, 13f); lineTo(20f, 4f)
    } }

    /** Ajouter. */
    val Add: ImageVector by lazy { stroked("add") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) } }

    /** Coche : c'est fait. */
    val Check: ImageVector by lazy { stroked("check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }

    /** Information. */
    val Warning: ImageVector by lazy { stroked("warning") { moveTo(12f, 4f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close(); moveTo(12f, 9.5f); lineTo(12f, 13.5f); moveTo(12f, 16.2f); lineTo(12f, 16.4f) } }
    val Info: ImageVector by lazy { stroked("info") { circle(12f, 12f, 8.5f); moveTo(12f, 11f); lineTo(12f, 16.5f); moveTo(12f, 7.8f); lineTo(12f, 8f) } }

    /** Question, ce qui manque : un point d'interrogation dans un cercle. */
    val Help: ImageVector by lazy { stroked("help") {
        circle(12f, 12f, 8.5f)
        moveTo(9.5f, 9.5f); curveTo(9.5f, 7.9f, 10.7f, 7f, 12f, 7f); curveTo(13.4f, 7f, 14.5f, 8f, 14.5f, 9.3f); curveTo(14.5f, 11.2f, 12f, 11.4f, 12f, 13.5f)
        moveTo(12f, 16.6f); lineTo(12f, 16.8f)
    } }

    /** Météo : un soleil. */
    val Sun: ImageVector by lazy { stroked("sun") {
        circle(12f, 12f, 4f)
        moveTo(12f, 2.5f); lineTo(12f, 4.5f); moveTo(12f, 19.5f); lineTo(12f, 21.5f)
        moveTo(2.5f, 12f); lineTo(4.5f, 12f); moveTo(19.5f, 12f); lineTo(21.5f, 12f)
        moveTo(5.3f, 5.3f); lineTo(6.7f, 6.7f); moveTo(17.3f, 17.3f); lineTo(18.7f, 18.7f)
        moveTo(5.3f, 18.7f); lineTo(6.7f, 17.3f); moveTo(17.3f, 6.7f); lineTo(18.7f, 5.3f)
    } }

    /** Record : une coupe. */
    val Trophy: ImageVector by lazy { stroked("trophy") {
        moveTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 9f); curveTo(17f, 12f, 14.8f, 14f, 12f, 14f); curveTo(9.2f, 14f, 7f, 12f, 7f, 9f); close()
        moveTo(7f, 6f); lineTo(4f, 6f); curveTo(4f, 9f, 5.5f, 10.5f, 7.3f, 10.5f)
        moveTo(17f, 6f); lineTo(20f, 6f); curveTo(20f, 9f, 18.5f, 10.5f, 16.7f, 10.5f)
        moveTo(12f, 14f); lineTo(12f, 17.5f); moveTo(8.5f, 20f); lineTo(15.5f, 20f); lineTo(15f, 17.5f); lineTo(9f, 17.5f); close()
    } }

    /** Galerie : une grille de vignettes. */
    val Gallery: ImageVector by lazy { stroked("gallery") {
        moveTo(4f, 4f); lineTo(10.5f, 4f); lineTo(10.5f, 10.5f); lineTo(4f, 10.5f); close()
        moveTo(13.5f, 4f); lineTo(20f, 4f); lineTo(20f, 10.5f); lineTo(13.5f, 10.5f); close()
        moveTo(4f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 20f); lineTo(4f, 20f); close()
        moveTo(13.5f, 13.5f); lineTo(20f, 13.5f); lineTo(20f, 20f); lineTo(13.5f, 20f); close()
    } }

    /** Livre, chapitre. */
    val Book: ImageVector by lazy { stroked("book") {
        moveTo(12f, 6.5f); curveTo(10f, 5f, 7f, 4.5f, 4f, 5f); lineTo(4f, 18.5f); curveTo(7f, 18f, 10f, 18.5f, 12f, 20f)
        curveTo(14f, 18.5f, 17f, 18f, 20f, 18.5f); lineTo(20f, 5f); curveTo(17f, 4.5f, 14f, 5f, 12f, 6.5f); close()
        moveTo(12f, 6.5f); lineTo(12f, 20f)
    } }

    /** Terrain : une montagne. */
    val Mountain: ImageVector by lazy { stroked("mountain") { moveTo(3f, 19f); lineTo(9.5f, 7f); lineTo(13.5f, 14f); lineTo(16f, 10.5f); lineTo(21f, 19f); close() } }

    /** Horloge : une échéance. */
    val Clock: ImageVector by lazy { stroked("clock") { circle(12f, 12f, 8.5f); moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15f, 14f) } }

    /** Une décision attend : un losange. */
    val Decision: ImageVector by lazy { stroked("decision") { moveTo(12f, 3.5f); lineTo(20.5f, 12f); lineTo(12f, 20.5f); lineTo(3.5f, 12f); close(); moveTo(12f, 8f); lineTo(12f, 12.5f); moveTo(12f, 15.8f); lineTo(12f, 16f) } }

    /** Annuler : une flèche qui revient. */
    val Undo: ImageVector by lazy { stroked("undo") {
        moveTo(9f, 5.5f); lineTo(4.5f, 10f); lineTo(9f, 14.5f)
        moveTo(4.5f, 10f); lineTo(14.5f, 10f); curveTo(17.5f, 10f, 19.5f, 12.2f, 19.5f, 15f); curveTo(19.5f, 17.8f, 17.5f, 19.5f, 14.5f, 19.5f); lineTo(11f, 19.5f)
    } }

    /** Toilettes : une goutte et une porte (point d'eau, sanitaires). */
    val Toilet: ImageVector by lazy { stroked("toilet") {
        circle(8f, 5.5f, 1.6f); circle(16f, 5.5f, 1.6f)
        moveTo(6f, 9f); lineTo(10f, 9f); lineTo(10f, 14f); lineTo(9f, 14f); lineTo(9f, 20f); lineTo(7f, 20f); lineTo(7f, 14f); lineTo(6f, 14f); close()
        moveTo(16f, 9f); lineTo(18.5f, 16f); lineTo(17f, 16f); lineTo(17f, 20f); lineTo(15f, 20f); lineTo(15f, 16f); lineTo(13.5f, 16f); close()
    } }

    /** Refuge : une cabane au toit pentu. */
    val Hut: ImageVector by lazy { stroked("hut") {
        moveTo(3f, 12f); lineTo(12f, 4f); lineTo(21f, 12f)
        moveTo(5.5f, 10f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 10f)
        moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
    } }

    /** Satellite (fond de carte photographique). */
    val Satellite: ImageVector by lazy { stroked("satellite") {
        moveTo(10f, 7.5f); lineTo(16.5f, 14f); lineTo(14f, 16.5f); lineTo(7.5f, 10f); close()
        moveTo(8.7f, 8.8f); lineTo(5f, 5f); lineTo(3.5f, 6.5f); lineTo(7.3f, 10.3f)
        moveTo(15.3f, 15.2f); lineTo(19f, 19f); lineTo(20.5f, 17.5f); lineTo(16.7f, 13.7f)
        moveTo(4f, 15f); curveTo(4f, 17.8f, 6.2f, 20f, 9f, 20f)
    } }

    /** Routes (fond de carte routier). */
    val Road: ImageVector by lazy { stroked("road") {
        moveTo(8f, 3.5f); lineTo(4.5f, 20.5f); moveTo(16f, 3.5f); lineTo(19.5f, 20.5f)
        moveTo(12f, 4f); lineTo(12f, 7f); moveTo(12f, 10.5f); lineTo(12f, 13.5f); moveTo(12f, 17f); lineTo(12f, 20f)
    } }
}
