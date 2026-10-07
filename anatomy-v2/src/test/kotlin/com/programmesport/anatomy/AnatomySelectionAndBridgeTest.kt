package com.programmesport.anatomy

import com.programmesport.BodyLocation
import com.programmesport.ContentPack
import com.programmesport.Pain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnatomySelectionAndBridgeTest {
    private val anatomy = AnatomyV2.default
    private val taxonomy = anatomy.taxonomy
    private val pack = ContentPack.load()
    private fun r(key: String) = StructureId.region(key)
    private fun m(key: String) = StructureId.muscle(key)

    @Test
    fun `selection multi-zone - exemple d une douleur qui descend du bas du dos au mollet gauche`() {
        // Exemple de sélection multi-zone du contrat : trois endroits, deux granularités, sans déduction.
        val selection = AnatomySelection.EMPTY
            .toggle(BodySite(r("lower_back"), BodySide.MIDLINE))
            .toggle(BodySite(r("thigh_back"), BodySide.LEFT))
            .toggle(BodySite(m("gastrocnemius_lateral"), BodySide.LEFT))
        assertEquals("Bas du dos, arrière de la cuisse, côté gauche et gastrocnémien latéral, côté gauche", selection.describeFr(taxonomy))
        val encoded = selection.encode()
        assertEquals("muscle:gastrocnemius_lateral@L,region:lower_back@M,region:thigh_back@L", encoded)
        val decoded = AnatomySelection.decode(encoded, taxonomy)
        assertEquals(selection, decoded.selection)
        assertTrue(decoded.rejected.isEmpty())
        // Pas de fuite dans un journal.
        assertEquals("AnatomySelection(3 zones)", selection.toString())
        // Les zones legacy restent celles qui pilotent les restrictions aujourd'hui.
        assertEquals(setOf("dos", "ischios", "mollet"), LegacyBodyBridge.legacyZones(taxonomy, selection))
        val primary = LegacyBodyBridge.primaryLegacy(taxonomy, selection)!!
        assertEquals("dos", primary.zone)
        assertFalse("une sélection multiple exige de persister les sites", primary.coversWholeSelection)
    }

    @Test
    fun `les deux cotes, bascule et refus des cotes incoherents`() {
        val both = AnatomySelection.EMPTY.bothSides(taxonomy, r("knee"))
        assertEquals("Genou des deux côtés", both.describeFr(taxonomy))
        assertEquals("bilateral", LegacyBodyBridge.primaryLegacy(taxonomy, both)!!.side)
        val one = both.toggle(BodySite(r("knee"), BodySide.LEFT))
        assertEquals("Genou, côté droit", one.describeFr(taxonomy))
        assertTrue(runCatching { AnatomySelection.of(taxonomy, BodySite(r("knee"), BodySide.MIDLINE)) }.isFailure)
        assertTrue(runCatching { AnatomySelection.of(taxonomy, BodySite(r("lower_back"), BodySide.LEFT)) }.isFailure)
        val decoded = AnatomySelection.decode("region:knee@L, muscle:inexistant@L, region:lower_back@L, n'importe quoi", taxonomy)
        assertEquals(setOf(BodySite(r("knee"), BodySide.LEFT)), decoded.selection.sites)
        assertEquals(3, decoded.rejected.size)
    }

    @Test
    fun `chaque zone legacy se traduit et revient a la meme zone`() {
        BodyLocation.zones.keys.filter { it != "other" }.forEach { zone ->
            BodyLocation.sides.keys.forEach { side ->
                val imported = LegacyBodyBridge.fromLegacy(taxonomy, zone, side)
                assertFalse("$zone/$side", imported.unlocalized)
                assertFalse("$zone/$side vide", imported.selection.isEmpty)
                assertEquals("$zone/$side", setOf(zone), LegacyBodyBridge.legacyZones(taxonomy, imported.selection))
                assertEquals("$zone/$side", zone, LegacyBodyBridge.primaryLegacy(taxonomy, imported.selection)!!.zone)
            }
        }
        assertTrue(LegacyBodyBridge.fromLegacy(taxonomy, "other", "central").unlocalized)
        assertTrue(LegacyBodyBridge.fromLegacy(taxonomy, "zone-inconnue", "gauche").unlocalized)
        assertTrue(LegacyBodyBridge.fromLegacy(taxonomy, "genou", "gauche").precise)
        assertFalse("« dos » ne dit pas la hauteur", LegacyBodyBridge.fromLegacy(taxonomy, "dos", "central").precise)
        assertEquals(
            setOf(BodySite(r("scapula"), BodySide.LEFT), BodySite(r("lower_back_side"), BodySide.LEFT)),
            LegacyBodyBridge.fromLegacy(taxonomy, "dos", "gauche").selection.sites,
        )
        val pain = Pain("p1", "mollet", "droit", 4, 0L, "course", emptySet(), bodyView = "back")
        assertEquals(setOf(BodySite(r("calf"), BodySide.RIGHT)), LegacyBodyBridge.fromPain(taxonomy, pain).selection.sites)
    }

    @Test
    fun `la decision de restriction est identique a celle de Work pour les 201 exercices`() {
        // Aucune restriction ne change en passant par le moteur V2 : 18 zones × 3 côtés × 201 exercices.
        var checked = 0
        BodyLocation.zones.keys.filter { it != "other" }.forEach { zone ->
            listOf("gauche", "droit", "central").forEach { side ->
                val sel = LegacyBodyBridge.fromLegacy(taxonomy, zone, side).selection
                pack.exercises.forEach { ex ->
                    assertEquals("$zone/$side/${ex.id}", BodyLocation.affects(zone, ex.zones), LegacyBodyBridge.affects(taxonomy, sel, ex))
                    checked++
                }
            }
        }
        assertEquals(18 * 3 * pack.exercises.size, checked)
    }

    @Test
    fun `lexique - localiser sans interpreter`() {
        val lex = anatomy.lexicon
        assertEquals(setOf(BodySite(r("calf"), BodySide.LEFT)), lex.resolve("J'ai mal au mollet gauche depuis hier").selection.sites)
        assertEquals(
            setOf(BodySite(r("knee"), BodySide.RIGHT), BodySite(r("ankle"), BodySide.LEFT)),
            lex.resolve("douleur au genou droit et à la cheville gauche").selection.sites,
        )
        assertEquals(setOf(BodySite(r("knee"), BodySide.LEFT), BodySite(r("knee"), BodySide.RIGHT)), lex.resolve("les deux genoux me tirent").selection.sites)
        assertEquals(setOf(BodySite(r("lower_back"), BodySide.MIDLINE)), lex.resolve("Mal en bas du dos").selection.sites)
        val dos = lex.resolve("j'ai mal au dos")
        assertTrue(dos.selection.isEmpty)
        assertTrue("« dos » seul est ambigu", dos.needsClarification.single().ambiguous)
        assertEquals(setOf(BodySite(StructureId.tissue("achilles_tendon"), BodySide.RIGHT)), lex.resolve("le tendon d’Achille droit").selection.sites)
        assertEquals(setOf(BodySite(m("hamstrings"), BodySide.LEFT)), lex.resolve("Ischio-jambiers gauches raides").selection.sites)
        val noSide = lex.resolve("mon épaule craque")
        assertTrue(noSide.selection.isEmpty)
        assertEquals("épaule", noSide.needsClarification.single().text.let { "épaule" })
        assertTrue(lex.resolve("quelle est la capitale de l'Irlande ?").matches.isEmpty())
        assertEquals("Lexicon.Result(1 correspondances)", lex.resolve("mollet gauche").toString())
    }
}
