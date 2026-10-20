package com.programmesport.experience.programs

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Copie des faits canoniques : aucune sélection de performance ni lecture de phrase moteur. */
object BatteryJournalBinding {
    fun model(b: AssessmentBattery) = Battery2027(b.id, b.name, b.items.map {
        BatteryItem2027(it.id, it.protocolId, it.order, it.restMinutesBefore, it.target?.let(::target))
    }, Battery2027.Status.valueOf(b.status.name), b.createdAt, b.personalTargets.mapValues { target(it.value) })

    fun canonical(b: Battery2027) = AssessmentBattery(b.id, b.name, b.items.map {
        BatteryItem(it.id, it.protocolId, it.order, it.restMinutesBefore, it.target?.let(::target))
    }, AssessmentBattery.Status.valueOf(b.status.name), b.createdAt, b.personalTargets.mapValues { target(it.value) })

    private fun target(t: BatteryTarget) = BatteryTarget2027(t.protocolId, t.value, t.lowerIsBetter)
    private fun target(t: BatteryTarget2027) = BatteryTarget(t.protocolId, t.value, t.lowerIsBetter)

    fun read(pack: Pack, snapshot: SportJournalSnapshot, id: String, now: Long, resumedAt: Long? = snapshot.batteryResumedAt[id]): BatteryInput2027? {
        val zone = runCatching { ZoneId.of(snapshot.input.settings.timeZoneId ?: ZoneId.systemDefault().id) }.getOrDefault(ZoneId.systemDefault())
        val report = AssessmentBatteryEngine.explain(pack, snapshot, id, now, zone.id) ?: return null
        val results = snapshot.resultsFor(id).associateBy { it.itemId }
        return BatteryInput2027(BatteryReport2027(model(report.battery), report.stages.map { s ->
            BatteryStage2027(s.item.id, s.protocol, s.briefing, s.preparation, s.blockers, s.restMinutesBefore,
                s.causes.map { blocker(it, s.protocol, zone, pack.tests) })
        }, report.reviews.map { r ->
            BatteryReview2027(r.item.id, r.protocolId, r.result, r.missing, r.targetDelta,
                attemptedAt = results[r.item.id]?.attemptedAt,
                resultDeleted = r.standing == TrialStanding.DELETED,
                corrections = r.corrections,
                previous = r.comparablePrevious.result.takeUnless { r.direction == ComparisonDirection.UNKNOWN },
                invalidated = r.standing == TrialStanding.INVALIDATED,
                completedAt = results[r.item.id]?.let { BatterySequence.completedAt(it, snapshot.benchmarks) })
        }), pack.tests, snapshot.input.settings.easyPace, snapshot.input.live, now, zone, resumedAt)
    }

    fun blocker(c: BatteryCause, protocol: TestProtocol, zone: ZoneId, protocols: List<TestProtocol>): BatteryBlocker {
        val f = c.facts
        fun open(kind: BatteryBlock, text: String, label: String, place: BatteryPlace) =
            BatteryBlocker(kind, text, label, BatteryIntent.Open(place))
        return when (c.code) {
            BatteryCauseCode.SESSION_OPEN -> open(BatteryBlock.LIVE, "Une séance ou un test est en cours : terminez-le d'abord.", "Reprendre la séance", BatteryPlace.CURRENT_SESSION)
            BatteryCauseCode.DISCIPLINE_PAUSED -> open(BatteryBlock.SPORT_PAUSED, "Cette discipline est en pause dans vos réglages.", "Ouvrir les réglages", BatteryPlace.SETTINGS)
            BatteryCauseCode.RUN_REFERENCE_MISSING -> open(BatteryBlock.RUN_REFERENCE,
                "Il faut d'abord une course facile récente, avec sa durée, sa distance et votre effort notés." +
                    (f.minimumDistanceM?.let { " Distance minimale : ${number(it)} m." } ?: ""), "Voir les séances de course", BatteryPlace.RUN_SESSIONS)
            BatteryCauseCode.EASY_PACE_MISSING -> open(BatteryBlock.EASY_PACE, "Indiquez votre allure facile actuelle : l'échauffement couru en dépend.", "Renseigner mon allure", BatteryPlace.EASY_PACE)
            BatteryCauseCode.EASY_MARKER_MISSING, BatteryCauseCode.SPECIFIC_REFERENCE_MISSING ->
                if (protocol.id == "pullup_max") BatteryBlocker(BatteryBlock.EASY_MARKER,
                    "Il faut d'abord un repère facile de moins de 7 jours : deux séries faciles, sans aller à l'échec.",
                    "Faire ma première prise de repères", BatteryIntent.FirstMarkers(protocol.id))
                else BatteryBlocker(BatteryBlock.EASY_MARKER, "Il faut d'abord un repère facile récent sur ce mouvement, avec deux séries complètes et une technique confirmée.")
            BatteryCauseCode.ACTIVE_PAIN -> BatteryBlocker(BatteryBlock.PAIN, "Douleur déclarée${f.painZone?.let { " ($it)" }.orEmpty()} : cette épreuve attend qu'elle soit levée.")
            BatteryCauseCode.ACTIVE_RESTRICTION -> BatteryBlocker(BatteryBlock.RESTRICTION, "Restriction en cours : cette épreuve attend.")
            BatteryCauseCode.RED_FLAG -> BatteryBlocker(BatteryBlock.RED_FLAG, "Signal d'alerte déclaré : aucune épreuve d'effort n'est proposée. Consultez un professionnel de santé.")
            BatteryCauseCode.EQUIPMENT_UNCONFIRMED -> open(BatteryBlock.EQUIPMENT, "Le matériel de cette épreuve n'est pas confirmé.", "Voir le matériel", BatteryPlace.EQUIPMENT)
            BatteryCauseCode.FAMILY_SPACING -> BatteryBlocker(BatteryBlock.SPACING,
                "Un test de la même famille a été fait récemment : " + (f.eligibleAt?.let {
                    "celui-ci est possible à partir du ${DateTimeFormatter.ofPattern("d MMMM à HH:mm", Locale.FRANCE).format(Instant.ofEpochMilli(it).atZone(zone))}."
                } ?: "celui-ci attend.") + " Rien à rattraper.")
            BatteryCauseCode.QUALITY_RECOVERY -> BatteryBlocker(BatteryBlock.RECOVERY, "Un test récent sollicite les mêmes muscles : laissez-les récupérer.")
            BatteryCauseCode.FATIGUE_OR_SPACING -> BatteryBlocker(BatteryBlock.FATIGUE, "Récupération en cours : cette épreuve attend.")
            BatteryCauseCode.DEADLINE_FRESHNESS -> BatteryBlocker(BatteryBlock.DEADLINE, "Échéance proche : gardez de la fraîcheur pour votre objectif.")
            BatteryCauseCode.MAXIMALS_TOO_CLOSE -> BatteryBlocker(BatteryBlock.MAX_CHAIN,
                "Deux efforts maximaux : prévoyez du repos" +
                    (f.minimumRestMinutes?.let { " (${HumanDuration.seconds(it * 60.0)})" } ?: "") +
                    (protocols.firstOrNull { it.id == f.previousProtocolId }?.let { " après « ${it.name} »" } ?: "") + ", ou faites cette épreuve un autre jour.")
            BatteryCauseCode.NO_GUIDANCE, BatteryCauseCode.EXERCISE_SHEET_MISSING, BatteryCauseCode.TECHNICAL_SHEET_MISSING,
            BatteryCauseCode.UNKNOWN_PROTOCOL -> BatteryBlocker(BatteryBlock.NOT_GUIDED, "Cette épreuve n'a pas encore de déroulé guidé disponible.")
            BatteryCauseCode.VERIFICATION_FAILED -> BatteryBlocker(BatteryBlock.CHECK_FAILED, "Cette épreuve n'a pas pu être vérifiée. Réessayez plus tard.")
            BatteryCauseCode.UNKNOWN -> BatteryBlocker(BatteryBlock.UNKNOWN, "Le moteur indique : « ${c.engineText.trimEnd('.')} »")
        }
    }
}
