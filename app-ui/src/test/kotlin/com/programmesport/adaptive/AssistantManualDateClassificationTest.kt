package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class AssistantManualDateClassificationTest {
    @Test fun assistantSettingsLabelOpensOnlyItsManualScreen() {
        for(text in listOf("Active l’IA locale", "Désactive l’accès Santé de l’Assistant", "Ouvre Assistant/IA", "Ouvre Assistant / IA")) {
            val destination=AssistantManualHandoffs.resolve(text)?.intent as? AssistantExecutableIntent.Destination
            assertEquals(text,"assistant-settings",destination?.navigation?.kind)
        }
        assertNull(AssistantManualHandoffs.resolve("Ouvre l’assistant mot de passe Assistant/IA")?.intent)
    }
    @Test fun aQuestionAboutEncryptionDoesNotBecomeAManualExportRequest() {
        assertNull(AssistantManualHandoffs.resolve("Pourquoi une sauvegarde est-elle chiffrée ?"))
        assertNotNull(AssistantManualHandoffs.resolve("Pourquoi une sauvegarde avec mot de passe SYNTHETIC-SECRET ?"))
        assertNotNull(AssistantManualHandoffs.resolve("Explique cette sauvegarde /private/export.psbackup"))
        assertNotNull(AssistantManualHandoffs.resolve("Comment sauvegarder mes données ?"))
    }
    @Test fun aDeclaredCivilDateInASportRequestIsNotAPrivatePath() {
        for(text in listOf(
            "Prévois du repos aujourd’hui puis déplace cette séance au 16/11/2026 à 18 h",
            "Prévois du repos aujourd’hui et déplace cette séance au 16/11/2026 à 18 h",
            "Déplace cette séance le 29/02/2028 à 18 h",
            "Prolonge cette ambition au 18/12/2026",
            "Prolonge mon objectif Distance régulière au 16/11/2026 puis modifie ma cible Distance régulière à 12 km",
            "Déplace cette séance au 1/2/2027 à 18 h")) {
            assertNull(text,AssistantManualHandoffs.resolve(text))
            if(!text.contains("12 km"))assertFalse(text,AssistantManualHandoffs.sensitive(text))
        }
    }
    @Test fun numericPathsInvalidDatesAndCredentialsRemainPrivate() {
        for(text in listOf(
            "Ouvre 16/11/2026", "Ouvre le 16/11/2026", "Copie le 16/11/2026", "Copie vers 16/11/2026", "Ouvre le fichier 16/11/2026",
            "Ouvre le dossier au 16/11/2026", "Ouvre le 16/11/2026/archive.json",
            "Déplace cette séance au 16/11/2026?download=1", "Déplace cette séance au 16/11/2026#private",
            "Déplace cette séance au 16/11/2026\\private", "Ouvre le /16/11/2026", "Ouvre le ./16/11/2026", "Ouvre le file://16/11/2026",
            "Déplace cette séance au 31/02/2027", "Déplace cette séance au 29/02/2027",
            "Déplace cette séance au 16/11/2026 mot de passe SYNTHETIC-SECRET",
            "Déplace cette séance au 16/11/2026 puis exporte dans /private/archive.psbackup")) {
            assertTrue(text,AssistantManualHandoffs.sensitive(text))
            assertNotNull(text,AssistantManualHandoffs.resolve(text))
        }
    }
}
