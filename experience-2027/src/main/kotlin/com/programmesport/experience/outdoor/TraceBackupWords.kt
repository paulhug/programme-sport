package com.programmesport.experience.outdoor

import com.programmesport.outing.*

/** CV-JOURNAL-10/11 : uniquement des faits typés, jamais le texte d'une exception interne. */
object TraceBackupWords {
    const val EXPLANATION = "Les positions et horaires de cette seule trace sont écrits dans un fichier protégé par votre mot de passe. Une trace très longue peut dépasser la taille permise : rien n'est alors écrit et vous êtes prévenu."
    const val CHANGED = "La sortie a changé depuis l'ouverture de la confirmation : rien n'a été ajouté. Rouvrez « Ajouter au journal sportif »."
    const val ADD_FAILED = "Ajout non effectué : rien n'a été écrit dans le journal. Réessayez."

    fun restored(result: OutdoorTraceRestoreResult): String = when {
        !result.inserted -> "Cette trace est déjà sur cet appareil : rien n'a été ajouté."
        result.association == RestoredTraceAssociation.LINKED ->
            "Trace restaurée sur cet appareil et de nouveau reliée à son activité du journal sportif."
        result.association == RestoredTraceAssociation.REMOVED ->
            "Trace restaurée. Son activité avait été retirée du journal sportif ; elle n'y revient pas."
        else -> "Trace restaurée et chiffrée sur cet appareil. Elle n'est pas ajoutée au journal sportif : ajoutez-la depuis la trace si vous le souhaitez."
    }

    fun failure(problem: OutdoorTraceProblem?, exporting: Boolean): String = when (problem) {
        OutdoorTraceProblem.FORMAT -> "Ce fichier n'est pas une sauvegarde de trace Programme Sport."
        OutdoorTraceProblem.AUTHENTICATION_OR_DAMAGE -> "Mot de passe incorrect ou fichier endommagé : rien n'a été restauré."
        OutdoorTraceProblem.IDENTITY_CONFLICT -> "Une autre version de cette trace existe sur cet appareil ou est liée à votre journal : rien n'a été remplacé."
        OutdoorTraceProblem.UNVERIFIABLE_LINK -> "L'association au journal n'a pas pu être vérifiée : restauration refusée, données conservées."
        OutdoorTraceProblem.TOO_LARGE -> if (exporting) "Trace trop longue pour une sauvegarde : rien n'a été écrit."
            else "Sauvegarde de trace trop volumineuse : rien n'a été restauré."
        null -> "Opération non confirmée. Les données existantes sont conservées ; vérifiez la trace sur cet appareil avant de réessayer."
    }
}
