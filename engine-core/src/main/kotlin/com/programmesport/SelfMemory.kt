package com.programmesport

/**
 * Cache en mémoire du rapport de [SelfModel.read]. Rien n'est persisté.
 * La clé est l'empreinte des données métier, pas l'instant. La fenêtre [anchor, until)
 * dit jusqu'où ce rapport reste égal à un calcul frais, hors indice logiciel
 * qu'on recalcule. Deux emplacements suffisent pour un avant/après.
 */
internal data class ChapterSlot(
    val report: SundayChapterReport,
    val journalKey: String,
    val week: String,
    val anchor: Long,
    val until: Long,
)

internal data class MemorySlot(
    val report: SelfReport,
    val anchor: Long,
    val until: Long,
    val hotZones: Set<String>,
)

internal object SelfMemory {
    const val CAPACITY = 2

    private val lock = Any()
    private val slots = object : LinkedHashMap<String, MemorySlot>(CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MemorySlot>?) = size > CAPACITY
    }
    var hits: Int = 0
        private set
    var misses: Int = 0
        private set
    var chapterHits: Int = 0
        private set
    var chapterMisses: Int = 0
        private set

    private val chapters = object : LinkedHashMap<String, ChapterSlot>(CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ChapterSlot>?) = size > CAPACITY
    }

    fun clear() = synchronized(lock) {
        slots.clear()
        chapters.clear()
        hits = 0
        misses = 0
        chapterHits = 0
        chapterMisses = 0
    }

    fun noteHit() = synchronized(lock) { hits += 1 }

    fun noteMiss() = synchronized(lock) { misses += 1 }

    fun get(key: String): SelfReport? = synchronized(lock) { slots[key]?.report }

    fun slot(key: String): MemorySlot? = synchronized(lock) { slots[key] }

    fun put(key: String, report: SelfReport, anchor: Long, until: Long, hotZones: Set<String>): SelfReport = synchronized(lock) {
        slots[key] = MemorySlot(report, anchor, until, hotZones)
        report
    }

    fun size(): Int = synchronized(lock) { slots.size }

    fun noteChapterHit() = synchronized(lock) { chapterHits += 1 }

    fun noteChapterMiss() = synchronized(lock) { chapterMisses += 1 }

    /** Chapitre réutilisable tant que l'empreinte et la semaine civile tiennent, et qu'aucun fait daté n'a été franchi. */
    fun chapter(journalKey: String, week: String, now: Long): SundayChapterReport? = synchronized(lock) {
        chapters.values.firstOrNull { it.journalKey == journalKey && it.week == week && now >= it.anchor && now < it.until }?.report
    }

    fun putChapter(journalKey: String, week: String, anchor: Long, until: Long, report: SundayChapterReport): SundayChapterReport = synchronized(lock) {
        chapters["$journalKey|$week|$anchor"] = ChapterSlot(report, journalKey, week, anchor, until)
        report
    }

    fun chapterSize(): Int = synchronized(lock) { chapters.size }

    @Suppress("UNUSED_PARAMETER")
    fun key(pack: Pack, journal: SelfJournal, now: Long): String {
        val sb = StringBuilder()
        val settings = journal.input.settings
        val grant = journal.health
        sb.append("guide-admissions|").append(journal.admittedGuides?.sorted()).append('\n')
        sb.append("pack-content|").append(Codec.json.encodeToString(Pack.serializer(),pack)).append('\n')
        for(session in journal.input.sessions.sortedBy {it.id})
            sb.append("session-content|").append(Codec.json.encodeToString(Session.serializer(),session)).append('\n')
        sb.append("pack|").append(pack.id).append('|').append(pack.version).append('|').append(pack.schema)
        sb.append('|').append(pack.qualities.size).append('|').append(pack.exercises.size)
        sb.append('|').append(pack.policy.maxFatigue).append('|').append(pack.policy.urgent)
        sb.append('|').append(pack.policy.antiStarvation).append('\n')
        sb.append("tz|").append(settings.timeZoneId ?: "absent").append('\n')
        sb.append("healthAccess|").append(settings.assistantHealthAccess).append('\n')
        sb.append("easy|").append(settings.easyPace ?: "absent").append('\n')
        sb.append("max|").append(settings.coachMaxMinutes ?: "absent").append('\n')
        sb.append("prefPlan|").append(settings.coachPreferredPlan ?: "absent").append('\n')
        sb.append("prefQ|").append(settings.coachPreferredQuality ?: "absent").append('\n')
        sb.append("prefAt|").append(settings.coachPreferenceAt ?: "absent").append('\n')
        sb.append("goalSel|").append(settings.coachGoalIds?.sorted()?.joinToString(",") ?: "absent").append('\n')
        sb.append("weekly|").append(settings.weeklyMinutes?.toSortedMap()?.entries?.joinToString(",") { "${it.key}:${it.value}" } ?: "absent").append('\n')
        sb.append("avail|").append(settings.availability.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }).append('\n')
        sb.append("grant|").append(grant.granted).append('|').append(grant.fromInclusive ?: "absent").append('|').append(grant.untilExclusive ?: "absent").append('\n')
        sb.append("declined|").append(journal.input.declined).append('\n')
        sb.append("live|").append(journal.input.live).append('\n')
        sb.append("equip|").append(journal.input.equipment.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.kind}:${it.tare?.let(::canonicalNumber) ?: "absent"}" }).append('\n')
        sb.append("decisions|").append(journal.input.decisions.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.at}:${it.applied}" }).append('\n')
        sb.append("sessions|").append(journal.input.sessions.map { it.id }.sorted().joinToString(",")).append('\n')
        sb.append("engagements|").append(journal.engagements.sortedBy { it.id }.joinToString(",") { engagement ->
            "${engagement.id}:${engagement.sport}:${engagement.dayIso}:${engagement.dayAt}:${engagement.startMinute}:${engagement.minutes}:${engagement.zoneId}:${engagement.status}:${engagement.exceptions.size}"
        }).append('\n')
        sb.append("entries|").append(journal.entries.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.entity}:${it.recorded}:${it.kind}:${it.deleted}" }).append('\n')
        sb.append("fp|").append(SelfDiff.fingerprint(journal)).append('\n')
        appendExtras(sb, journal)
        return sha256(sb.toString())
    }

    /**
     * Champs lus par le modèle et absents de [SelfDiff.fingerprint] :
     * contexte, zone, prévu, technique, tare, conditions de test, base d'objectif.
     * Les notes, la fréquence cardiaque et les valeurs Santé non admises sont omises.
     */
    private fun appendExtras(sb: StringBuilder, journal: SelfJournal) {
        val gate = HealthGate.gate(journal)
        val seen = HashSet<String>()
        for (activity in gate.activities) {
            if (!seen.add(activity.id)) continue
            sb.append("ax|").append(activity.id)
            sb.append('|').append(activity.context)
            sb.append('|').append(activity.zone)
            sb.append('|').append(activity.planned.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" })
            sb.append('|').append(activity.rpe?.let(::canonicalNumber) ?: "absent")
            sb.append('|').append(activity.carriedKg?.let(::canonicalNumber) ?: "absent")
            sb.append('|').append(activity.activeDuration ?: "absent")
            for (set in activity.sets.sortedBy { it.id }) {
                sb.append(';').append(set.id)
                sb.append(':').append(set.block)
                sb.append(':').append(set.perSide)
                sb.append(':').append(set.techniqueOk?.toString() ?: "absent")
                sb.append(':').append(set.at)
                sb.append(':').append(set.load.tare?.let(::canonicalNumber) ?: "absent")
                sb.append(':').append(set.rpe?.let(::canonicalNumber) ?: "absent")
                sb.append(':').append(set.rir ?: "absent")
            }
            sb.append('\n')
        }
        val seenTests = HashSet<String>()
        for (test in journal.tests) {
            if (!seenTests.add(test.id)) continue
            val course = test.conditions?.course
            sb.append("tx|").append(test.id)
            sb.append('|').append(test.seconds?.let(::canonicalNumber) ?: "absent")
            sb.append('|').append(course?.flat?.toString() ?: "absent")
            sb.append('|').append(course?.measured?.toString() ?: "absent")
            sb.append('\n')
        }
        val seenGoals = HashSet<String>()
        for (goal in journal.input.goals) {
            if (!seenGoals.add(goal.id)) continue
            sb.append("gx|").append(goal.id)
            sb.append('|').append(goal.unit)
            sb.append('|').append(goal.baseline?.let(::canonicalNumber) ?: "absent")
            sb.append('|').append(goal.baselineAt ?: "absent")
            sb.append('|').append(goal.created)
            sb.append('|').append(goal.exerciseTarget?.exercise ?: "absent")
            sb.append('|').append(goal.lowerIsBetter?.toString() ?: "absent")
            sb.append('|').append(goal.programId ?: "absent")
            sb.append('\n')
        }
    }
}
