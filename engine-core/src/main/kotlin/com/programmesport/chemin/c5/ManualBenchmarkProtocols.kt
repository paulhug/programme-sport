package com.programmesport.chemin.c5

import com.programmesport.*

/** Admission to the existing manual test stream only. This does not admit capacity evidence or a method. */
object ManualBenchmarkProtocols {
    fun supports(protocol: TestProtocol): Boolean = D35PushupSubmax.supports(protocol) || D35ManualProtocols.supports(protocol) || D37PersonalDescent.supports(protocol) || D38PersonalLoadedWalk.supports(protocol)

    fun valid(context: ManualProtocolConditions): Boolean = D35PushupSubmax.valid(context) || D35ManualProtocols.valid(context) || D37PersonalDescent.valid(context) || D38PersonalLoadedWalk.valid(context)

    fun benchmarkConditions(context: ManualProtocolConditions): BenchmarkConditions =
        if (context.protocol == D35PushupSubmax.ID) D35PushupSubmax.benchmarkConditions(context)
        else if (context.protocol == D37PersonalDescent.ID) D37PersonalDescent.benchmarkConditions(context)
        else if (context.protocol == D38PersonalLoadedWalk.ID) D38PersonalLoadedWalk.benchmarkConditions(context)
        else D35ManualProtocols.benchmarkConditions(context)

    fun qualified(pack: Pack, result: TestResult, at: Long): ManualProtocolConditions? {
        if (result.at !in 0..at) return null
        return if (result.protocol == D35PushupSubmax.ID) D35PushupSubmax.qualified(pack, result, at)
        else if (result.protocol == D37PersonalDescent.ID)
            result.conditions?.manual?.takeIf { D37PersonalDescent.qualified(pack, result, at) }
        else if (result.protocol == D38PersonalLoadedWalk.ID)
            result.conditions?.manual?.takeIf { D38PersonalLoadedWalk.qualified(pack, result, at) }
        else D35ManualProtocols.qualified(pack, result)
    }
}
