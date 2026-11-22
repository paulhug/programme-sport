package com.programmesport

import java.time.LocalDate
import com.programmesport.programme.ProgramSheet

/** Automatic narration is a model input, including its engine lead, never voluntary chat text. */
object NarrationRequestPrivacy {
    data class Request(val scene:FactNarrator.Scene,val facts:List<String>,val lead:String,val health:Boolean) {
        val key:String get()=FactNarrator.key(scene,facts,lead)
        fun message():String=FactNarrator.message(facts,lead)
        override fun toString()="NarrationRequest(REDACTED)"
    }
    data class Authorization(val active:Boolean,val local:Boolean,val health:Boolean,val revision:Any?=null) {
        fun allows(request:Request)=active && local && (!request.health || health)
    }
    /** Exact registered body-goal names catch neutral titles, while typed/programme facts
     * distinguish body mass from a barbell load. No source fact is rewritten or removed. */
    fun request(scene:FactNarrator.Scene,facts:List<String>,lead:String,goals:List<Goal> = emptyList()):Request {
        val input=facts+lead
        val privateNames=goals.filter(AssistantModelPrivacy::goalContainsHealth).map {it.name}.filter {it.isNotBlank()}
        val health=scene.health || input.any {text->
            AssistantModelPrivacy.containsHealthFacts(text) || privateNames.any {text.contains(it,ignoreCase=true)} ||
                BODY_LABEL.containsMatchIn(text) || PRIVATE_NOTE.containsMatchIn(text) ||
                ProgramSheet.parse(text,LocalDate.ofEpochDay(0)).goals.any {it.kind==ProgramSheet.Kind.BODY_WEIGHT}
        }
        return Request(scene,facts.toList(),lead,health)
    }
    // Existing unmarked ProgramSheet/BodyProgress display facts. A bare "kg" is never enough.
    private val BODY_LABEL=Regex("""(?i)(?:^|[\n•])\s*(?:poids|masse grasse|masse musculaire|eau corporelle|masse maigre|tour de taille)(?:\b|\s*[·:])""")
    private val PRIVATE_NOTE=Regex("""(?i)(?:^|\n)\s*(?:note privée|note sante|note santé|douleur|douleurs|sommeil|fréquence cardiaque|glycémie|tension artérielle)\s*[:—·]""")

    /** Actual automatic model boundary: queued, cached and late results share one lease.
     * No fallback provider is selected here. Exceptions/cancellation retain caller ownership. */
    suspend fun generate(request:Request,lease:Lease,authorization:suspend ()->Authorization,
        backend:()->LocalChatBackend?,cached:(Request,Authorization)->String?,
        publish:(Request,String,Authorization)->Unit):String? {
        val before=authorization()
        if(!lease.current(before))return null
        cached(request,before)?.let {return it}
        val phone=backend() ?: return null
        if(!lease.current(authorization()))return null
        val conversation=ChatConversation("narration-${request.key}",FactNarrator.system(request.scene),emptyList(),0,
            outputTokens=FactNarrator.OUTPUT_TOKENS,demanding=request.scene.demanding)
        val reply=phone.chat(conversation,request.message()) {}
        val after=authorization()
        if(!lease.current(after))return null
        return FactNarrator.accept(reply.text,request.facts,request.lead,request.scene)?.also {publish(request,it,after)}
    }

    /** A changed revision permanently retires a reply, even after a permission ABA. */
    class Lease private constructor(private val request:Request,private val revision:Any?) {
        fun current(authorization:Authorization)=authorization.revision==revision && authorization.allows(request)
        companion object {
            fun capture(request:Request,authorization:Authorization):Lease? =
                if(authorization.allows(request))Lease(request,authorization.revision) else null
        }
    }
}

/** Process memory only. Exact input identity is checked in addition to the legacy short key. */
class NarrationReplyMemory(private val capacity:Int=40) {
    init {require(capacity>0)}
    private data class Entry(val request:NarrationRequestPrivacy.Request,val text:String,val revision:Any?)
    private val entries=object:LinkedHashMap<String,Entry>(16,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,Entry>?)=size>capacity
    }
    @Synchronized fun get(key:String,authorization:NarrationRequestPrivacy.Authorization,
        request:NarrationRequestPrivacy.Request?=null):String? {
        val entry=entries[key] ?: return null
        if(!authorization.allows(entry.request) || entry.revision!=authorization.revision) {
            entries.remove(key);return null
        }
        return entry.text.takeIf {request==null || entry.request==request}
    }
    @Synchronized fun put(key:String,request:NarrationRequestPrivacy.Request,text:String,
        authorization:NarrationRequestPrivacy.Authorization) {
        if(authorization.allows(request))entries[key]=Entry(request,text,authorization.revision)
    }
    @Synchronized fun forgetDisallowed(authorization:NarrationRequestPrivacy.Authorization) {
        entries.entries.removeIf {!authorization.allows(it.value.request) || it.value.revision!=authorization.revision}
    }
    @Synchronized fun size()=entries.size
}
