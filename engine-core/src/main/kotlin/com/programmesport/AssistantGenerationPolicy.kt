package com.programmesport

/** Model identity is independent of a single turn's answer length. */
object AssistantGenerationPolicy {
    fun outputLimit(profile:Int, requested:Int?):Int {
        require(profile>0 && (requested==null || requested>0))
        return minOf(profile,requested ?: profile)
    }
    fun engineKey(path:String,bytes:Long,modified:Long,window:Int,profileOutput:Int,backend:String):String =
        "$path:$bytes:$modified:$window:$profileOutput:$backend"
}

/** Monotonic raw-stream instrumentation, not a claim that a safe sentence was displayed.
 * Keeps no text. A punctuation mark needs whitespace (or normal completion) to be a boundary;
 * a decimal split over two callbacks must not become a sentence. Abbreviations remain heuristic. */
class AssistantStreamTiming(private val elapsedMs:()->Long) {
    var firstFragmentMs:Long?=null
        private set
    var firstSentenceMs:Long?=null
        private set
    private var terminal=false
    fun accept(piece:String) {
        if(piece.isEmpty())return
        if(firstFragmentMs==null)firstFragmentMs=elapsedMs()
        for(c in piece) {
            if(firstSentenceMs==null && terminal && c.isWhitespace())firstSentenceMs=elapsedMs()
            terminal=c in ".!?…" || terminal && c in "\"»)"
        }
    }
    fun finish() {
        if(firstSentenceMs==null && terminal)firstSentenceMs=elapsedMs()
    }
}
