package com.programmesport.experience.programs

import com.programmesport.TestProtocol
import com.programmesport.TestResult
import java.time.ZoneId

/*
 * Batteries de tests (Sport 54) — ce que l'Experience lit. Décisions : docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md.
 *
 * Ces types reproduisent, champ pour champ, le modèle et la sortie du moteur portés par Codex sur
 * `codex/sport52-54-journal-20261018` (PR #105) : `domain-model/…/SportPlanningModel.kt` (`AssessmentBattery`,
 * `BatteryItem`, `BatteryTarget`), `BatteryResultLink.kt`, `engine-core/…/AssessmentBatteryEngine.kt` (`Stage`,
 * `ItemReview`, `Report`) et `SportJournalSnapshot` (`missingResultLinks`). Ils ne sont pas encore sur cette branche :
 * quand Codex raccorde Sport 54, l'adaptateur `SportJournalSnapshot` + `AssessmentBatteryEngine.build` →
 * [BatteryInput2027] est une copie de champs (voir [BatteryInput2027]). `TestProtocol` et `TestResult` sont ceux du
 * produit (identiques sur les deux branches).
 *
 * L'Experience ne recalcule jamais la batterie : elle nomme, ordonne et émet des intentions ([BatteryIntent]). Les phrases
 * du moteur (`briefing`, `preparation`, `summary`, `overall`, `evolutions`) sont recopiées pour le diagnostic mais ne
 * s'affichent pas : l'écran réécrit tout depuis les champs typés. Seuls les blocages inconnus de [BatteryBlocks] gardent
 * les mots du moteur (« Le moteur indique : « … » », ENGINES-FOR-EXPERIENCE §2.5).
 */

/**
 * Miroir de `AssessmentBattery` (état persisté `assessment_battery`).
 *
 * Adaptateur : `Battery2027(b.id, b.name, b.items.map(::toExperience), Battery2027.Status.valueOf(b.status.name),
 * b.createdAt, b.personalTargets.mapValues { toExperience(it.value) })`, et l'inverse à l'écriture
 * (`Repository.saveAssessmentBattery`). Lire le statut de `SportJournalSnapshot.batteries` : une batterie faite qui a perdu
 * un résultat y est déjà `PARTIAL`.
 */
data class Battery2027(
    val id: String,
    val name: String,
    /** Épreuves dans l'ordre choisi par la personne. */
    val items: List<BatteryItem2027>,
    val status: Status = Status.PLANNED,
    val createdAt: Long,
    /** Cibles personnelles par protocole (aucun barème institutionnel). */
    val personalTargets: Map<String, BatteryTarget2027> = emptyMap(),
) {
    /** `PLANNED` à faire ; `IN_PROGRESS` en cours ; `PARTIAL` interrompue ; `COMPLETED` faite ; `ABANDONED` arrêtée, sans retour. */
    enum class Status { PLANNED, IN_PROGRESS, COMPLETED, PARTIAL, ABANDONED }
}

/** Miroir de `BatteryItem` : `BatteryItem2027(i.id, i.protocolId, i.order, i.restMinutesBefore, i.target?.let(::toExperience))`. */
data class BatteryItem2027(
    val id: String,
    /** `TestProtocol.id` du pack, jamais affiché. */
    val protocolId: String,
    /** 1 = première. */
    val order: Int,
    /** Repos prévu AVANT cette épreuve, en minutes : une consigne, pas une preuve du repos fait. */
    val restMinutesBefore: Int = 0,
    val target: BatteryTarget2027? = null,
)

/** Miroir de `BatteryTarget` : valeur dans l'unité du résultat (Luc Léger : total de navettes). */
data class BatteryTarget2027(val protocolId: String, val value: Double, val lowerIsBetter: Boolean? = null)

/**
 * Miroir de `AssessmentBatteryEngine.Stage` : `BatteryStage2027(s.item.id, s.protocol, s.briefing, s.preparation,
 * s.blockers, s.restMinutesBefore)`. [briefing] et [preparation] ne s'affichent pas (voir l'en-tête) ; [blockers] passe
 * par [BatteryBlocks.read].
 */
data class BatteryStage2027(
    val itemId: String,
    val protocol: TestProtocol,
    val briefing: String,
    val preparation: List<String>,
    /** Vide = démarrable. */
    val blockers: List<String>,
    val restMinutesBefore: Int,
    val typedBlockers: List<BatteryBlocker> = emptyList(),
)

/**
 * Miroir de `AssessmentBatteryEngine.ItemReview`, complété de ce que le journal sait de la mesure.
 *
 * Adaptateur, champ à champ :
 * - `itemId = r.item.id`, `protocolId = r.protocolId`, `result = r.result`, `missing = r.missing`,
 *   `targetDelta = r.targetDelta`, `summary = r.summary` (diagnostic seulement) ;
 * - `attemptedAt` = `BatteryResultLink.attemptedAt` du lien de l'épreuve (`snapshot.links`) ;
 * - `resultDeleted` = un lien de l'épreuve figure dans `snapshot.missingResultLinks` (mesure supprimée du journal) ;
 * - `corrections` = `BenchmarkRun.corrections` de la tentative `r.result?.attempt` (raisons écrites par la personne) ;
 * - `previous` : le moteur ne l'expose pas en type (seulement dans `Report.evolutions`, une phrase). En attendant
 *   `ItemReview.previous` (relais CW-ENGINES-002), l'adaptateur applique la même sélection que
 *   `AssessmentBatteryEngine.build` : `tests.filter { it.protocol == r.protocolId && it.at <= r.result.at &&
 *   it.id != r.result.id && BenchmarkReducer.validResult(it) }.maxByOrNull { it.at }`.
 */
data class BatteryReview2027(
    val itemId: String,
    val protocolId: String,
    /** Mesure canonique (`TestResult`) ; `null` si l'épreuve n'est pas faite. */
    val result: TestResult?,
    /** Pas faite : ni échec, ni zéro. */
    val missing: Boolean,
    /** Écart à la cible : positif = mieux que la cible, négatif = en deçà ; `null` sans cible. */
    val targetDelta: Double?,
    val summary: String = "",
    val attemptedAt: Long? = null,
    val resultDeleted: Boolean = false,
    val corrections: List<String> = emptyList(),
    val previous: TestResult? = null,
    val invalidated: Boolean = false,
    val completedAt: Long? = null,
)

/** Miroir de `AssessmentBatteryEngine.Report` : `BatteryReport2027(toExperience(r.battery), r.stages…, r.reviews…, r.evolutions, r.overall)`. */
data class BatteryReport2027(
    val battery: Battery2027,
    /** Procédure, dans l'ordre ; une épreuve au protocole inconnu du pack n'y figure pas. */
    val stages: List<BatteryStage2027>,
    val reviews: List<BatteryReview2027>,
    /** Diagnostic seulement : l'écran compare depuis [BatteryReview2027.previous]. */
    val evolutions: List<String> = emptyList(),
    /** Diagnostic seulement. */
    val overall: String = "",
)

/**
 * Tout ce que la page d'une batterie lit. Adaptateur Codex (CW-PROGRAMS-003), sans calcul de plus que [BatteryReview2027] :
 * ```
 * val snapshot = repository.sportSnapshot(pack)
 * val battery = snapshot.batteries.single { it.id == id }
 * val report = AssessmentBatteryEngine.build(pack, snapshot.input, snapshot.tests, battery, snapshot.resultsFor(id), now)
 * BatteryInput2027(
 *     report = toExperience(report, snapshot),                    // voir BatteryReview2027
 *     protocols = pack.tests,
 *     easyPaceSecondsPerKm = snapshot.input.settings.easyPace,
 *     live = snapshot.input.live,
 *     now = now,
 *     zone = ZoneId.of(snapshot.input.settings.timeZoneId ?: ZoneId.systemDefault().id),
 *     resumedAt = instant de la dernière écriture PARTIAL → IN_PROGRESS de cette batterie dans le journal, sinon null,
 * )
 * ```
 */
data class BatteryInput2027(
    val report: BatteryReport2027,
    /** Protocoles du pack (`pack.tests`) : nom et mesure de chaque épreuve. */
    val protocols: List<TestProtocol>,
    /** Allure facile déclarée (`Settings.easyPace`, s/km) : la seule allure chiffrée d'un échauffement couru. */
    val easyPaceSecondsPerKm: Int?,
    /** Une séance ou un test est ouvert (`Input.live`). */
    val live: Boolean,
    val now: Long,
    val zone: ZoneId,
    /**
     * Fait du journal : la batterie interrompue a été reprise à cet instant (écriture `PARTIAL` → `IN_PROGRESS`, par
     * « Reprendre la batterie » ou par une épreuve notée). Seul ce fait distingue « Reprise » de « En cours ».
     */
    val resumedAt: Long? = null,
)
