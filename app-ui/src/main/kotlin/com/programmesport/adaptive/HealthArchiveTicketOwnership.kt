package com.programmesport.adaptive

import com.programmesport.healtharchive.HealthDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

internal class HealthArchiveRetired:CancellationException("Health archive owner retired")

/** Exact encrypted ticket + selection + destructive DB epoch. No second consent or
 * persisted ownership key; late finally/catch cannot recreate a retired selection. */
internal class HealthArchiveTicketOwnership(private val data:HealthDataStore,val choice:String,
    private val admission:()->Boolean) {
    private var epoch=data.archivePresentationEpoch()
    private var raw=data.setting(HealthArchiveBackfill.SETTING)
    fun ticket():HealthArchiveTicket?=raw?.let {
        runCatching {Json.decodeFromString(HealthArchiveTicket.serializer(),it)}.getOrNull()
    }
    private fun sourceMatches(stored:String?)=stored==raw &&
        data.setting("hc_auto_choice")==choice
    private fun sourceCurrent(stored:String?)=sourceMatches(stored) && data.archivePresentationEpoch()==epoch
    fun current()=admission() && sourceCurrent(data.setting(HealthArchiveBackfill.SETTING))
    fun requireCurrent() {if(!current())throw HealthArchiveRetired()}
    fun sourceEpoch()=epoch
    fun requireAdmission() {
        if(!admission() || !sourceMatches(data.setting(HealthArchiveBackfill.SETTING)))throw HealthArchiveRetired()
    }
    /** Called under the archive gate after OUR confirmation commits its own source updates. */
    fun committedEpoch(value:Long) {epoch=value}
    fun owns(item:HealthArchiveTicket?)=current() && ticket()==item
    fun replace(previous:HealthArchiveTicket?,next:HealthArchiveTicket):HealthArchiveTicket {
        if(!write(previous,next,true))throw HealthArchiveRetired()
        return next
    }
    /** A withdrawn agreement may still mark ITS OWN ticket paused, never queue or publish. */
    fun pause(previous:HealthArchiveTicket,message:String):Boolean=write(previous,previous.copy(state="PAUSED",message=message),false)
    private fun write(previous:HealthArchiveTicket?,next:HealthArchiveTicket,needAdmission:Boolean):Boolean {
        val encoded=Json.encodeToString(HealthArchiveTicket.serializer(),next)
        var changed=false
        data.updateSetting(HealthArchiveBackfill.SETTING) {stored->
            if(sourceCurrent(stored) && ticket()==previous && (!needAdmission || admission())) {
                data.setting(HealthArchiveBackfill.SETTING,encoded)
                if(data.archivePresentationEpoch()!=epoch || data.setting("hc_auto_choice")!=choice ||
                    data.setting(HealthArchiveBackfill.SETTING)!=encoded || needAdmission && !admission())throw HealthArchiveRetired()
                changed=true;encoded
            } else stored
        }
        if(changed)raw=encoded
        return changed
    }
    /** Withdrawal can pause only this retained run, with no provider or publication work. */
    fun pauseRun(id:String,code:String?=null) {
        data.updateSetting(HealthArchiveBackfill.SETTING) {stored->
            if(sourceCurrent(stored)) {
                data.pause(id,code)
                if(!sourceCurrent(stored))throw HealthArchiveRetired()
            }
            stored
        }
    }
    fun effect(action:()->Unit) {transaction(action)}
    fun <T> transaction(action:()->T):T {
        var result:T?=null
        data.updateSetting(HealthArchiveBackfill.SETTING) {stored->
            requireCurrent();result=action();requireCurrent();stored
        }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
    override fun toString()="HealthArchiveTicketOwnership(REDACTED)"
}
