package com.programmesport.visual

import com.programmesport.anatomy.*
import java.security.MessageDigest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class D35B6AdmissionTest {
    private val ids=listOf("hamstring_stretch","adductor_straddle_stretch","couch_stretch","downhill_walk")
    @Test fun onlyTheFourReviewedDocumentsAreAdmittedAndTheirPhasesAreReal() {
        for(id in ids) {
            assertEquals(IllustrationShow.AUTHORED,IllustrationReview2027.show(id))
            val figure=requireNotNull(IllustrationReview2027.authored(id))
            assertTrue("$id: ${figure.blocking}",figure.blocking.isEmpty())
            assertEquals(4,figure.spec.sequence!!.size)
            assertEquals(IllustrationShow.AUTHORED,IllustrationCoverage2027.resolve(id).show)
        }
        for(id in ids.take(3)) assertEquals(MovementRhythm.HOLD,MovementRhythm2027.of(id,"mobility"))
        assertEquals(MovementRhythm.CYCLE,MovementRhythm2027.of("downhill_walk","walk"))
        assertEquals(IllustrationShow.NONE,IllustrationCoverage2027.resolve("SYNTHETIC-unreviewed-new-id").show)
    }

    @Test fun allFortyIntegratedVectorsExactlyMatchTheIndependentlyReviewedFigures() {
        val lock=Json.parseToJsonElement(requireNotNull(javaClass.getResourceAsStream("/d35-b6-render-lock.json")).bufferedReader().use { it.readText() }).jsonObject
        assertEquals(40,lock.size)
        val a=AnatomyV2.default; val visual=ExerciseVisual2027(a.taxonomy,a.exercises)
        for(id in ids) for(theme in listOf(AnatomyTheme.LIGHT,AnatomyTheme.DARK)) for(frame in listOf("step-0","step-1","step-2","step-3","thumb")) {
            val thumb=frame=="thumb"; val step=if(thumb)1 else frame.last().digitToInt()
            val figure=requireNotNull(IllustrationReview2027.authored(id))
            val s=AuthoredPose2027.scene(visual,FigurePainter(a.taxonomy,AnatomyPalette2027.of(theme)),figure,id,theme,step,thumb)
            val svg=AnatomySvg2027.ops(listOf(s.ops),listOf(0f to 0f),s.viewBox,s.background,if(thumb)320 else 640,if(thumb)320 else 480,id)
            val hash=MessageDigest.getInstance("SHA-256").digest(svg.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            assertEquals("$id/${theme.name.lowercase()}/$frame.svg",lock.getValue("$id/${theme.name.lowercase()}/$frame.svg").jsonPrimitive.content,hash)
            assertTrue(s.contentDescriptionFr.contains("pas validée par un professionnel"))
            assertTrue(s.labels.isEmpty())
        }
    }
}
