package com.programmesport.experience.health

import com.programmesport.healtharchive.EventIdentityKind
import com.programmesport.healtharchive.HealthEpisodeIdentity

/** Translates the resolver's decisions; never compares intervals or merges candidates. */
internal fun identityNote(identity: HealthEpisodeIdentity?): String? = when {
    identity == null -> null
    identity.unresolved.any { it.kind == EventIdentityKind.AMBIGUOUS } ->
        "Identité ambiguë : observations conservées séparément."
    identity.unresolved.any { it.kind == EventIdentityKind.SAME_REAL_EVENT_PROBABLE } ->
        "Événement probablement commun, non rapproché : observations conservées séparément."
    identity.distinct.isNotEmpty() -> "Événements distincts selon le rapprochement enregistré."
    else -> null
}
