package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Formulations VARIÉES par scénario, écrites pour changer le vocabulaire, l'ordre et le registre
 * — jamais la seule phrase de la recette. Un détecteur qui ne passe que la phrase prescrite est
 * un cas particulier déguisé, ce que la directive du cycle 0.42 interdit.
 *
 * Chaque liste négative contient des phrases VOISINES (mêmes mots, autre intention) : c'est là
 * qu'un détecteur trop large se trahit.
 */
class AssistantSignalsTest {

    private fun all(phrases: List<String>, detector: (String) -> Boolean, expected: Boolean) {
        val wrong = phrases.filter { detector(it) != expected }
        assertTrue("${if (expected) "non reconnues" else "reconnues à tort"} : $wrong", wrong.isEmpty())
    }

    @Test
    fun `demander un plan sous des formes variees`() = all(listOf(
        "Alors prépare-moi un plan.",
        "Prépare-moi un plan pour y arriver.",
        "Ok du coup tu me fais un programme ?",
        "Tu peux me construire un plan d'entraînement ?",
        "J'aimerais un programme pour ce 10 km.",
        "Donne-moi un plan.",
        "Comment je peux y arriver ?",
        "Comment m'entraîner pour ça ?",
        "Il me faut une préparation pour cet objectif.",
        "Quel plan tu me proposes ?",
        "Et le plan ?",
        "Un programme ?",
        "Vas-y, fais-moi la préparation.",
        "Tu me prépares quelque chose pour atteindre ce chrono ?",
        "Quel entraînement pour y arriver ?",
        "Bon, on fait un plan alors ?",
        "Je voudrais un planning sur plusieurs semaines.",
        "Que dois-je faire pour passer sous les 35 minutes ?",
    ), AssistantSignals::asksForPlan, true)

    @Test
    fun `ce qui n est pas une demande de plan`() = all(listOf(
        "Bonjour, comment vas-tu ?",
        "Combien de temps pour 15 km à 4:33/km ?",
        "J'ai mal à la hanche gauche.",
        "Ouvre mon programme.",
        "Mon programme est trop dur.",
        "Le plan d'hier était très bien.",
        "Merci beaucoup !",
        "J'ai couru 8 km hier en 45 minutes.",
    ), AssistantSignals::asksForPlan, false)

    @Test
    fun `demander la seance du jour sous des formes variees`() = all(listOf(
        "Qu'est-ce que tu me conseilles aujourd'hui ?",
        "Je fais quoi ce soir ?",
        "Tu me conseilles quoi pour aujourd'hui ?",
        "C'est quoi ma séance du jour ?",
        "Je m'entraîne comment aujourd'hui ?",
        "Qu'est-ce qui est prévu ce matin ?",
        "Une idée de séance pour ce soir ?",
        "Que dois-je faire aujourd'hui ?",
        "J'ai quoi au programme ?",
        "Qu'est-ce que tu me proposes pour ce midi ?",
        "Quelle séance je fais maintenant ?",
        "On fait quoi aujourd'hui coach ?",
    ), AssistantSignals::asksForToday, true)

    @Test
    fun `ce qui n est pas une demande de seance du jour`() = all(listOf(
        "Aujourd'hui j'ai couru 8 km.",
        "Bonjour !",
        "Combien de temps pour 15 km à 4:33/km ?",
        "Je vise 10 km en 35 minutes.",
        "Hier soir j'ai très mal dormi.",
    ), AssistantSignals::asksForToday, false)

    @Test
    fun `demander une adaptation sous des formes variees`() = all(listOf(
        "Adapte ma séance.",
        "Adapte ma séance, je suis crevé.",
        "Tu peux alléger un peu ?",
        "Fais-moi quelque chose de plus léger.",
        "C'est trop dur pour moi aujourd'hui.",
        "Tu peux modifier l'entraînement ?",
        "Remplace le fractionné par autre chose.",
        "Raccourcis la séance, j'ai 30 minutes.",
        "On peut y aller mollo aujourd'hui ?",
        "Ajuste le programme à ma douleur.",
    ), AssistantSignals::asksToAdapt, true)

    @Test
    fun `ce qui n est pas une demande d adaptation`() = all(listOf(
        "Bonjour, comment vas-tu ?",
        "Prépare-moi un plan.",
        "Qu'est-ce que tu me conseilles aujourd'hui ?",
        "Je vise 10 km en 35 minutes.",
    ), AssistantSignals::asksToAdapt, false)

    @Test
    fun `accepter brievement une proposition`() {
        all(listOf("Oui", "Oui vas-y", "Ok", "D'accord, fais-le", "Vas-y !", "Ok merci", "Oui s'il te plaît",
            "C'est parti", "Parfait", "Bonne idée !", "Yes"), AssistantSignals::confirms, true)
        all(listOf("Oui mais plus léger", "Ok, et pour demain ?", "Oui j'ai mal au genou", "Bonjour",
            "D'accord, combien de temps pour 10 km à 5:00/km ?"), AssistantSignals::confirms, false)
    }

    @Test
    fun `refuser brievement une proposition`() {
        all(listOf("Non merci", "Pas maintenant", "Laisse tomber", "Non", "Plus tard", "Non, pas aujourd'hui"),
            AssistantSignals::declines, true)
        all(listOf("Non, je voulais dire 10 km", "Nan mais j'ai mal au dos", "Oui"), AssistantSignals::declines, false)
    }

    @Test
    fun `fatigue declaree`() {
        all(listOf("Je suis crevé", "J'ai mal dormi", "Un peu fatigué aujourd'hui", "Pas la forme", "Je suis lessivée",
            "J'ai des courbatures partout"), AssistantSignals::declaresFatigue, true)
        all(listOf("Je suis en forme", "Bonjour", "Prépare-moi un plan"), AssistantSignals::declaresFatigue, false)
    }

    @Test
    fun `temps disponible`() {
        assertEquals(30, AssistantSignals.availableMinutes("J'ai 30 minutes ce soir"))
        assertEquals(20, AssistantSignals.availableMinutes("Seulement 20 min devant moi"))
        assertEquals(45, AssistantSignals.availableMinutes("Pas plus de 45 min stp"))
        assertEquals(30, AssistantSignals.availableMinutes("J'ai une demi-heure"))
        assertNull("une durée de contenu n'est pas une limite", AssistantSignals.availableMinutes("40 minutes de footing"))
        assertNull("un chrono visé n'est pas un temps disponible", AssistantSignals.availableMinutes("Je vise 10 km en 35 minutes"))
    }

    @Test
    fun `un remerciement bref`() {
        assertTrue(AssistantSignals.thanks("Merci, c'est super clair !"))
        assertFalse(AssistantSignals.thanks("Merci de me préparer un plan pour mon 10 km la semaine prochaine s'il te plaît"))
    }

    @Test
    fun `demain n est pas aujourd hui`() {
        assertTrue(AssistantSignals.asksForToday("Et pour demain, je fais quoi ?"))
        assertEquals(1, AssistantSignals.dayOffset("Et pour demain, je fais quoi ?"))
        assertEquals(1, AssistantSignals.dayOffset("Tu me conseilles quoi demain matin ?"))
        assertEquals(2, AssistantSignals.dayOffset("Et après-demain ?"))
        assertEquals(0, AssistantSignals.dayOffset("Je fais quoi ce soir ?"))
    }
    @Test
    fun `question sur l acces aux donnees est reconnue sans devenir une demande de plan`() {
        all(listOf(
            "As-tu accès à mes données ?",
            "Est-ce que tu peux voir mes données Samsung Health ?",
            "À quelles données as-tu accès ?",
            "Tu vois mon historique dans l'application ?",
        ), AssistantSignals::asksDataAccess, true)
        all(listOf(
            "Analyse mes données de course.",
            "Prépare-moi un programme.",
            "Pourquoi la VMA est importante ?",
        ), AssistantSignals::asksDataAccess, false)
    }

}
