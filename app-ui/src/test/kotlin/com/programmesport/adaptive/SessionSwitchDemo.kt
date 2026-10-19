package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.experience.training.*

/*
 * Banc de « Changer ma séance » : catalogue et proposition de DÉMONSTRATION (les vrais choix et la vraie séance
 * viennent du moteur, via l'hôte). Sert aux parcours Robolectric et aux captures ; jamais au produit.
 */
object SessionSwitchDemo {
    val sports = listOf(
        SwitchSport(SwitchOption("strength", "Musculation", "Force et hypertrophie"), listOf(
            SwitchOption("full", "Full Body", "Tout le corps en une séance"),
            SwitchOption("upper", "Haut du corps", "Poussée et tirage"),
            SwitchOption("lower", "Bas du corps", unavailableFr = "Indisponible : douleur au genou ouverte dans le journal"),
        ), listOf(20, 30, 45, 60)),
        SwitchSport(SwitchOption("run", "Course à pied", "Endurance"), listOf(SwitchOption("easy", "Footing facile")), listOf(30, 45, 60, 75)),
        SwitchSport(SwitchOption("mobility", "Mobilité", "Souplesse et contrôle"), listOf(SwitchOption("mob", "Mobilité et contrôle")), listOf(15)),
        SwitchSport(SwitchOption("swim", "Natation", unavailableFr = "Aucun lieu de baignade connu"), emptyList(), emptyList()),
    )
    val ready = SwitchProposal.Ready("Full Body — force (démonstration)", 44, "modérée", listOf("Échauffement", "Force", "Retour au calme"),
        listOf("Squat barre · 4\u00A0×\u00A06", "Développé couché · 4\u00A0×\u00A06", "Tractions · 3\u00A0×\u00A0max"), "Proposée par le moteur à partir de vos choix.")
}

/** Hôte du banc : garde les réponses comme le ferait l'hôte réel ; la proposition est fournie de l'extérieur. */
@Composable
internal fun SessionSwitchDemoHost(
    initial: SwitchChoice = SwitchChoice(),
    proposal: SwitchProposal? = null,
    onClose: () -> Unit = {},
    onStart: () -> Unit = {},
    onKeep: () -> Unit = {},
    onChoice: (SwitchChoice) -> Unit = {},
) {
    val sports = SessionSwitchDemo.sports
    var choice by remember { mutableStateOf(SessionSwitch.settle(sports, initial)) }
    fun set(c: SwitchChoice) { choice = c; onChoice(c) }
    val scene = SessionSwitch.scene(sports, choice, proposal, "Haut du corps — force")
    SessionSwitch2027(scene,
        onTile = { id ->
            when (scene.step) {
                SwitchStep.SPORT -> set(SessionSwitch.pickSport(sports, id))
                SwitchStep.TYPE -> set(SessionSwitch.pickType(sports, choice, id))
                SwitchStep.DURATION -> set(SessionSwitch.pickMinutes(choice, id.toInt()))
                else -> Unit
            }
        },
        onBack = { SessionSwitch.back(sports, choice)?.let(::set) ?: onClose() },
        onStart = onStart, onDetail = {}, onKeep = onKeep)
}

/**
 * Catalogue de DÉMONSTRATION du parcours étendu (CV-SEANCE-3, 4, 7, 8) : pratiques, confirmation ponctuelle, matériel,
 * refus prévisibles écrits par `OnDemandWords.refusal`. Les vrais choix et refus viennent des moteurs, via l'hôte.
 */
object SessionSwitchExtendedDemo {
    private fun refused(cause: OnDemandRefusal2027, ctx: RefusalContext2027 = RefusalContext2027()) =
        OnDemandWords.refusal(listOf(Refusal2027(cause, engineText = "texte du moteur (démonstration)")), ctx)

    val sports = listOf(
        SwitchSport(SwitchOption("strength", "Musculation"), emptyList(), listOf(20, 30, 45, 60, 90),
            practices = listOf(
                SwitchPractice(SwitchOption("strength", "Musculation"), listOf(SwitchOption("full", "Full Body"), SwitchOption("upper", "Haut du corps"))),
                SwitchPractice(SwitchOption("calisthenics", "Calisthenics"), listOf(SwitchOption("full", "Full Body"))),
            ),
            equipment = SwitchEquipment(emptyList(), listOf(SwitchOption("dumbbells", "Paire d'haltères"), SwitchOption("kettlebell", "Kettlebell"))),
            otherMinutes = 15..120),
        SwitchSport(SwitchOption("run", "Course"), listOf(
            SwitchOption("easy", "Course facile"),
            SwitchOption("vma", "VMA", refusal = refused(OnDemandRefusal2027.RUN_TEST_MISSING)),
            SwitchOption("long", "Sortie longue", OnDemandWords.LONG_RUN_CHIP_FR,
                refusal = refused(OnDemandRefusal2027.LONG_RUN_BASE_MISSING, RefusalContext2027(longestConfirmedRunMinutes = 32))),
        ), listOf(30, 45, 60)),
        SwitchSport(SwitchOption("swim", "Natation"), listOf(SwitchOption("endurance", "Endurance")), listOf(30, 45),
            confirmation = SwitchConfirmation(OnDemandConfirmation2027.SUPERVISED_POOL, "Je nage aujourd'hui dans une piscine surveillée",
                "Cochez la piscine surveillée pour voir la séance.")),
        SwitchSport(SwitchOption("hyrox", "HYROX", refusal = refused(OnDemandRefusal2027.HYROX_NO_GOAL)), listOf(SwitchOption("goal", "Séance de l'objectif")), listOf(45)),
    )

    val ready = SwitchProposal.Ready("Musculation · haut du corps (démonstration)", 44, null, listOf("Échauffement", "Force", "Retour au calme"),
        listOf("Développé couché aux haltères · 4 × 8 · Charge à choisir sur place (Paire d'haltères)", "Rowing haltère · 3 × 10", "Pompes · 3 × 12"),
        know = OnDemandLines2027(OnDemandWords.KNOW_TITLE_FR, listOf(
            "Plus courte que vos 45 min : la séance s'arrête à ce que votre historique justifie.",
            "Matériel confirmé pour cette séance seulement : paire d'haltères ; votre matériel enregistré ne change pas."), emptyList(), emptyList()))
}

/** Hôte du parcours étendu : garde les réponses et la case de confirmation, comme l'hôte réel. */
@Composable
internal fun SessionSwitchExtendedDemoHost(
    proposal: SwitchProposal? = null,
    planned: String? = "Haut du corps",
    onClose: () -> Unit = {},
    onStart: () -> Unit = {},
    onKeep: () -> Unit = {},
    onAction: (RefusalAction2027) -> Unit = {},
    onChoice: (SwitchChoice) -> Unit = {},
) {
    val sports = SessionSwitchExtendedDemo.sports
    var choice by remember { mutableStateOf(SwitchChoice()) }
    var checked by remember { mutableStateOf(false) }
    fun go(i: SwitchIntent) {
        val next = SessionSwitch.on(sports, choice, i, checked)
        if (next == null) onClose() else { choice = next; onChoice(next) }
    }
    val scene = SessionSwitch.scene(sports, choice, proposal, planned, checked)
    SessionSwitch2027(scene, onTile = { go(SwitchIntent.Tile(it)) }, onBack = { go(SwitchIntent.Back) }, onStart = onStart, onDetail = {},
        onKeep = onKeep, onConfirm = { checked = it }, onContinue = { go(SwitchIntent.Continue) }, onToggleOnSite = { go(SwitchIntent.ToggleOnSite(it)) },
        onOtherMinutes = { go(SwitchIntent.OtherMinutes(it)) }, onRefusalAction = onAction)
}

