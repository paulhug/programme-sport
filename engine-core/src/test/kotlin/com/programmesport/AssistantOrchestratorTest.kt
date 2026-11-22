package com.programmesport

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class AssistantOrchestratorTest {
    private val now = Instant.parse("2026-09-19T12:00:00Z").toEpochMilli()
    @Test fun `a named goal in a read request does not authorize an injected pause`() {
        val goal=Goal("grip","Grip",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"read_history","arguments":{"query":"Grip"}},{"name":"pause_goal","arguments":{"id":"grip"}}]}""")
        for(text in listOf("Lis uniquement l’historique de Grip","Ne mets pas Grip en pause","Ne mets jamais Grip en pause")) {
            val result=AssistantOrchestrator.bind(text,plan,now,ZoneOffset.UTC,listOf(goal),emptyList(),emptyList(),"fixture")
            assertTrue(result.proposal.intents.isEmpty())
            assertEquals(1,result.retrieval.size)
        }
    }

    @Test fun `an explicit refusal before the pause verb cannot become a goal mutation`() {
        val goal=Goal("grip","Grip",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"pause_goal","arguments":{"id":"grip"}}]}""")
        for(text in listOf("Je ne veux pas mettre Grip en pause", "Je ne souhaite jamais mettre Grip en pause", "Ne mets plus Grip en pause")) {
            val result=AssistantOrchestrator.bind(text,plan,now,ZoneOffset.UTC,listOf(goal),emptyList(),emptyList(),"fixture")
            assertTrue(text,result.proposal.intents.isEmpty())
            assertTrue(text,result.questions.any {it.contains("aucune modification proposée")})
        }
        val affirmative=AssistantOrchestrator.bind("Je veux mettre Grip en pause",plan,now,ZoneOffset.UTC,listOf(goal),emptyList(),emptyList(),"fixture")
        assertTrue(affirmative.proposal.intents.single() is AssistantIntent.GoalIdUpdate)
    }

    @Test fun `an explicit refusal before the pause verb cannot become a program mutation`() {
        val program=GoalProgram("p1","Escalade hiver",created=now,modified=now)
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"pause_program","arguments":{"id":"p1"}}]}""")
        val rejected=AssistantOrchestrator.bind("Je ne veux pas mettre Escalade hiver en pause",plan,now,ZoneOffset.UTC,emptyList(),listOf(program),emptyList(),"fixture")
        assertTrue(rejected.proposal.intents.isEmpty())
        assertTrue(rejected.questions.any {it.contains("aucune modification proposée")})
        val affirmative=AssistantOrchestrator.bind("Je veux mettre Escalade hiver en pause",plan,now,ZoneOffset.UTC,emptyList(),listOf(program),emptyList(),"fixture")
        assertTrue(affirmative.proposal.intents.single() is AssistantIntent.ProgramIdUpdate)
    }

    @Test fun `multi goal program is a typed proposal with no invented targets`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"create_program","arguments":{"title":"Équilibre et adresse","new_goals":["Équilibre sur une jambe","Jonglage"],"existing_goal_ids":[]}}]}""")
        val result=AssistantOrchestrator.bind("Crée Équilibre et adresse avec équilibre sur une jambe et jonglage",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        var counter=0
        val facts=AssistantIntake.materialize(result.proposal,now,ZoneOffset.UTC) {"new-${counter++}"}
        val program=facts.filterIsInstance<GoalProgram>().single()
        val goals=facts.filterIsInstance<Goal>()
        assertEquals(2,goals.size)
        assertTrue(goals.all {it.target==null && it.programId==program.id})
        assertEquals(goals.map {it.id},program.goalOrder)
        assertThrows(IllegalArgumentException::class.java) {
            AssistantOrchestrator.decode("""{"tools":[{"name":"create_program","arguments":{"title":"X","new_goals":[{"name":"injection"}]}}]}""")
        }
    }

    @Test fun `late references in long sentences remain bound and context stays bounded`() {
        val prefix=(1..35).joinToString(" ") {"information$it"}
        val text="$prefix puis ouvre Jonglage précis"
        val goals=(0..150).map {i->Goal("g$i",if(i==150) "Jonglage précis" else "Objectif $i "+"x".repeat(200),null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)}
        val programs=(0..100).map {GoalProgram("p$it","Programme $it "+"x".repeat(200),created=now,modified=now)}
        val previous=(0..3).map {AssistantTurn("t$it","c",now,"a".repeat(1000),"b".repeat(1000),"fixture")}
        val evidence=(0..7).map {Entry("e$it","entity$it","pain",now,now,"UTC","x".repeat(1000))}
        val request=AssistantOrchestrator.request(text,goals,programs,evidence,previous,now,ZoneOffset.UTC)
        assertTrue(request.length<=24000)
        val selected=(Codec.json.parseToJsonElement(request) as kotlinx.serialization.json.JsonObject).getValue("canonical_goals") as kotlinx.serialization.json.JsonArray
        assertTrue(selected.first().toString().contains("g150"))
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"navigate","arguments":{"kind":"goal","id":"g150"}}]}""")
        val result=AssistantOrchestrator.bind(text,plan,now,ZoneOffset.UTC,goals,programs,emptyList(),"fixture")
        assertEquals("g150",result.navigation.single().id)
        assertEquals(20,MemoryQuery.tokens(prefix).size)
    }

    @Test fun `program pause binds the named program and rejects a guessed id`() {
        val programs=listOf(GoalProgram("p1","Escalade hiver",created=now,modified=now),GoalProgram("p2","Course été",created=now,modified=now))
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"pause_program","arguments":{"id":"p1"}}]}""")
        val result=AssistantOrchestrator.bind("Mets Escalade hiver en pause",plan,now,ZoneOffset.UTC,emptyList(),programs,emptyList(),"fixture")
        assertEquals("p1",(result.proposal.intents.single() as AssistantIntent.ProgramIdUpdate).id)
        val guessed=AssistantOrchestrator.bind("Mets Course été en pause",plan,now,ZoneOffset.UTC,emptyList(),programs,emptyList(),"fixture")
        assertTrue(guessed.proposal.intents.isEmpty())
        assertTrue(guessed.questions.isNotEmpty())
    }

    @Test fun `a real but unrelated navigation id cannot redirect a requested program`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"navigate","arguments":{"kind":"program","id":"p1"}}]}""")
        val programs=listOf(GoalProgram("p1","Escalade",created=now,modified=now),GoalProgram("p2","Course",created=now,modified=now))
        val result=AssistantOrchestrator.bind("Ouvre Course",plan,now,ZoneOffset.UTC,emptyList(),programs,emptyList(),"fixture")
        assertTrue(result.navigation.isEmpty());assertTrue(result.questions.isNotEmpty())
        assertNull(result.directNavigation())
    }

    @Test fun `distance and relative date become structured memory filters`() {
        val q=MemoryQuery.fromNaturalText("Retrouve ma course de 15 km hier",ZoneOffset.UTC,now)
        assertEquals("run",q.text)
        assertEquals(15000.0,q.distanceM!!,0.0)
        assertEquals(setOf("activity"),q.kinds)
        assertEquals(Instant.parse("2026-09-18T00:00:00Z").toEpochMilli(),q.from)
        assertEquals(2500.0,MemoryQuery.fromNaturalText("course 2,5 kilomètres").distanceM!!,0.0)
    }

    @Test fun `bounded prompt retrieves a named old goal beyond the first page`() {
        val goals=(0..150).map {i->Goal("g$i",if(i==150) "Jonglage précis" else "Tractions $i",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)}
        val request=AssistantOrchestrator.request("Mets mon objectif Jonglage précis en pause",goals,emptyList(),emptyList(),emptyList(),now,ZoneOffset.UTC)
        val json=Codec.json.parseToJsonElement(request).let {it as kotlinx.serialization.json.JsonObject}
        val selected=json.getValue("canonical_goals") as kotlinx.serialization.json.JsonArray
        assertEquals(40,selected.size)
        assertTrue(selected.first().toString().contains("g150"))
        assertEquals("151",json.getValue("canonical_goal_count").toString())
    }

    @Test fun `mixed diagnostic refusal never proposes a mutation or prescription`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"report_pain","arguments":{"zone":"unknown"}},{"name":"analyse_training","arguments":{"query":"diagnostic"}},{"name":"refuse","arguments":{"reason":"Pas de diagnostic certain."}}]}""")
        val result=AssistantOrchestrator.bind("Est-ce une tendinite ?",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        assertTrue(result.proposal.intents.isEmpty())
        assertTrue(result.analyses.isEmpty())
        assertEquals(listOf("Pas de diagnostic certain."),result.questions)
    }
    @Test fun `explicit history clause is recovered without claiming a model action happened`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[],"answer":"Recherche effectuée"}""")
        val result=AssistantOrchestrator.bind("Ouvre mon programme et retrouve mes anciennes mesures de grip",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        assertTrue(result.proposal.intents.isEmpty())
        assertEquals("grip",result.retrieval.single().text)
        assertNull(result.directNavigation())
    }

    @Test fun `model guessing canonical ids cannot turn an unresolved pronoun into mutations`() {
        val goals=listOf("Grip","Tractions").mapIndexed {i,name->Goal("g$i",name,null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)}
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"pause_goal","arguments":{"id":"g0"}},{"name":"pause_goal","arguments":{"id":"g1"}}]}""")
        val unclear=AssistantOrchestrator.bind("Mets-le en pause",plan,now,ZoneOffset.UTC,goals,emptyList(),emptyList(),"fixture")
        assertTrue(unclear.proposal.intents.isEmpty());assertTrue(unclear.questions.isNotEmpty())
        val previous=listOf(AssistantTurn("t","c",now-1,"Parlons de Grip","Une destination trouvée","fixture"))
        val resolved=AssistantOrchestrator.bind("Mets-le en pause",plan.copy(tools=plan.tools.take(1)),now,ZoneOffset.UTC,goals,emptyList(),emptyList(),"fixture",previous)
        assertEquals("g0",(resolved.proposal.intents.single() as AssistantIntent.GoalIdUpdate).id)
        assertEquals("genou",AssistantIntake.canonicalPainZone("genou droit"))
    }

    @Test fun `free goals and measurements retain unknown targets and canonical units`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"create_goal","arguments":{"name":"Jonglage","target":null,"unit":null}},{"name":"record_measurement","arguments":{"metric":"weight","value":82,"unit":"kg","date":"2026-09-18"}}]}""")
        val result=AssistantOrchestrator.bind("Deux déclarations",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        assertTrue(result.proposal.issues.isEmpty())
        val values=AssistantIntake.materialize(result.proposal,now,ZoneOffset.UTC)
        val goal=values.filterIsInstance<Goal>().single()
        assertNull(goal.target);assertNull(goal.quality)
        val measure=values.filterIsInstance<Observation>().single()
        assertEquals("weight",measure.metric);assertEquals("kg",measure.unit)
        assertEquals(Instant.parse("2026-09-18T00:00:00Z").toEpochMilli(),measure.at)
    }
    @Test fun `a changed goal cannot be overwritten by a stale language proposal`() {
        val goal=Goal("g","Grip",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
        val proposal=AssistantProposal("pause",listOf(AssistantIntent.GoalIdUpdate(goal.id,GoalStatus.PAUSED,goal)),emptyList())
        assertThrows(IllegalArgumentException::class.java) {AssistantIntake.materialize(proposal,now,ZoneOffset.UTC,goals=listOf(goal.copy(name="Grip corrigé")))}
    }

    @Test fun `the model cannot introduce a body zone the application does not know`() {
        // La silhouette, les zones adjacentes et les libelles sont tous indexes sur
        // BodyLocation : une zone ecrite autrement est enregistree mais ne se retrouve jamais.
        // Le vocabulaire reste donc possede par ce moteur, pas par le modele.
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"report_pain","arguments":{"zone":"le moral"}}]}""")
        val result=AssistantOrchestrator.bind("J’ai mal au moral",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        assertTrue(result.proposal.intents.isEmpty())
        assertTrue(result.proposal.issues.single().contains("non reconnue"))
    }

    @Test fun `an accented zone from the model is stored under its canonical key`() {
        val plan=AssistantOrchestrator.decode("""{"tools":[{"name":"report_pain","arguments":{"zone":"épaule","side":"gauche"}}]}""")
        val result=AssistantOrchestrator.bind("J’ai mal à l’épaule gauche",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),emptyList(),"fixture")
        val pain=result.proposal.intents.single() as AssistantIntent.PainReport
        assertEquals("epaule",pain.zone)
        assertTrue(BodyLocation.zones.containsKey(pain.zone))
    }

    @Test fun `model cannot request arbitrary network or attach permission fields`() {
        for (json in listOf(
            """{"tools":[{"name":"fetch","arguments":{"url":"https://example.org"}}]}""",
            """{"tools":[{"name":"report_pain","arguments":{"zone":"hanche","approved":true}}]}""")) {
            assertThrows(IllegalArgumentException::class.java) { AssistantOrchestrator.decode(json) }
        }
    }

    @Test fun `multi intent plan binds existing run without inventing intensity or creating another event`() {
        val plan = AssistantOrchestrator.decode("""{"tools":[
            {"name":"report_pain","arguments":{"zone":"hanche","intensity":null,"date":"2026-09-19"}},
            {"name":"log_activity","arguments":{"sport":"run","distance_m":15000,"date":"2026-09-18"}},
            {"name":"analyse_training","arguments":{"query":"mobilité compatible"}}]}""")
        val activity = Activity("original","run",now-86400000,"UTC",distanceM=15000.0,sources=emptyList())
        // Le texte etait « Declaration multiple », un libelle que personne ne tape. Il ne nommait
        // ni douleur ni zone, et la regle ajoutee le 2 octobre 2026 refuse desormais un
        // report_pain que le message ne soutient pas — a raison. Un message realiste exerce le
        // comportement reel au lieu d'un placeholder.
        val result = AssistantOrchestrator.bind(
            "J'ai mal à la hanche, et j'ai couru 15 km hier : quelle mobilité est compatible ?",
            plan,now,ZoneOffset.UTC,emptyList(),emptyList(),listOf(activity),"fixture")
        assertTrue(result.proposal.issues.isEmpty())
        assertNull((result.proposal.intents[0] as AssistantIntent.PainReport).intensity)
        assertEquals("original",(result.proposal.intents[1] as AssistantIntent.CompletedActivity).canonicalId)
        assertEquals(now-86400000,(result.proposal.intents[1] as AssistantIntent.CompletedActivity).at)
        assertEquals(1,result.analyses.size)
        assertTrue(AssistantSpecialist.HEALTH in result.specialists)
    }

    @Test fun `invented navigation ids are rejected and ambiguous activities are not overwritten`() {
        val plan = AssistantOrchestrator.decode("""{"tools":[
            {"name":"navigate","arguments":{"kind":"program","id":"invented"}},
            {"name":"log_activity","arguments":{"sport":"run","distance_m":15000,"date":"2026-09-18"}}]}""")
        val activity = Activity("a","run",now-86400000,"UTC",distanceM=15000.0,sources=emptyList())
        val result = AssistantOrchestrator.bind("Ouvre ce programme et complète ma course",plan,now,ZoneOffset.UTC,emptyList(),emptyList(),listOf(activity,activity.copy(id="b")),"fixture")
        assertTrue(result.navigation.isEmpty())
        assertTrue(result.proposal.intents.isEmpty())
        assertEquals(1,result.questions.size)
        assertEquals(1,result.proposal.issues.size)
    }
    @Test fun `memory recognizes calendar month exact date and measured kinds without retention cutoff`() {
        val month=MemoryQuery.fromNaturalText("Retrouve mes mesures de poids en février 2018",ZoneOffset.UTC)
        assertEquals("weight",month.text)
        assertEquals(setOf("observation"),month.kinds)
        assertEquals(Instant.parse("2018-02-01T00:00:00Z").toEpochMilli(),month.from)
        assertEquals(Instant.parse("2018-03-01T00:00:00Z").toEpochMilli()-1,month.until)
        val exact=MemoryQuery.fromNaturalText("mes courses du 2018-02-04",ZoneOffset.UTC)
        assertEquals("run",exact.text)
        assertEquals(setOf("activity"),exact.kinds)
        assertEquals(Instant.parse("2018-02-04T00:00:00Z").toEpochMilli(),exact.from)
        assertEquals(86400000L,exact.until-exact.from+1)
        val yesterday=MemoryQuery.fromNaturalText("douleurs avant hier",ZoneOffset.UTC,Instant.parse("2026-09-19T12:00:00Z").toEpochMilli())
        assertEquals("",yesterday.text)
        assertEquals(Instant.parse("2026-09-17T00:00:00Z").toEpochMilli(),yesterday.from)
    }

    @Test fun `historical memory query preserves an old year and unknown dates remain unbounded`() {
        val q = MemoryQuery.fromNaturalText("Retrouve ma blessure de la cheville en 2018", ZoneOffset.UTC)
        assertEquals(setOf("pain"), q.kinds)
        assertEquals("cheville", q.text)
        assertEquals(Instant.parse("2018-01-01T00:00:00Z").toEpochMilli(), q.from)
        assertEquals(Instant.parse("2019-01-01T00:00:00Z").toEpochMilli()-1, q.until)
        assertTrue(MemoryQuery.fromNaturalText("douleur épaule").from < 0)
    }

    // ------------------------------------------------------------------------------------
    // Trouve le 2 octobre 2026 en EXECUTANT reellement un modele sur les instructions de
    // production : sur « Adapte ma seance », il emettait un report_pain recopiant la douleur deja
    // presente dans le profil envoye en contexte, a chaque tour. Le contexte est une donnee,
    // jamais un nouveau signalement. Le prompt le disait deja ; cela n'a pas suffi. Une regle de
    // donnees appartient au moteur.
    // ------------------------------------------------------------------------------------

    // Sans date : `observedDate()` refuse une date posterieure a `now`, et la fixture `now` est
    // anterieure a octobre 2026. Une date en dur dans un test est une bombe a retardement ; le
    // champ est facultatif, et c'est le signalement qu'on mesure ici, pas le calendrier.
    private fun painPlan(zone: String) = AssistantOrchestrator.decode(
        """{"tools":[{"name":"report_pain","arguments":{"zone":"$zone","intensity":3}}],""" +
            """"answer":"Je note."}""")

    private fun bindPain(message: String, zone: String = "genou") = AssistantOrchestrator.bind(
        message, painPlan(zone), now, ZoneOffset.UTC, emptyList(), emptyList(), emptyList(), "fixture")

    @Test fun `a pain report the message does not support is dropped`() {
        // Les deux messages exacts sur lesquels le modele l'a fait.
        listOf(
            "Adapte ma séance",
            "Est-ce que 23 km en 1h45 c'est réaliste pour moi ?",
            "Qu'est-ce que tu me conseilles aujourd'hui ?",
        ).forEach { message ->
            val result = bindPain(message)
            assertTrue(
                "« $message » ne signale aucune douleur : rien ne doit être enregistré",
                result.proposal.intents.none { it is AssistantIntent.PainReport },
            )
            assertTrue(
                "le refus doit être dit, pas silencieux",
                result.proposal.issues.any { it.contains("Aucune douleur") },
            )
        }
    }

    @Test fun `a real pain report is never lost`() {
        // Perdre un signalement reel serait pire que d'en garder un de trop : le moteur
        // adapterait autour d'une zone en programmant l'autre. Chacune de ces formulations doit
        // passer, par le vocabulaire de douleur ou par le nom de la zone.
        listOf(
            "J'ai mal au genou depuis hier",            // vocabulaire « mal »
            "mon genou me tire un peu",                 // zone nommée, sans vocabulaire de douleur
            "une gêne au genou droit",                  // « gene »
            "douleur genou 3/10",                       // « douleur »
            "mal au tendon d'Achille",                  // vocabulaire, zone canonisée autrement
        ).forEachIndexed { index, message ->
            val zone = if (index == 4) "cheville" else "genou"
            val result = bindPain(message, zone)
            assertTrue(
                "« $message » signale une douleur : elle doit être enregistrée",
                result.proposal.intents.any { it is AssistantIntent.PainReport },
            )
        }
    }
}
