package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class PrescriptionTruthReceptionTest {
    private fun step(load:Load=Load(LoadKind.BODYWEIGHT),pace:Int?=null)=Step("SYNTHETIC","run",Block.MAIN,
        sets=3,reps=8,load=load,rest=90,tempo="3/1/1/1",paceLow=pace,instruction="SYNTHETIC consigne",purpose="SYNTHETIC")
    @Test fun anUnknownAmountStillKeepsItsLoadConvention() {
        val cases=mapOf(LoadKind.BAR_TOTAL to "barre comprise",LoadKind.PAIR to "par main",
            LoadKind.MACHINE to "machine",LoadKind.ADDED_UNKNOWN_TARE to "tare inconnue",LoadKind.BODYWEIGHT_PLUS to "poids du corps")
        for((kind,convention) in cases) {
            val load=Load(kind)
            val text=Prescriptions.loadFr(load,"SYNTHETIC matériel")
            assertTrue(text,text.contains("choisir sur place"))
            assertTrue(text,text.contains(convention,ignoreCase=true))
            assertTrue(text,text.contains("SYNTHETIC matériel"))
            assertNull(load.kg)
        }
    }
    @Test fun anUnknownEquipmentNeverLooksLikeAnIdentifiedLoadToChoose() {
        val load=Load(LoadKind.EQUIPMENT_UNKNOWN,equipment="SYNTHETIC")
        assertEquals(Prescriptions.loadFr(load),Prescriptions.loadFr(load,"Nom ambigu"))
        assertTrue(Prescriptions.loadFr(load,"Nom ambigu").contains("inconnue"))
        assertEquals("Inconnue",Prescriptions.loadParts(load,"Nom ambigu").first)
        assertTrue(Prescriptions.of(step(load),null).issues.contains(PrescriptionIssue.LOAD_MISSING))
    }
    @Test fun knownLoadsAndBodyweightRemainExactAndUnchanged() {
        val pair=Load(LoadKind.PAIR,12.5)
        assertEquals("2 × 12,5 kg (12,5 kg par main)",Prescriptions.loadFr(pair,"Paire"))
        assertEquals("Poids du corps",Prescriptions.loadFr(Load(LoadKind.BODYWEIGHT),"Barre"))
        assertEquals(12.5,pair.kg!!,0.0)
    }
    @Test fun paceHasItsNumbersButNeverAnInventedReference() {
        val s=step(pace=345);val p=Prescriptions.of(s,null)
        assertEquals("5:45 /km",p.paceFr)
        assertEquals("La source de cette allure n’est pas conservée dans la prescription.",p.paceProvenanceFr)
        assertTrue(p.lineFr.contains(p.paceProvenanceFr!!))
        assertNull(Prescriptions.of(step(),null).paceProvenanceFr)
        assertEquals(345,s.paceLow)
    }
    @Test fun doseTempoRestAndCanonicalDurationAreStillPreserved() {
        val s=step(Load(LoadKind.BAR_TOTAL,60.0));val p=Prescriptions.of(s,null)
        assertTrue(p.doseFr.contains("3 séries × 8 répétitions"))
        assertNotNull(p.tempo)
        assertTrue(p.restFr!!.contains("entre les séries"))
        assertEquals(PlanDurationPresentation.stepSeconds(s),p.estimatedSeconds)
        assertTrue(p.loadFr.contains("60 kg au total, barre comprise"))
        assertEquals("3/1/1/1",s.tempo)
    }
}
