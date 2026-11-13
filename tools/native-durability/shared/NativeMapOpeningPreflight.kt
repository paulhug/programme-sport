package com.programmesport.adaptive

import java.io.File

/** One opening's observation destination, prepared after the full D20 admission.
 * Contains no map, camera, cache or key. Never shared between scenarios or collectors. */
class NativeMapOpeningPreflight private constructor(
    val source:String, val run:String, val scenario:String, private val destination:File,
) {
    private var owner:Any?=null
    private var begun=false

    @Synchronized fun claim(collector:Any,source:String,run:String,scenario:String):File {
        check(this.source==source && this.run==run && this.scenario==scenario) {"CW082_OPENING_PREFLIGHT_IDENTITY_MISMATCH"}
        check(owner==null) {"CW082_OPENING_PREFLIGHT_ALREADY_CLAIMED"}
        owner=collector
        return destination
    }
    @Synchronized fun requireUnclaimed(source:String,run:String) {
        check(this.source==source && this.run==run && owner==null) {"CW082_OPENING_PREFLIGHT_NOT_FRESH"}
    }
    @Synchronized fun begin(collector:Any) {
        check(owner===collector && !begun) {"CW082_OPENING_PREFLIGHT_OWNER_OR_PHASE_MISMATCH"}
        begun=true
    }
    companion object {
        fun prepare(noBackup:File,source:String,run:String,scenario:String,validateFixture:()->Unit):NativeMapOpeningPreflight {
            require(source.matches(Regex("[0-9a-f]{40}"))) {"CW082_OPENING_SOURCE_REQUIRED"}
            require(run.matches(Regex("[a-z0-9][a-z0-9-]{7,39}"))) {"CW065_RUN_ID_REQUIRED"}
            require(scenario.matches(Regex("[a-z0-9-]+")))
            // This callback performs the existing installed identity/signature/marker and
            // explicit real-network opt-in checks, before touching even the evidence folder.
            validateFixture()
            val folder=File(noBackup,"cw065-v1/$source/$run/$scenario")
            check(!folder.exists() && folder.mkdirs()) {"CW065_EVIDENCE_ALREADY_EXISTS_OR_UNAVAILABLE"}
            check(noBackup.usableSpace>=256L*1024*1024) {"CW065_EVIDENCE_FREE_SPACE_REQUIRED"}
            return NativeMapOpeningPreflight(source,run,scenario,folder)
        }
    }
}
