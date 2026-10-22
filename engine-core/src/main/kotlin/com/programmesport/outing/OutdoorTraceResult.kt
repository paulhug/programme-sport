package com.programmesport.outing

/** Résultat transitoire, jamais un nouveau journal ni un format de sauvegarde. */
enum class RestoredTraceAssociation { NONE, LINKED, REMOVED }

data class OutdoorTraceRestoreResult(
    val recordingId: String,
    val inserted: Boolean,
    val association: RestoredTraceAssociation,
    val activityId: String? = null,
)

enum class OutdoorTraceProblem { FORMAT, AUTHENTICATION_OR_DAMAGE, IDENTITY_CONFLICT, UNVERIFIABLE_LINK, TOO_LARGE }

class OutdoorTraceFailure(val problem: OutdoorTraceProblem) : IllegalArgumentException(problem.name)

/** L'aperçu n'autorise jamais l'ajout d'une autre version de la source. */
class OutdoorPublicationChanged : IllegalStateException("OUTDOOR_PUBLICATION_CHANGED")

fun requireSameOutdoorPublication(expected: String, actual: String) {
    if (expected != actual) throw OutdoorPublicationChanged()
}
