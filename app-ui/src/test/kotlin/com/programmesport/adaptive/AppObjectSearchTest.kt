package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.programmesport.experience.search.SearchItem
import com.programmesport.experience.search.SearchHit
import com.programmesport.experience.search.SearchKind
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AppObjectSearchTest {
    @Test fun actualJournalCreateRenameDeleteAndAccessRevocationRefreshSearchAndSelection()=runBlocking {
        val repo=ApplicationProvider.getApplicationContext<SportApplication>().repo
        repo.reset()
        val search=AppObjectSearch(ContentPack.load(),repo)
        val access=ObjectSearchAccess(setOf(ObjectKind.GOAL))
        val goal=Goal("SEARCH_SYNTHETIC","Cap synthétique alpha",null,"custom",10.0,"répétitions",1.0,null,GoalStatus.ACTIVE,0,0)
        repo.put("goal",goal.id,Codec.json.encodeToString(goal))
        val hit=search.find("alpha",access).hits.single {it.kind==ObjectKind.GOAL}
        assertTrue(search.find("alpha").hits.none {it.kind==ObjectKind.GOAL})
        val revisions=search.globalRevisions(true).first()
        val material=search.searchMaterial(true,revisions)
        val global=SearchHit(material.single {it.kind==SearchKind.GOAL && it.id==goal.id},0,null,null)
        val renamed=goal.copy(name="Cap synthétique beta",modified=1)
        repo.put("goal",goal.id,Codec.json.encodeToString(renamed))
        // Typing only reuses the projection; opening still reads the current identity.
        assertEquals(material,search.searchMaterial(true,revisions))
        assertEquals(renamed,(search.resolveGlobal(ContentPack.load(),global,true) as ObjectSearchTarget.GoalItem).value)
        assertNull(search.resolveGlobal(ContentPack.load(),global,false))
        search.revokePersonal()
        val refreshed=search.searchMaterial(true,revisions).single {it.kind==SearchKind.GOAL && it.id==goal.id}
        assertEquals(renamed.name,refreshed.titleFr)
        assertTrue(search.searchMaterial(false,emptyList()).none {it.kind.personal})
        assertTrue(search.find("alpha",access).hits.none {it.kind==ObjectKind.GOAL})
        assertEquals(renamed,(search.resolve(hit,access) as ObjectSearchTarget.GoalItem).value)
        assertNull(search.resolve(hit,ObjectSearchAccess()))
        repo.setGoalStatus(goal.id,GoalStatus.PAUSED)
        assertEquals(renamed.name,(search.resolve(hit,access) as ObjectSearchTarget.GoalItem).value.name)
        repo.archiveGoal(goal,true) // Stale pre-rename screen object must not overwrite the title.
        assertEquals(renamed.name,(search.resolve(hit,access) as ObjectSearchTarget.GoalItem).value.name)
        repo.delete("goal",goal.id)
        assertTrue(search.find("beta",access).hits.none {it.kind==ObjectKind.GOAL});assertNull(search.resolve(hit,access))
        assertTrue(repo.currentKinds(setOf("goal")).isEmpty())
        assertNull(search.resolveGlobal(ContentPack.load(),global,true))
    }
    @Test fun healthActivityDoesNotReachDefaultScopeOrGeneralHistoryScope()=runBlocking {
        val repo=ApplicationProvider.getApplicationContext<SportApplication>().repo
        repo.reset()
        val a=Activity("SEARCH_HEALTH_SYNTHETIC","run",0,"UTC",sources=listOf(Source(Origin.IMPORTED,"synthetic",at=0,dataDomain=SourceDataDomain.HEALTH)),notes="PRIVATE_SENTINEL")
        repo.put("activity",a.id,Codec.json.encodeToString(a))
        val search=AppObjectSearch(ContentPack.load(),repo)
        val history=ObjectSearchAccess(setOf(ObjectKind.ACTIVITY))
        assertTrue(search.find("PRIVATE_SENTINEL",history).hits.isEmpty())
        assertNull(search.resolve(ObjectHit(ObjectKind.ACTIVITY,a.id,"fake"),history))
        val consent=history.copy(healthActivitiesAllowed=true)
        assertEquals(a,(search.resolve(search.find("run",consent).hits.single {it.kind==ObjectKind.ACTIVITY},consent) as ObjectSearchTarget.ActivityItem).value)
        assertTrue(search.find("PRIVATE_SENTINEL",history).hits.isEmpty())
        assertTrue(search.searchMaterial(true,search.globalRevisions(true).first()).none {it.kind==SearchKind.ACTIVITY})
        val global=SearchHit(SearchItem(SearchKind.ACTIVITY,a.id,"synthetic",""),0,null,null)
        assertNull(search.resolveGlobal(ContentPack.load(),global,true))
    }
}
