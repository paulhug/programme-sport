package com.programmesport.adaptive

/** Ephemeral authority for one already visible outing, never a saved payload or a new journal kind. */
data class OutdoorRecordingCommandTarget(val ticket:String,val recordingId:String)

internal class OutdoorRecordingDialogRequest(val action:String,val target:OutdoorRecordingCommandTarget)
internal data class OutdoorRecordingAuthorization(val action:String,val target:OutdoorRecordingCommandTarget?)
internal class OutdoorRecordingCommandExpired:IllegalStateException("La sortie ouverte a changé ; cette commande a expiré.")
