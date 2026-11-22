package com.programmesport

/** RAM-only preview: a completion claim cannot appear briefly before the final reply review. */
internal class AssistantActionClaimStream(private val publish:(String)->Unit,
    private val preview:(String)->List<String> = {listOf(it)}) {
    private val pending=StringBuilder()
    private var emitted=false
    private val separator=Regex("(?<=[.!?…])\\s+|\\n+")
    fun accept(chunk:String) {
        pending.append(chunk)
        while(true) {
            val split=separator.find(pending)?:break
            val part=pending.substring(0,split.range.first)
            pending.delete(0,split.range.last+1)
            emit(part)
        }
        val last=pending.lastOrNull()
        val previous=pending.getOrNull(pending.lastIndex-1)
        // Do not split a decimal whose remaining digits may arrive in the next chunk.
        if(last in setOf('.','!','?','…')&&previous?.isDigit()!=true)finish()
    }
    fun finish() {
        if(pending.isEmpty())return
        val part=pending.toString();pending.clear();emit(part)
    }
    private fun emit(part:String) {
        val safe=AssistantActionClaims.clauses(part.trim()).filterNot(AssistantActionClaims::claims).flatMap(preview).joinToString(" ").trim()
        if(safe.isEmpty())return
        publish((if(emitted)" " else "")+safe)
        emitted=true
    }
}
