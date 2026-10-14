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
                SwitchStep.PROPOSAL -> Unit
            }
        },
        onBack = { SessionSwitch.back(sports, choice)?.let(::set) ?: onClose() },
        onStart = onStart, onDetail = {}, onKeep = onKeep)
}
