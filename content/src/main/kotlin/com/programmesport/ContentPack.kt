package com.programmesport

import java.security.MessageDigest
import kotlinx.serialization.decodeFromString

object ContentPack {
    fun assistantInstructions(): String = checkNotNull(javaClass.getResourceAsStream("/assistant-system-fr.txt")).bufferedReader().use { it.readText() }

    /**
     * Instructions du mode conversation — court, sans outils, sans JSON.
     *
     * Existe parce que les instructions d'extraction ci-dessus depassent deux mille jetons :
     * les envoyer pour « Bonjour, comment vas-tu ? » consommait le budget du tour en
     * prechauffe avant le premier jeton de reponse, sur un appareil qui en genere onze par
     * seconde. Voir [com.programmesport.AssistantPromptMode].
     */
    /**
     * Les instructions de la conversation persistante (cycle 0.42) : courtes et STABLES, parce
     * qu'elles sont préremplies une seule fois par conversation et réutilisées à chaque tour. Le
     * profil sportif s'y ajoute ; le calcul du moteur arrive avec chaque message, sous « MOTEUR ».
     */
    fun assistantChatInstructions(): String =
        checkNotNull(javaClass.getResourceAsStream("/assistant-chat-fr.txt")).bufferedReader().use { it.readText() }.trim()

    fun assistantConversationInstructions(): String =
        checkNotNull(javaClass.getResourceAsStream("/assistant-conversation-fr.txt")).bufferedReader().use { it.readText() }

    data class Evidence(val id:String,val version:String,val expectedSha256:String,val actualSha256:String,val valid:Boolean)

    fun evidence(): Evidence {
        val bytes=checkNotNull(javaClass.getResourceAsStream("/base-fr.json")).use {it.readBytes()}
        val expected=checkNotNull(javaClass.getResourceAsStream("/base-fr.sha256")).bufferedReader().use {it.readText().trim()}
        val actual=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        val pack=parse(bytes.decodeToString())
        return Evidence(pack.id,pack.version,expected,actual,actual==expected)
    }

    fun load(): Pack {
        val bytes =
            checkNotNull(javaClass.getResourceAsStream("/base-fr.json")).use { it.readBytes() }
        val expected =
            checkNotNull(javaClass.getResourceAsStream("/base-fr.sha256")).bufferedReader().use {
                it.readText().trim()
            }
        check(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } == expected) {
            "Empreinte du pack invalide"
        }
        return parse(bytes.decodeToString())
    }

    fun parse(json: String): Pack {
        val p = Codec.json.decodeFromString<Pack>(json)
        require(p.schema == 1 && p.id.isNotBlank() && p.version.isNotBlank())
        require(p.exercises.map { it.id }.distinct().size == p.exercises.size)
        require(p.templates.map { it.id }.distinct().size == p.templates.size)
        require(p.tests.map { it.id }.distinct().size == p.tests.size)
        p.tests.forEach { test ->
            require(
                listOf(
                        test.id,
                        test.name,
                        test.metric,
                        test.unit,
                        test.instruction,
                        test.warmup,
                        test.version,
                    )
                    .all { it.isNotBlank() }
            )
            test.guided?.let { g ->
                require(
                    p.exercises.any { it.id == g.exercise } &&
                        g.minimumDays in 1..365 &&
                        g.windowDays >= g.minimumDays
                )
                require(
                    test.audioRequired == (g.mode == BenchmarkMode.SHUTTLE) &&
                        (g.capSeconds == null || g.capSeconds!! in 1..86400)
                )
                require(
                    g.mode != BenchmarkMode.SHUTTLE ||
                        test.version == BenchmarkDefinitions.SHUTTLE_VERSION &&
                            g.capSeconds == null &&
                            g.distanceM == null
                )
                require(g.mode != BenchmarkMode.FIXED_REPS || g.capSeconds == 120)
                require(
                    g.mode != BenchmarkMode.RUN_DISTANCE ||
                        g.capSeconds == 720 && g.distanceM == null
                )
                require(
                    g.mode != BenchmarkMode.RUN_TIME ||
                        g.capSeconds == null && g.distanceM in BenchmarkDefinitions.distances
                )
            }
        }
        val q = p.qualities.map { it.id }.toSet()
        require(
            q.size == p.qualities.size &&
                p.qualities.all { it.hc > 0 && it.hf > 0 && it.softDays > 0 }
        )
        p.exercises.forEach { e ->
            require(
                e.transfers.keys.all { it in q } &&
                    e.transfers.values.all { it.isFinite() && it in 0.0..5.0 }
            )
            require(
                listOf(
                        e.fr,
                        e.en,
                        e.technique.setup,
                        e.technique.execution,
                        e.technique.breathing,
                        e.technique.errors,
                        e.technique.safety,
                        e.technique.progression,
                        e.technique.easier,
                    )
                    .all { it.isNotBlank() }
            )
        }
        require(
            p.templates.all { t -> t.steps.all { s -> p.exercises.any { it.id == s.exercise } } }
        )
        require(p.glossary.map { it.id }.distinct().size == p.glossary.size)
        require(
            p.glossary.all { t ->
                listOf(t.term, t.category, t.definition, t.example).all { it.isNotBlank() } &&
                    t.exercises.all { id -> p.exercises.any { it.id == id } }
            }
        )
        return p
    }
}
