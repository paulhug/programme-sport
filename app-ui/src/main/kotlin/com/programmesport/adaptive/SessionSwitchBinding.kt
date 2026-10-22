package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId

/** Une adaptation des types et identités réels ; aucune reconnaissance de phrase moteur. */
internal object SessionSwitchBinding {
    data class Flavor(val kind: SessionKind, val focus: SessionFocus? = null,
        val run: RunSessionsOnDemand.Kind? = null, val multi: MultisportOnDemand.MultisportSessionKind? = null) {
        val id: String get() = listOfNotNull(kind.name, focus?.name, run?.name, multi?.name).joinToString(":")
        val label: String get() = focus?.label ?: run?.label ?: multi?.label ?: kind.label
    }
    val flavors = SessionKind.entries.flatMap { kind -> when (kind) {
        SessionKind.STRENGTH, SessionKind.CALISTHENICS -> SessionFocus.entries.map { Flavor(kind, focus = it) }
        SessionKind.RUN -> RunSessionsOnDemand.Kind.entries.map { Flavor(kind, run = it) }
        SessionKind.WALK, SessionKind.RUCK -> MultisportOnDemand.MultisportSessionKind.entries.map { Flavor(kind, multi = it) }
        SessionKind.BIKE -> listOf(MultisportOnDemand.MultisportSessionKind.ENDURANCE, MultisportOnDemand.MultisportSessionKind.INTERVALS).map { Flavor(kind, multi = it) }
        else -> listOf(Flavor(kind))
    } }
    fun proof(choice: SwitchChoice, kind: SessionKind) = OnDemandTypedAdapter.SessionProof(
        supervisedPool = kind == SessionKind.SWIM && choice.confirmed == true,
        indoorBike = kind == SessionKind.BIKE && choice.confirmed == true)

    fun bridge(pack: Pack, facts: OnDemandLocalFacts, view: SessionChangeView, now: Long): OnDemandTypedAdapter.OnDemandBridge {
        val explained = SessionOnDemand.proposeExplained(pack,
            SessionOnDemandBridge.input(pack, facts.copy(sessionEquipmentIds = view.sessionEquipmentIds)), now,
            view.consultation.proposal.request, facts.tests)
        return OnDemandTypedAdapter.from(explained, pack, now, view.confirmationProof)
    }
    fun demand(choice: SwitchChoice, facts: OnDemandLocalFacts): SessionDemand? {
        val f = flavors.firstOrNull { it.id == choice.type } ?: return null
        val minutes = choice.minutes ?: return null
        val gear = when (choice.equipment) {
            SwitchEquipmentChoice.NONE -> emptySet()
            SwitchEquipmentChoice.SAVED -> facts.storedEquipment.filter { it.confirmed }.map { it.id }.toSet()
            SwitchEquipmentChoice.ON_SITE -> choice.onSite
            null -> null
        }
        return SessionDemand(f.kind, minutes, choice.equipment == SwitchEquipmentChoice.NONE,
            gear, focus = f.focus, runKind = f.run, multisportKind = f.multi)
    }
    fun catalog(pack: Pack, facts: OnDemandLocalFacts, now: Long): List<SwitchSport> {
        val gear = SwitchEquipment(facts.storedEquipment.filter { it.confirmed }.map { it.name },
            pack.equipment.map { SwitchOption(it.id, it.name) })
        fun option(f: Flavor): SwitchOption {
            val v = SessionChange.consult(pack, facts, now, f.kind, 45, false, focus = f.focus, runKind = f.run, multisportKind = f.multi)
            val typed = bridge(pack, facts, v, now)
            return SwitchOption(f.id, f.label, refusal = if (typed.refusals.any { OnDemandWords.isPredictable(it.cause) })
                OnDemandTypedAdapter.sessionSwitchScene(typed) else null)
        }
        return SessionKind.entries.filter { it != SessionKind.CALISTHENICS }.map { kind ->
            val practices = if (kind == SessionKind.STRENGTH) listOf(SessionKind.STRENGTH, SessionKind.CALISTHENICS).map { k ->
                SwitchPractice(SwitchOption(k.name, k.label), flavors.filter { it.kind == k }.map(::option))
            } else emptyList()
            val types = if (practices.isEmpty()) flavors.filter { it.kind == kind }.map(::option) else emptyList()
            val confirmation = when (kind) {
                SessionKind.SWIM -> SwitchConfirmation(OnDemandConfirmation2027.SUPERVISED_POOL,
                    "Je nage aujourd'hui dans une piscine surveillée", "Cochez la piscine surveillée pour voir la séance.")
                SessionKind.BIKE -> SwitchConfirmation(OnDemandConfirmation2027.INDOOR_BIKE,
                    "J'ai un vélo d'intérieur pour cette séance", "Confirmez le vélo d'intérieur pour continuer.", elsewhereFr = "Pour une sortie dehors : Outdoor")
                else -> null
            }
            // La présélection vélo est une valeur de case dans l'hôte, jamais une réponse confirmée par settle().
            SwitchSport(SwitchOption(kind.sport, sports[kind.sport] ?: kind.label, refusal = types.singleOrNull()?.refusal), types, sessionChangeShortcuts,
                practices, confirmation, gear.takeIf { kind in setOf(SessionKind.STRENGTH, SessionKind.HYROX) }, 10..180)
        }
    }
    fun preview(pack: Pack, view: SessionChangeView, typed: OnDemandTypedAdapter.OnDemandBridge, zone: ZoneId, now: Long): PlanPreviewScene? {
        val plan = view.consultation.proposal.plan?.plan ?: return null
        val exercises = pack.exercises.associateBy { it.id }
        val names = pack.equipment.associate { it.id to it.name }
        val request = view.editorialRequest()
        val base = PlanPreviews.of(plan, exercises, zone)
        return base.copy(titleFr = OnDemandWords.sessionTitleFr(request, view.hyroxGoalFr), know = OnDemandWords.lines(typed.report, zone, now),
            blocks = base.blocks.map { block -> block.copy(steps = block.steps.map { row ->
                val step = plan.steps.first { it.id == row.id }
                val exercise = exercises[step.exercise]
                val equipment = exercise?.equipment.orEmpty().mapNotNull { names[it] }.joinToString(", ").ifBlank { null }
                row.copy(nameFr = OnDemandWords.stepTitleFr(request, step, plan.steps, exercise?.fr),
                    prescription = row.prescription.copy(loadFr = Prescriptions.loadFr(step.load, equipment)))
            }) })
    }
}
