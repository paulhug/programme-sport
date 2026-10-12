package com.programmesport

/**
 * Empreinte des entrées d'une décision, reprise de
 * `SportDecisions.inputsDigest` au SHA `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`
 * (`mistral/sport-hardening-2027`, SPORT-S-01 et SPORT-S-02).
 *
 * Seule cette fonction est raccordée. `SportDecisions.of`, `ofMultisport` et les
 * écrans Compose de ce SHA ne le sont pas : le produit explique déjà la dose par
 * `LegacyDecisions` et `DecisionExplainer`.
 *
 * L'instant passé est celui de la décision. Une relecture compare avec ce même
 * instant : l'horloge seule ne périme pas la proposition.
 */
object SportInputDigest {
    fun inputsDigest(pack: Pack, input: Input, tests: List<TestResult>, now: Long): String {
        // Empreinte des ENTRÉES UTILISÉES PAR LA DÉCISION : toute entrée qui influence une
        // prescription doit changer l'empreinte, sinon une décision périmée peut être publiée
        // (revue Work J). Ordre canonique déterministe : tri par identifiant, champs dans un
        // ordre fixe ; les champs de journal influençant la décision (technique, RIR,
        // latéralité, prescription d'origine, contexte) sont inclus.
        // Empreinte cryptographique (SHA-256) : String.hashCode possède des collisions
        // triviales (ex. "Aa"/"BB" = 2112) qui rendaient deux objectifs distincts
        // interchangeables dans une même décision (revue Work O).
        // SPORT-S-01 (corrigé) : le séparateur `§` n'est pas protégé — un identifiant ou un
        // nom contenant lui-même `§` pouvait fusionner avec le champ suivant et produire
        // deux journaux distincts sous une même empreinte. Chaque valeur est désormais
        // encodée longueur-préfixe : aucune sous-chaîne d'entrée ne peut changer la frontière.
        val canonical = StringBuilder()
        fun add(value: String) {
            canonical.append(value.length).append(':').append(value).append('\n')
        }
        add("v:" + pack.version)
        add("n:$now")
        add("pace:" + input.settings.easyPace)
        add("maxmin:" + input.settings.coachMaxMinutes)
        add("avail:" + input.settings.availability.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" })
        input.activities.sortedBy { it.id }.forEach { a ->
            add("a:" + listOf(a.id, a.at.toString(), a.sport, a.context, a.duration.toString(), a.distanceM.toString(), a.rpe.toString(), a.state.toString()).joinToString("\u0001") { it })
            add("a-targets:" + a.targets.joinToString("\u0002") { listOf(it.id, it.exercise, it.sets.toString(), it.reps.toString(), it.seconds.toString(), it.distanceM.toString(), it.load.toString(), it.rest.toString(), it.tempo.toString(), it.rir.toString(), it.perSide.toString(), it.paceLow.toString(), it.paceHigh.toString(), it.hard.toString()).joinToString("\u0001") })
            add("a-sets:" + a.sets.sortedBy { it.id }.joinToString("\u0002") { listOf(it.id, it.exercise, it.reps.toString(), it.seconds.toString(), it.load.toString(), it.rir.toString(), it.rpe.toString(), it.techniqueOk.toString(), it.perSide.toString()).joinToString("\u0001") })
        }
        // SPORT-S-02 (corrigé) : `exerciseTarget` (exercice visé, mesure, CHARGE, répétitions,
        // fenêtre, latéralité) influençait la prescription mais pas l'empreinte : deux objectifs
        // de charge différente (60 kg et 65 kg) étaient interchangeables dans une décision.
        input.goals.sortedBy { it.id }.forEach { g ->
            add("g:" + listOf(g.id, g.name, g.quality, g.metric, g.target.toString(), g.unit, g.priority.toString(), g.deadline.toString(), g.status.toString(), g.created.toString(), g.baseline.toString(), g.baselineAt.toString(), g.lowerIsBetter.toString()).joinToString("\u0001"))
            g.exerciseTarget?.let { t ->
                add("g-target:" + listOf(t.exercise, t.measure.toString(), t.load.toString(), t.reps.toString(), t.windowSeconds.toString(), t.perSide.toString()).joinToString("\u0001"))
            }
        }
        input.pain.sortedBy { it.id }.forEach { p -> add("p:${p.id}:${p.zone}:${p.rules}:${p.status}:${p.redFlag}:${p.until}") }
        input.equipment.sortedBy { it.id }.forEach { e -> add("e:${e.id}:${e.confirmed}:" + e.values.joinToString(",")) }
        tests.sortedBy { it.id }.forEach { t -> add("t:${t.id}:${t.protocol}:${t.version}:${t.value}:${t.at}:${t.respected}:${t.context}") }
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(canonical.toString().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(16)
    }
}

/** Empreinte retenue au moment d'une proposition du coach, pour la comparer plus tard au journal. */
data class ProposalStamp(
    val decidedAt: Long,
    val inputsDigest: String,
    val planIds: Set<String>,
)

object ProposalFreshness {
    fun stamp(trajectory: CoachTrajectory, pack: Pack, input: Input, tests: List<TestResult>, now: Long) = ProposalStamp(
        now,
        SportInputDigest.inputsDigest(pack, input, tests, now),
        (trajectory.sessions.map { it.plan.id } + trajectory.candidates.map { it.id }).toSet(),
    )

    /** Vrai si le journal, relu à l'instant de la proposition, n'a plus la même empreinte. */
    fun changed(stamp: ProposalStamp, pack: Pack, input: Input, tests: List<TestResult>): Boolean =
        SportInputDigest.inputsDigest(pack, input, tests, stamp.decidedAt) != stamp.inputsDigest
}
