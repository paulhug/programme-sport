package com.programmesport.adaptive

import android.app.Activity
import android.os.SystemClock

/** Activity-owned native challenge. Its callback holds only an exact ciphertext/destination
 * ticket. App content can leave composition without retaining any password or decoded review. */
internal class UnifiedBackupAuthentication(
    activity:Activity,private val lock:AppLockController,private val handoff:UnifiedBackupHandoff,
    private val failure:(String)->Unit,
) {
    private data class Pending(val ticket:UnifiedBackupHandoff.Ticket,val lockChallenge:Long?)
    private var pending:Pending?=null
    private val authentication=ProtectedActionAuthentication(activity) {message ->
        reject(message)
    }
    private fun reject(message:String) {
        val previous=pending;pending=null
        previous?.lockChallenge?.let {if(lock.ownsChallenge(it))lock.error(it,message)}
        if(previous!=null && handoff.matches(previous.ticket))handoff.invalidateProof()
        failure(message)
    }
    fun request():Boolean {
        cancel()
        val ticket=handoff.requestTicket() ?: return false
        val lockChallenge=if(lock.state.value.enabled)lock.begin(LockAction.UNLOCK) else null
        if(lock.state.value.enabled && lockChallenge==null) {
            failure("Déverrouille l’application puis relance la confirmation.")
            handoff.invalidateProof();return false
        }
        val request=Pending(ticket,lockChallenge)
        pending=request
        authentication.request(if(ticket.export)"Exporter la sauvegarde chiffrée" else "Restaurer la sauvegarde vérifiée") {
            if(pending!==request || !handoff.matches(ticket)) {
                reject("La préparation a changé. Relance la confirmation.")
            } else if(request.lockChallenge!=null && !lock.ownsChallenge(request.lockChallenge)) {
                reject("La confirmation de verrouillage a changé. Relance la confirmation.")
            } else {
                request.lockChallenge?.let(lock::success)
                if(lock.state.value.locked || lock.state.value.busy) {
                    reject("Déverrouille l’application puis relance la confirmation.")
                } else {
                    pending=null
                    handoff.authorized(ticket,lock.authorizationGeneration,SystemClock.elapsedRealtime())
                }
            }
        }
        return true
    }
    fun visible()=authentication.visible()
    fun hidden()=authentication.hidden()
    fun cancel() {
        authentication.cancel()
        val previous=pending;pending=null
        previous?.lockChallenge?.let {if(lock.ownsChallenge(it))lock.error(it,"Confirmation interrompue. Relance-la.")}
        handoff.invalidateProof()
    }
}
