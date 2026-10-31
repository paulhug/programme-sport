package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ObjectSearchTest {
    private val pack=ContentPack.load()
    private val g=Goal("same-id","Tractions personnelles",null,"custom",10.0,"répétitions",1.0,null,GoalStatus.ACTIVE,0,0)
    @Test fun canonicalCatalogueAndDestinationsUseExistingAccentAndTypoMatcher() {
        val input=ObjectSearchInputs(pack)
        assertTrue(ObjectSearch.find("traction",input).hits.any {it.kind==ObjectKind.EXERCISE})
        val bench=ObjectSearch.find("développé coucher",input).hits.single {it.id=="bench"}
        assertEquals(pack.exercises.single {it.id=="bench"},(ObjectSearch.resolve(bench,input) as ObjectSearchTarget.ExerciseItem).value)
        assertTrue(ObjectSearch.find("sauvegarde",input).hits.any {it.kind==ObjectKind.DESTINATION && AppDestinations.byId(it.id)!=null})
        assertTrue(ObjectSearch.find("!!!",input).hits.isEmpty())
        val small=ObjectSearch.find("traction",input,limit=1);assertTrue(small.limited);assertEquals(1,small.hits.size)
    }
    @Test fun privateScopesAndCanonicalResolutionAreRecheckedWithoutUsingTheHitLabel() {
        val input=ObjectSearchInputs(pack,goals=listOf(g))
        assertTrue(ObjectSearch.find("personnelles",input).hits.none {it.kind==ObjectKind.GOAL})
        assertNull(ObjectSearch.resolve(ObjectHit(ObjectKind.GOAL,g.id,"forged"),input))
        val allowed=setOf(ObjectKind.GOAL)
        val hit=ObjectSearch.find("personnelles",input,allowed).hits.single {it.kind==ObjectKind.GOAL}
        assertEquals(g,(ObjectSearch.resolve(hit.copy(label="forged"),input,allowed) as ObjectSearchTarget.GoalItem).value)
        assertNull(ObjectSearch.resolve(hit,input.copy(goals=emptyList()),allowed))
        assertEquals("ObjectSearchTarget(REDACTED)",ObjectSearch.resolve(hit,input,allowed).toString())
        assertFalse(hit.toString().contains("personnelles"))
    }
    @Test fun healthAndLegacyImportsRequireSeparateAccessWhileTypedUserFilesRemainSearchable() {
        val health=Activity("health","run",0,"UTC",sources=listOf(Source(Origin.MANUAL,"public-name",at=0,dataDomain=SourceDataDomain.HEALTH)),notes="CONFIDENTIAL")
        val legacy=health.copy(id="legacy",sources=listOf(Source(Origin.IMPORTED,"unknown",at=0)))
        val file=health.copy(id="file",sources=listOf(Source(Origin.IMPORTED,"public-name",at=0,dataDomain=SourceDataDomain.USER_FILE)))
        val input=ObjectSearchInputs(pack,activities=listOf(health,legacy,file))
        val scope=setOf(ObjectKind.ACTIVITY)
        assertEquals(listOf("file"),ObjectSearch.find("run",input,scope).hits.filter {it.kind==ObjectKind.ACTIVITY}.map {it.id})
        assertNull(ObjectSearch.resolve(ObjectHit(ObjectKind.ACTIVITY,"health","x"),input,scope))
        assertEquals(3,ObjectSearch.find("run",input.copy(healthActivitiesAllowed=true),scope).hits.count {it.kind==ObjectKind.ACTIVITY})
        // L'accès privé et les catégories recherchées sont deux frontières distinctes :
        // une destination publique peut correspondre à « confidentialité », sans lire les notes.
        assertTrue(ObjectSearch.find("CONFIDENTIAL",input.copy(healthActivitiesAllowed=true),scope,
            kinds=setOf(ObjectKind.ACTIVITY)).hits.isEmpty())
    }
}
