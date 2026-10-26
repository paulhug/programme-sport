package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Bêta 0.46 (Galaxy S25+) : « Entraînemen » — le libellé de la barre basse était coupé. Prouvé ici sur une barre
 * volontairement étroite (300 dp, police 200 %, thème sombre) : chaque libellé tient en entier sur plusieurs lignes, sans points de
 * suspension. La police Samsung n'est pas celle de Robolectric : la preuve Galaxy reste à faire (Cursor).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationLabels2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun everyLabelIsWholeOnANarrowBar() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.width(300.dp)) {
                        // Coque 2027 : le dock à quatre espaces et l'orbe (l'Assistant est l'étincelle du haut).
                        Dock2027(listOf(Space2027(0, "Jour", SportIcons.Today, Universe.TODAY, "today"),
                            Space2027(5, "Entraîner", SportIcons.Library, Universe.TRAINING, "training"),
                            Space2027(3, "Explorer", SportIcons.Routes, Universe.OUTDOOR, "map"),
                            Space2027(6, "Corps", SportIcons.Body, Universe.HEALTH, "health")), 5, {}, OrbState.Start, {})
                    }
                }
            }
        }
        val bitmap=compose.onRoot().captureToImage().asAndroidBitmap()
        val output=java.io.File("build/experience-v3/navigation-dark-200.png")
        output.parentFile.mkdirs()
        output.outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        compose.onNodeWithTag("dock-orb").assertExists()
        listOf("today", "training", "health", "map").forEach { tag ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("nav-label-$tag", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val l = layouts.single()
            if(tag=="training") assertTrue("Le nom Entraîner ne se coupe pas en syllabes",l.lineCount==1)
            assertTrue("$tag : police système conservée", l.layoutInput.density.fontScale == 2f)
            assertTrue("$tag : aucune coupe verticale", !l.didOverflowHeight)
            assertTrue("$tag : pas de points de suspension", (0 until l.lineCount).none(l::isLineEllipsized))
            assertTrue("$tag : entier width=${l.size.width} rights=${(0 until l.lineCount).map(l::getLineRight)} overflow=${l.didOverflowWidth}", (0 until l.lineCount).all {l.getLineRight(it)<=l.size.width+1f})
        }
    }
}
