package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.Input
import com.programmesport.LoadKind
import com.programmesport.NextSportSession
import com.programmesport.Pack
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SessionKind
import com.programmesport.SessionFocus
import com.programmesport.TestResult
import java.time.ZoneId

/**
 * #300 — lot B : le raccord de « Ma séance suivante, réellement adaptée ».
 *
 * Ce fichier fait le GATHERING des faits canoniques et la mise en forme ; il ne calcule
 * aucune décision sportive :
 * - la **proposition** vient de [NextSportSession] (moteur sportif), qui réutilise
 *   [com.programmesport.SessionOnDemand] sans second solveur ;
 * - le **contenu** de la séance vient de [PlanPreviews] — le même aperçu que la séance prévue
 *   et la séance vivante, donc les mêmes mots, les mêmes charges et les mêmes allures ;
 * - le **réalisé** vient de [TrainingReports] — le même bilan que le tableau « Le détail »,
 *   donc les mêmes statuts (validée, partielle, reportée, sautée, interrompue) ;
 * - les **doses** viennent de [Prescriptions] et [LiveSessions] — les mêmes mots que partout.
 *
 * Aucun écrit : lire et proposer ne touchent jamais le journal.
 */
object NextSportSessionBinding {

    /** Une durée que la personne peut demander, et ce qu'elle produit. */
    data class Choice(
        val minutes: Int,
        /** La séance existe pour cette durée. */
        val available: Boolean,
        /** La durée AFFICHÉE (contenu réel) ; `null` quand la durée est refusée. */
        val estimatedMinutes: Int?,
        /** Pourquoi cette durée ne tient pas ; `null` quand elle tient. */
        val reasonFr: String?,
    )

    /** Ce que la suite change par rapport à ce qui a été fait, dit en clair. */
    data class ChangeView(
        val exerciseFr: String,
        val beforeFr: String,
        val afterFr: String,
        val whyFr: String?,
    )

    /**
     * Ce qu'UNE durée demandée produit : la proposition du moteur, son contenu réel, et ce qui
     * change par rapport au réalisé.
     *
     * Les trois durées sont calculées ensemble, à partir des mêmes faits : la personne peut
     * changer de durée sans que rien ne soit recalculé ni réécrit.
     */
    data class Variant(
        val minutes: Int,
        /** La durée tient (le moteur a proposé une séance). */
        val available: Boolean,
        /** La durée AFFICHÉE (contenu réel) ; `null` quand la durée est refusée. */
        val estimatedMinutes: Int?,
        /** Pourquoi cette durée ne tient pas ; `null` quand elle tient. */
        val reasonFr: String?,
        /** La proposition du moteur pour cette durée ; `null` si elle est refusée. */
        val proposal: NextSportSession.Proposal?,
        /** L'aperçu COMPLET de la séance proposée (contenu réel, bloc par bloc). */
        val preview: PlanPreviewScene?,
        /** Ce que la suite change par rapport au réalisé ; vide = rien ne change. */
        val changes: List<ChangeView>,
        val reasons: List<String>,
        val notices: List<String>,
        /** L'écart EXPLIQUÉ par le moteur ; `null` quand la durée demandée est tenue. */
        val gapFr: String?,
    )

    /**
     * La scène « Ma prochaine séance ».
     *
     * @param requestedMinutes la durée explicitement retenue.
     * @param variants ce que produit CHAQUE durée demandable.
     * @param observedMinutes la durée OBSERVÉE de la dernière séance ; `null` quand elle n'est pas prouvée.
     */
    data class Scene(
        val requestedMinutes: Int,
        val variants: List<Variant>,
        /** La durée d'effort MESURÉE de la dernière séance ; `null` quand elle n'est pas prouvée. */
        val observedMinutes: Int?,
        /** « 12 séries sur 15 · 2 charges saisies » — le réalisé, en une ligne. */
        val doneSummaryFr: String?,
    ) {
        /** Les durées demandables, avec ce que chacune produit. */
        val choices: List<Choice>
            get() = variants.map { Choice(it.minutes, it.available, it.estimatedMinutes, it.reasonFr) }

        /** La variante de la durée demandée. */
        val selected: Variant
            get() = variants.firstOrNull { it.minutes == requestedMinutes } ?: variants.first()

        val proposal: NextSportSession.Proposal? get() = selected.proposal
        val preview: PlanPreviewScene? get() = selected.preview
        val changes: List<ChangeView> get() = selected.changes
        val reasons: List<String> get() = selected.reasons
        val notices: List<String> get() = selected.notices
        val gapFr: String? get() = selected.gapFr
    }

    /**
     * La scène de la prochaine séance, pour une durée demandée.
     *
     * @param pack le catalogue réel.
     * @param input les faits connus (journal, objectifs, douleurs, matériel, réglages).
     * @param now l'instant de la lecture.
     * @param session la séance qui vient d'être faite ; `null` = journal vide.
     * @param requestedMinutes la durée exacte demandée, ajoutée aux durées standard ; le moteur refuse
     *   une durée hors de son contrat plutôt que de l’arrondir silencieusement.
     * @param focus le type de travail transmis au solveur sportif existant.
     * @param requiredExercise l’exercice qui doit réellement figurer dans le travail, hors préparation.
     */
    fun of(
        pack: Pack,
        input: Input,
        now: Long,
        session: Session?,
        requestedMinutes: Int,
        tests: List<TestResult> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
        exercises: Map<String, Exercise> = pack.exercises.associateBy { it.id },
        focus: SessionFocus? = null,
        requiredExercise: String? = null,
    ): Scene {
        val kind = NextSportSession.kindOf(session)
        val observed = session?.let { NextSportSession.observedMinutes(it) }
        val minutes = requestedMinutes
        val choices = (NextSportSession.STANDARD_MINUTES + requestedMinutes).distinct().sorted()
        val proposals = choices.associateWith { m ->
            val proposal=NextSportSession.propose(pack, input, now, m, kind, tests, observed,focus=focus)
            proposal.copy(plan=proposal.plan?.let { NextSportSessionStart.identify(it,kind,m,now) })
        }

        // Les variantes sont calculées ENSEMBLE, à partir des mêmes faits : changer de durée
        // ne recalcule rien et n'écrit rien.
        val variants = choices.map { m ->
            val p = proposals.getValue(m)
            val requirementRefusal = when {
                focus != null && kind.sport != "strength" -> "Ce type de travail ne peut pas être ciblé dans cette discipline."
                requiredExercise != null && exercises[requiredExercise] == null -> "L’exercice demandé n’est plus dans le catalogue courant."
                requiredExercise != null && p.plan != null && !NextSportSessionStart.containsRequestedWork(p.plan!!, requiredExercise) ->
                    "La proposition ne contient pas le travail demandé sur ${exercises[requiredExercise]?.fr ?: requiredExercise}. Choisis une autre préparation ou un autre exercice."
                else -> null
            }
            val plan = p.plan?.takeIf { requirementRefusal == null }
            val preview = plan?.let { PlanPreviews.of(it, exercises, zone) }
            val changes = plan?.let { pl ->
                session?.let { last -> NextSportSession.changes(last, pl) }
            }.orEmpty().map { c ->
                ChangeView(
                    exerciseFr = exercises[c.exerciseId]?.fr ?: c.exerciseId,
                    beforeFr = doseFr(c.before),
                    afterFr = doseFr(c.after),
                    whyFr = c.engineReasonFr,
                )
            }
            Variant(
                minutes = m,
                available = p.accepted && requirementRefusal == null,
                estimatedMinutes = p.displayMinutes.takeIf { requirementRefusal == null },
                reasonFr = requirementRefusal ?: p.blockers.firstOrNull(),
                proposal = p.takeIf { requirementRefusal == null },
                preview = preview,
                changes = changes,
                reasons = p.reasons,
                notices = p.notices,
                gapFr = p.gapFr,
            )
        }

        return Scene(
            requestedMinutes = minutes,
            variants = variants,
            observedMinutes = observed,
            doneSummaryFr = session?.let { doneSummary(it) },
        )
    }

    /** La dose d'un côté, en clair : séries, quantité, charge, réserve et effort s'ils sont connus. */
    private fun doseFr(dose: NextSportSession.Dose): String {
        val quantity = listOfNotNull(
            dose.reps?.let { "$it répétitions" },
            dose.seconds?.let { com.programmesport.HumanDuration.seconds(it.toLong(), com.programmesport.HumanDuration.Precision.SECONDS) },
            dose.distanceM?.let { "${com.programmesport.number(it)} m" },
        ).joinToString(" · ").ifEmpty { "quantité non précisée" }
        val load = Prescriptions.loadFr(dose.load)
        val margin = listOfNotNull(
            dose.rir?.let { "RIR $it" },
            dose.rpe?.let { "RPE ${com.programmesport.number(it)}" },
        ).joinToString(" · ")
        return listOfNotNull(
            "${dose.sets} × $quantity",
            load,
            margin.takeIf { it.isNotEmpty() },
        ).joinToString(" · ")
    }

    /**
     * Le réalisé de la dernière séance, en une ligne : ce qui a été fait, et ce qui ne l'a
     * pas été. Les statuts restent distincts (validée, partielle, reportée, sautée, interrompue).
     */
    private fun doneSummary(session: Session): String {
        val planned = session.plan.steps.filter { it.id !in session.retired }.sumOf { it.sets }
        val done = session.actual.size
        val parts = mutableListOf("$done série${if (done > 1) "s" else ""} faite${if (done > 1) "s" else ""} sur $planned")
        val loaded = session.actual.count { it.load.kg != null }
        val body = session.actual.count { it.load.kg == null && it.load.kind == LoadKind.BODYWEIGHT }
        if (loaded > 0) parts += "$loaded série${if (loaded > 1) "s" else ""} avec une charge saisie"
        if (body > 0) parts += "$body au poids du corps"
        val missingEffort = session.actual.count { it.rpe == null }
        if (done > 0 && missingEffort == done) parts += "effort ressenti non noté"
        else if (missingEffort > 0) parts += "effort ressenti non noté pour $missingEffort série${if (missingEffort > 1) "s" else ""}"
        return parts.joinToString(" · ")
    }
}
