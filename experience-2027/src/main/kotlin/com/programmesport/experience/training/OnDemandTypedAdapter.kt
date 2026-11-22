package com.programmesport.experience.training

import com.programmesport.Coach
import com.programmesport.HyroxChain
import com.programmesport.HyroxPrograms
import com.programmesport.MultisportOnDemand
import com.programmesport.Pack
import com.programmesport.Plan
import com.programmesport.PlanDurationPresentation
import com.programmesport.RunSessionsOnDemand
import com.programmesport.RunTrainingZones
import com.programmesport.SessionKind
import com.programmesport.SessionOnDemand
import com.programmesport.SessionOnDemandRequest
import com.programmesport.SportReasons
import com.programmesport.StepPrescriptions

/**
 * CW-ENGINES-002 — pont technique entre les causes typées des moteurs à la demande et les types
 * d'Experience déjà écrits par Claude (`OnDemandReport2027`, `Refusal2027`, actions, `Prescription`).
 *
 * Une action ne se déduit que d'un [SportReasons.Code], des [SportReasons.Facts] et d'une
 * [SportReasons.Alternative] admissible. [SportReasons.Reason.legacyText] est recopié tel quel pour
 * le diagnostic et le repli d'[OnDemandPhrases] ; il ne choisit ni la cause ni l'action.
 *
 * Aucune valeur n'est inventée : un fait absent reste absent. Une interdiction de sécurité
 * (signal d'alerte) ne propose aucune action. Le plan n'est pas recopié ni recomposé.
 *
 * Une confirmation ([OnDemandConfirmation2027]) ne sort que d'une [SessionProof] fournie par
 * l'hôte. Un avis du moteur, une règle du pack ou l'accès au matériel ne la fabriquent pas.
 *
 * Les mots et le Compose de `SessionSwitch` restent ceux de Claude. [sessionSwitchScene] produit
 * le [RefusalScene2027] que `SwitchOption.refusal` et `SwitchProposal.Refused` attendent
 * (contrat L-CL-26, lu à `f11af17c`).
 */
object OnDemandTypedAdapter {

    private const val DAY_MS = 86_400_000L

    /** Lecture d'une référence de course. Ce n'est pas un type d'écran : l'Experience n'a qu'une cause, `RUN_TEST_MISSING`. */
    data class RunReferenceReading(
        val state: State,
        val reference: SportReasons.Reference?,
    ) {
        enum class State { ABSENT, EXPIRED, UNUSABLE, COOPER_WITHOUT_ZONES, APPLIED_LEGER, APPLIED_COOPER, PREFERRED_TEN_KM }
    }

    /**
     * Résultat du pont. Les champs d'écran sont les types Experience existants.
     * [reasons] conserve la décision du moteur, texte compris, pour le diagnostic.
     */
    data class OnDemandBridge(
        /** Le plan du moteur, la même instance : le pont ne le reconstruit pas. */
        val plan: Plan?,
        val report: OnDemandReport2027,
        /** Une [Refusal2027] par phrase de refus du moteur, même ordre. */
        val refusals: List<Refusal2027>,
        /** Mots de Claude, via [OnDemandWords.refusal]. Leurs actions peuvent être plus larges que [actions]. */
        val words: RefusalScene2027,
        /** Actions admissibles. Vide sous un signal d'alerte. */
        val actions: List<RefusalAction2027>,
        /** Prescription moteur, champ à champ. */
        val prescriptions: List<StepPrescriptions.Prescription>,
        /** Prescription déjà dite par [Prescriptions], une par étape, même ordre. */
        val said: List<Prescription>,
        /** Phases HYROX lues sur le plan ; null hors séance hybride. Les transitions n'ont pas de durée. */
        val chain: HyroxChain.Chain?,
        val refusalReasons: List<SportReasons.Reason>,
        val noticeReasons: List<SportReasons.Reason>,
        val context: RefusalContext2027,
        val runReference: RunReferenceReading?,
        /** Identifiants déclarés absents du catalogue. Jamais transformés en charge. */
        val unknownEquipmentIds: List<String>,
        /**
         * Disponibilité du matériel, règle du pack et preuve hôte, séparées.
         * [OnDemandReport2027.confirmations] n'en retient que la partie effective.
         */
        val confirmation: ConfirmationReading,
    )

    /**
     * Case réellement cochée pour cette séance. Null ou [SessionProof] vide : aucune preuve,
     * donc aucune confirmation. L'hôte la tire de `SwitchChoice.confirmed` ; le moteur ne l'a pas.
     */
    data class SessionProof(
        /** « Je nage aujourd'hui dans une piscine surveillée ». Jamais déduite du profil. */
        val supervisedPool: Boolean = false,
        /** « J'ai un vélo d'intérieur pour cette séance ». Jamais déduite du profil. */
        val indoorBike: Boolean = false,
    )

    /** Ce que le moteur a déjà tranché sur l'accès au matériel. Ce n'est pas une case cochée. */
    enum class EquipmentAccess { NOT_IN_PLAY, GRANTED, DENIED }

    /**
     * Une confirmation possible. [proven] vient de l'hôte. [preselected] dit seulement si l'interface
     * peut présenter la case cochée au départ (vélo enregistré) : elle n'écrit rien dans le rapport.
     */
    data class ConfirmationSlot(
        val kind: OnDemandConfirmation2027,
        val access: EquipmentAccess,
        /** Rappel du pack (`SUPERVISED_POOL_RULE`). Jamais une preuve. */
        val packRule: Boolean,
        /** Présélection d'interface. Vrai seulement pour le vélo déjà confirmé dans l'inventaire permanent. */
        val preselected: Boolean,
        /** Case cochée transmise par [SessionProof]. */
        val proven: Boolean,
        /** Le moteur a proposé une séance, et la case n'est pas encore prouvée. */
        val stillRequired: Boolean,
    )

    /** Lecture technique. Pas un type d'écran. */
    data class ConfirmationReading(
        /** Preuve reçue. Absente : les deux cases sont fausses. */
        val proof: SessionProof,
        val slots: List<ConfirmationSlot>,
    ) {
        /** Confirmations effectives : case prouvée et accès déjà accordé par le moteur. */
        val effective: Set<OnDemandConfirmation2027> =
            slots.filter { it.proven && it.access == EquipmentAccess.GRANTED }.map { it.kind }.toSet()

        /** Encore exigées avant le départ d'une séance que le moteur a proposée. */
        val missingBeforeStart: Set<OnDemandConfirmation2027> =
            slots.filter { it.stillRequired }.map { it.kind }.toSet()
    }

    fun from(
        explained: SessionOnDemand.ExplainedProposal,
        pack: Pack,
        now: Long,
        proof: SessionProof? = null,
    ): OnDemandBridge {
        val proposal = explained.proposal
        val plan = proposal.plan?.plan
        return assemble(
            request = proposal.request,
            plan = plan,
            estimatedMinutes = proposal.plan?.estimatedMinutes,
            blockers = proposal.blockers,
            noticeTexts = (proposal.notices + proposal.plan?.adjustments.orEmpty()).distinct(),
            refusalReasons = explained.refusals,
            noticeReasons = explained.notices,
            intents = explained.intents,
            pack = pack,
            now = now,
            proof = proof,
        )
    }

    fun from(
        explained: RunSessionsOnDemand.Explained,
        request: SessionOnDemandRequest,
        pack: Pack,
        now: Long,
        proof: SessionProof? = null,
    ): OnDemandBridge =
        fromReport(request, explained.report.plan, explained.report.blockers, explained.report.notices, explained.refusals, explained.notices, explained.intents, pack, now, proof)

    fun from(
        explained: MultisportOnDemand.Explained,
        request: SessionOnDemandRequest,
        pack: Pack,
        now: Long,
        proof: SessionProof? = null,
    ): OnDemandBridge =
        fromReport(request, explained.report.plan, explained.report.blockers, explained.report.notices, explained.refusals, explained.notices, explained.intents, pack, now, proof)

    fun from(
        explained: HyroxPrograms.Explained,
        request: SessionOnDemandRequest,
        pack: Pack,
        now: Long,
        proof: SessionProof? = null,
    ): OnDemandBridge =
        fromReport(request, explained.report.plan, explained.report.blockers, explained.report.notes, explained.refusals, explained.notices, explained.intents, pack, now, proof)

    /** Cause d'écran d'une raison. Le texte historique est joint, il ne décide pas. */
    fun refusalOf(reason: SportReasons.Reason): Refusal2027 {
        val cause = presentation(reason.code)
        val minutes = if (cause == OnDemandRefusal2027.DURATION_TOO_SHORT) feasibleMinutes(reason) else null
        val said = if (cause == OnDemandRefusal2027.DURATION_TOO_SHORT && minutes == null) OnDemandRefusal2027.UNKNOWN else cause
        return Refusal2027(said, if (said == OnDemandRefusal2027.DURATION_TOO_SHORT) minutes else null, reason.legacyText)
    }

    /**
     * Actions admissibles. Un signal d'alerte retire tout. Une restriction d'effort retire les actions
     * qui lanceraient cet effort. Sans [SportReasons.Alternative], aucune action.
     */
    fun actionsOf(reasons: List<SportReasons.Reason>): List<RefusalAction2027> {
        if (reasons.any { it.code == SportReasons.Code.RED_FLAG_PAIN }) return emptyList()
        val effortBlocked = reasons.any {
            it.code == SportReasons.Code.RESTRICTION_NO_RUN_OR_IMPACT ||
                it.code == SportReasons.Code.PAIN_ZONE_BLOCKS_DISCIPLINE ||
                it.code == SportReasons.Code.SAFETY_REFUSAL ||
                it.code == SportReasons.Code.ANATOMICAL_LOAD_HIGH
        }
        return reasons.mapNotNull { reason ->
            val alt = reason.alternative ?: return@mapNotNull null
            val action = actionOf(reason, alt) ?: return@mapNotNull null
            if (effortBlocked && action.action in EFFORT_ACTIONS) null else action
        }.distinctBy { it.action to it.minutes }
    }

    /**
     * Scène à poser sur `SwitchOption.refusal` ou `SwitchProposal.Refused` (L-CL-26).
     * Les phrases viennent d'[OnDemandWords] ; les boutons sont [OnDemandBridge.actions].
     */
    fun sessionSwitchScene(bridge: OnDemandBridge): RefusalScene2027 = bridge.words.copy(actions = bridge.actions)

    private fun fromReport(
        request: SessionOnDemandRequest,
        plan: Plan?,
        blockers: List<String>,
        notices: List<String>,
        refusalReasons: List<SportReasons.Reason>,
        noticeReasons: List<SportReasons.Reason>,
        intents: Map<String, StepPrescriptions.Intent>,
        pack: Pack,
        now: Long,
        proof: SessionProof?,
    ): OnDemandBridge = assemble(
        request, plan, plan?.let { Coach.estimateMinutes(it) }, blockers, notices.distinct(),
        refusalReasons, noticeReasons, intents, pack, now, proof,
    )

    private fun assemble(
        request: SessionOnDemandRequest,
        plan: Plan?,
        estimatedMinutes: Int?,
        blockers: List<String>,
        noticeTexts: List<String>,
        refusalReasons: List<SportReasons.Reason>,
        noticeReasons: List<SportReasons.Reason>,
        intents: Map<String, StepPrescriptions.Intent>,
        pack: Pack,
        now: Long,
        proof: SessionProof?,
    ): OnDemandBridge {
        val prescriptions = plan?.let { StepPrescriptions.of(it, intents) }.orEmpty()
        val refusals = refusalReasons.map(::refusalOf)
        val context = contextOf(refusalReasons)
        val actions = actionsOf(refusalReasons)
        val words = OnDemandWords.refusal(refusals, context)
        val reference = runReference(refusalReasons + noticeReasons, prescriptions, now)
        val unknownEquipment = noticeReasons
            .filter { it.code == SportReasons.Code.EQUIPMENT_UNKNOWN_TO_CATALOG }
            .flatMap { it.facts.equipmentIds }
            .distinct()
        val chain = if (plan?.sport == "hyrox") HyroxChain.of(plan, intents) else null
        val confirmation = confirmationOf(request, plan, noticeReasons, refusalReasons, proof)
        return OnDemandBridge(
            plan = plan,
            report = OnDemandReport2027(
                request = requestOf(request),
                estimatedMinutes = estimatedMinutes,
                displayMinutes = plan?.let(PlanDurationPresentation::minutes),
                budgetMinutes = budgetOf(request, refusalReasons + noticeReasons),
                volume = volumeOf(noticeReasons),
                paceTestAt = paceTestAt(noticeReasons, prescriptions),
                paceTestEstimated = reference?.state == RunReferenceReading.State.APPLIED_COOPER,
                carried = carriedOf(noticeReasons, prescriptions),
                confirmations = confirmation.effective,
                sessionEquipmentFr = equipmentNames(pack, noticeReasons),
                notices = noticeTexts,
                blockers = blockers,
            ),
            refusals = refusals,
            words = words,
            actions = actions,
            prescriptions = prescriptions,
            said = plan?.steps?.map { step ->
                Prescriptions.of(step, pack.exercises.firstOrNull { it.id == step.exercise })
            }.orEmpty(),
            chain = chain,
            refusalReasons = refusalReasons,
            noticeReasons = noticeReasons,
            context = context,
            runReference = reference,
            unknownEquipmentIds = unknownEquipment,
            confirmation = confirmation,
        )
    }

    private fun presentation(code: SportReasons.Code): OnDemandRefusal2027 = when (code) {
        SportReasons.Code.CLIMBING_NOT_PRESCRIBABLE -> OnDemandRefusal2027.CLIMB_NOT_GUIDED
        SportReasons.Code.SWIM_INTERVALS_UNSUPPORTED,
        SportReasons.Code.GUIDANCE_SWIM_REFERENCES_MISSING -> OnDemandRefusal2027.SWIM_INTERVALS
        SportReasons.Code.HYROX_GOAL_REQUIRED -> OnDemandRefusal2027.HYROX_NO_GOAL
        SportReasons.Code.EASY_PACE_MISSING -> OnDemandRefusal2027.HYROX_NO_EASY_PACE
        SportReasons.Code.RUN_REFERENCE_MISSING,
        SportReasons.Code.GUIDANCE_TAKE_RUN_TEST -> OnDemandRefusal2027.RUN_TEST_MISSING
        SportReasons.Code.LONG_RUN_NO_BASE,
        SportReasons.Code.LONG_RUN_BASE_TOO_SHORT -> OnDemandRefusal2027.LONG_RUN_BASE_MISSING
        SportReasons.Code.BUDGET_TOO_SHORT -> OnDemandRefusal2027.DURATION_TOO_SHORT
        SportReasons.Code.SESSION_ALREADY_ACTIVE -> OnDemandRefusal2027.SESSION_OPEN
        SportReasons.Code.RED_FLAG_PAIN -> OnDemandRefusal2027.RED_FLAG
        SportReasons.Code.DISCIPLINE_PAUSED -> OnDemandRefusal2027.SPORT_PAUSED
        SportReasons.Code.GUIDANCE_EASY_RUN_AVAILABLE -> OnDemandRefusal2027.EASY_RUN_STILL_OFFERED
        else -> OnDemandRefusal2027.UNKNOWN
    }

    private fun feasibleMinutes(reason: SportReasons.Reason): Int? {
        val minutes = reason.alternative?.minutes ?: reason.facts.requiredMinutes
        return minutes?.takeIf { it > 0 }
    }

    private fun actionOf(reason: SportReasons.Reason, alt: SportReasons.Alternative): RefusalAction2027? {
        val kind = when (alt.action) {
            SportReasons.Action.RECORD_FREE_PRACTICE ->
                if (alt.sport == "climb" || reason.facts.sport == "climb") OnDemandAction2027.LOG_CLIMB else null
            SportReasons.Action.CREATE_HYROX_GOAL -> OnDemandAction2027.CREATE_HYROX_GOAL
            SportReasons.Action.SET_EASY_PACE -> OnDemandAction2027.SET_EASY_PACE
            SportReasons.Action.TAKE_RUN_TEST -> OnDemandAction2027.TAKE_LUC_LEGER
            SportReasons.Action.SWITCH_TO_EASY_RUN,
            SportReasons.Action.BUILD_EASY_RUN_BASE -> OnDemandAction2027.SEE_EASY_RUN
            SportReasons.Action.REQUEST_AT_LEAST_MINUTES -> OnDemandAction2027.SEE_WITH_MINUTES
            SportReasons.Action.RESUME_OR_STOP_SESSION -> OnDemandAction2027.RESUME_SESSION
            SportReasons.Action.REACTIVATE_DISCIPLINE -> OnDemandAction2027.OPEN_PREFERENCES
            SportReasons.Action.CONSULT_PROFESSIONAL,
            SportReasons.Action.CONFIRM_EQUIPMENT_FOR_SESSION,
            SportReasons.Action.CONFIRM_SUPERVISED_POOL,
            SportReasons.Action.WIDEN_EQUIPMENT,
            SportReasons.Action.REQUEST_MOBILITY,
            SportReasons.Action.CHOOSE_OTHER_DISCIPLINE,
            SportReasons.Action.ENTER_CARRIED_LOAD_AT_END,
            SportReasons.Action.ENTER_LOAD_USED -> null
        } ?: return null
        val minutes = if (kind == OnDemandAction2027.SEE_WITH_MINUTES) feasibleMinutes(reason) else null
        if (kind == OnDemandAction2027.SEE_WITH_MINUTES && minutes == null) return null
        return RefusalAction2027(kind, labelOf(kind, minutes), minutes)
    }

    private val EFFORT_ACTIONS = setOf(
        OnDemandAction2027.SEE_EASY_RUN,
        OnDemandAction2027.SEE_WITH_MINUTES,
        OnDemandAction2027.TAKE_LUC_LEGER,
        OnDemandAction2027.RESUME_SESSION,
    )

    /** Les libellés restent ceux d'[OnDemandWords] : le pont ne réécrit pas les mots. */
    private fun labelOf(action: OnDemandAction2027, minutes: Int?): String {
        val probe = when (action) {
            OnDemandAction2027.LOG_CLIMB -> Refusal2027(OnDemandRefusal2027.CLIMB_NOT_GUIDED)
            OnDemandAction2027.CREATE_HYROX_GOAL -> Refusal2027(OnDemandRefusal2027.HYROX_NO_GOAL)
            OnDemandAction2027.SET_EASY_PACE -> Refusal2027(OnDemandRefusal2027.HYROX_NO_EASY_PACE)
            OnDemandAction2027.TAKE_LUC_LEGER -> Refusal2027(OnDemandRefusal2027.RUN_TEST_MISSING)
            OnDemandAction2027.SEE_EASY_RUN -> Refusal2027(OnDemandRefusal2027.LONG_RUN_BASE_MISSING)
            OnDemandAction2027.SEE_WITH_MINUTES -> Refusal2027(OnDemandRefusal2027.DURATION_TOO_SHORT, minutes)
            OnDemandAction2027.RESUME_SESSION -> Refusal2027(OnDemandRefusal2027.SESSION_OPEN)
            OnDemandAction2027.OPEN_PREFERENCES -> Refusal2027(OnDemandRefusal2027.SPORT_PAUSED)
        }
        return OnDemandWords.refusal(listOf(probe)).actions.first { it.action == action }.labelFr
    }

    private fun contextOf(reasons: List<SportReasons.Reason>): RefusalContext2027 {
        val cooper = reasons.any { it.facts.reference?.kind == SportReasons.ReferenceKind.COOPER_ESTIMATE }
        val longest = reasons
            .filter { it.code == SportReasons.Code.LONG_RUN_BASE_TOO_SHORT }
            .mapNotNull { it.facts.referenceSeconds }
            .maxOrNull()
            ?.let { (it / 60).toInt() }
        return RefusalContext2027(cooperInHistory = cooper, longestConfirmedRunMinutes = longest,
            preferredTenKm = reasons.any { it.facts.reference?.kind == SportReasons.ReferenceKind.TEN_KM_TEST })
    }

    private fun runReference(
        reasons: List<SportReasons.Reason>,
        prescriptions: List<StepPrescriptions.Prescription>,
        now: Long,
    ): RunReferenceReading? {
        val applied = reasons.any { it.code == SportReasons.Code.RUN_ZONES_FROM_LEGER } ||
            prescriptions.any { it.pace?.basis == StepPrescriptions.PaceBasis.LEGER_TEST }
        val cooperNotice = reasons.any { it.code == SportReasons.Code.RUN_ZONES_FROM_COOPER_ESTIMATE } ||
            prescriptions.any { it.pace?.basis == StepPrescriptions.PaceBasis.COOPER_ESTIMATE }
        val cooperApplied = prescriptions.any { it.pace?.basis == StepPrescriptions.PaceBasis.COOPER_ESTIMATE }
        val missing = reasons.firstOrNull { it.code == SportReasons.Code.RUN_REFERENCE_MISSING }
        val legerNotice = reasons.firstOrNull { it.code == SportReasons.Code.RUN_ZONES_FROM_LEGER }
        if (!applied && !cooperNotice && missing == null && legerNotice == null) return null
        val windowStart = now - RunTrainingZones.WINDOW_DAYS * DAY_MS
        val reference = legerNotice?.facts?.reference
            ?: reasons.firstOrNull { it.code == SportReasons.Code.RUN_ZONES_FROM_COOPER_ESTIMATE }?.facts?.reference
            ?: missing?.facts?.reference
        val state = when {
            applied -> RunReferenceReading.State.APPLIED_LEGER
            cooperApplied -> RunReferenceReading.State.APPLIED_COOPER
            reference?.kind == SportReasons.ReferenceKind.TEN_KM_TEST -> RunReferenceReading.State.PREFERRED_TEN_KM
            reference?.kind == SportReasons.ReferenceKind.COOPER_ESTIMATE || cooperNotice ->
                RunReferenceReading.State.COOPER_WITHOUT_ZONES
            reference?.kind == SportReasons.ReferenceKind.LEGER_TEST &&
                reference.at != null && (reference.at!! < windowStart || reference.at!! > now) ->
                RunReferenceReading.State.EXPIRED
            reference?.kind == SportReasons.ReferenceKind.LEGER_TEST -> RunReferenceReading.State.UNUSABLE
            else -> RunReferenceReading.State.ABSENT
        }
        return RunReferenceReading(state, reference)
    }

    private fun budgetOf(request: SessionOnDemandRequest, reasons: List<SportReasons.Reason>): Int? =
        reasons.firstNotNullOfOrNull { it.facts.budgetMinutes } ?: request.minutes

    private fun volumeOf(notices: List<SportReasons.Reason>): VolumeBasis2027? {
        val reason = notices.firstOrNull { it.code == SportReasons.Code.LONG_RUN_CAPPED }
            ?: notices.firstOrNull { it.code == SportReasons.Code.VOLUME_FROM_REFERENCE }
            ?: notices.firstOrNull { it.code == SportReasons.Code.VOLUME_PRUDENT_NO_REFERENCE }
            ?: return null
        val sport = reason.facts.sport ?: reason.facts.runKind?.let { "run" } ?: return null
        val main = reason.facts.plannedSeconds ?: return null
        if (reason.facts.referenceSeconds != null && reason.facts.factor == null) return null
        return VolumeBasis2027(
            sport = sport,
            mainSeconds = main,
            referenceSeconds = reason.facts.referenceSeconds,
            referenceAt = reason.facts.reference?.at,
            factor = reason.facts.factor ?: 1.25,
            continuous = reason.code == SportReasons.Code.LONG_RUN_CAPPED,
        )
    }

    private fun paceTestAt(
        notices: List<SportReasons.Reason>,
        prescriptions: List<StepPrescriptions.Prescription>,
    ): Long? {
        return notices.firstOrNull { it.code == SportReasons.Code.RUN_ZONES_FROM_LEGER }?.facts?.reference?.at
            ?: prescriptions.firstOrNull { it.pace?.basis == StepPrescriptions.PaceBasis.LEGER_TEST }?.pace?.basisAt
            ?: prescriptions.firstOrNull { it.pace?.basis == StepPrescriptions.PaceBasis.COOPER_ESTIMATE }?.pace?.basisAt
    }

    private fun carriedOf(
        notices: List<SportReasons.Reason>,
        prescriptions: List<StepPrescriptions.Prescription>,
    ): CarriedLoad2027? {
        val stated = notices.firstOrNull {
            it.code == SportReasons.Code.CARRIED_LOAD_UNKNOWN || it.code == SportReasons.Code.CARRIED_LOAD_FROM_REFERENCE
        }
        return when (stated?.code) {
            SportReasons.Code.CARRIED_LOAD_UNKNOWN -> CarriedLoad2027(null)
            SportReasons.Code.CARRIED_LOAD_FROM_REFERENCE -> stated.facts.carriedKg?.let { CarriedLoad2027(it) }
            else -> prescriptions.firstNotNullOfOrNull { it.carried }?.let { CarriedLoad2027(it.kg) }
        }
    }

    /**
     * Trois faits distincts : l'accès au matériel (décision du moteur), la règle du pack, la case cochée.
     * [SessionProof] absente : les cases restent non prouvées. Le plan n'est pas relu ni reconstruit.
     */
    private fun confirmationOf(
        request: SessionOnDemandRequest,
        plan: Plan?,
        notices: List<SportReasons.Reason>,
        refusals: List<SportReasons.Reason>,
        proof: SessionProof?,
    ): ConfirmationReading {
        val given = proof ?: SessionProof()
        val slots = buildList {
            if (request.kind == SessionKind.SWIM) add(swimConfirmation(plan, notices, refusals, given))
            if (request.kind == SessionKind.BIKE) add(bikeConfirmation(request, plan, notices, refusals, given))
        }
        return ConfirmationReading(given, slots)
    }

    private fun swimConfirmation(
        plan: Plan?,
        notices: List<SportReasons.Reason>,
        refusals: List<SportReasons.Reason>,
        proof: SessionProof,
    ): ConfirmationSlot {
        val access = access(plan, "swim", refusals.any { it.code == SportReasons.Code.POOL_NOT_CONFIRMED })
        val proven = proof.supervisedPool
        return ConfirmationSlot(
            kind = OnDemandConfirmation2027.SUPERVISED_POOL,
            access = access,
            packRule = notices.any { it.code == SportReasons.Code.SUPERVISED_POOL_RULE },
            preselected = false,
            proven = proven,
            stillRequired = access == EquipmentAccess.GRANTED && !proven,
        )
    }

    private fun bikeConfirmation(
        request: SessionOnDemandRequest,
        plan: Plan?,
        notices: List<SportReasons.Reason>,
        refusals: List<SportReasons.Reason>,
        proof: SessionProof,
    ): ConfirmationSlot {
        val access = access(plan, "bike", refusals.any { it.code == SportReasons.Code.EQUIPMENT_NOT_CONFIRMED })
        val punctual = "bike" in request.sessionEquipment && "bike" in equipmentIds(notices, SportReasons.Code.SESSION_EQUIPMENT_NOT_PERMANENT)
        val proven = proof.indoorBike
        return ConfirmationSlot(
            kind = OnDemandConfirmation2027.INDOOR_BIKE,
            access = access,
            packRule = false,
            preselected = access == EquipmentAccess.GRANTED && !punctual,
            proven = proven,
            stillRequired = access == EquipmentAccess.GRANTED && !proven,
        )
    }

    private fun access(plan: Plan?, sport: String, denied: Boolean): EquipmentAccess = when {
        denied -> EquipmentAccess.DENIED
        plan?.sport == sport -> EquipmentAccess.GRANTED
        else -> EquipmentAccess.NOT_IN_PLAY
    }

    private fun equipmentIds(notices: List<SportReasons.Reason>, code: SportReasons.Code): Set<String> =
        notices.filter { it.code == code }.flatMap { it.facts.equipmentIds }.toSet()

    private fun equipmentNames(pack: Pack, notices: List<SportReasons.Reason>): List<String> {
        val ids = notices
            .filter { it.code == SportReasons.Code.SESSION_EQUIPMENT_CONFIRMED }
            .flatMap { it.facts.equipmentIds }
            .distinct()
        val byId = pack.equipment.associateBy { it.id }
        return ids.mapNotNull { byId[it]?.name }
    }

    private fun requestOf(request: SessionOnDemandRequest) = OnDemandRequest2027(
        kind = when (request.kind) {
            SessionKind.STRENGTH -> OnDemandKind2027.STRENGTH
            SessionKind.RUN -> OnDemandKind2027.RUN
            SessionKind.MOBILITY -> OnDemandKind2027.MOBILITY
            SessionKind.CALISTHENICS -> OnDemandKind2027.CALISTHENICS
            SessionKind.WALK -> OnDemandKind2027.WALK
            SessionKind.BIKE -> OnDemandKind2027.BIKE
            SessionKind.SWIM -> OnDemandKind2027.SWIM
            SessionKind.HYROX -> OnDemandKind2027.HYROX
            SessionKind.RUCK -> OnDemandKind2027.RUCK
            SessionKind.CLIMB -> OnDemandKind2027.CLIMB
        },
        minutes = request.minutes,
        runKind = request.runKind?.let {
            when (it) {
                RunSessionsOnDemand.Kind.EASY -> OnDemandRunKind2027.EASY
                RunSessionsOnDemand.Kind.TEMPO -> OnDemandRunKind2027.TEMPO
                RunSessionsOnDemand.Kind.THRESHOLD -> OnDemandRunKind2027.THRESHOLD
                RunSessionsOnDemand.Kind.SHORT_INTERVALS -> OnDemandRunKind2027.SHORT_INTERVALS
                RunSessionsOnDemand.Kind.LONG_INTERVALS -> OnDemandRunKind2027.LONG_INTERVALS
                RunSessionsOnDemand.Kind.VMA -> OnDemandRunKind2027.VMA
                RunSessionsOnDemand.Kind.LONG_RUN -> OnDemandRunKind2027.LONG_RUN
            }
        },
        multisportKind = request.multisportKind?.let {
            when (it) {
                MultisportOnDemand.MultisportSessionKind.ENDURANCE -> OnDemandMultisportKind2027.ENDURANCE
                MultisportOnDemand.MultisportSessionKind.INTERVALS -> OnDemandMultisportKind2027.INTERVALS
                MultisportOnDemand.MultisportSessionKind.HILLY_WALK -> OnDemandMultisportKind2027.HILLY_WALK
            }
        },
        focus = request.focus?.let {
            when (it.name) {
                "FULL_BODY" -> OnDemandFocus2027.FULL_BODY
                "UPPER_BODY" -> OnDemandFocus2027.UPPER_BODY
                "LOWER_BODY" -> OnDemandFocus2027.LOWER_BODY
                "PUSH" -> OnDemandFocus2027.PUSH
                "PULL" -> OnDemandFocus2027.PULL
                "GENERAL_STRENGTH" -> OnDemandFocus2027.GENERAL_STRENGTH
                else -> null
            }
        },
    )
}
