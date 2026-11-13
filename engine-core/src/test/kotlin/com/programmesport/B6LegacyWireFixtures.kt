package com.programmesport

/** Frozen canonical bytes emitted by the real pre-B6 Codec. */
object B6LegacyWireFixtures {
    const val MANUAL = """{"protocol":"pushup_submax","axis":null,"side":null,"surface":"SYNTHETIC sol régulier","terrain":null,"modality":null,"segmentId":null,"ascentM":null,"weather":null}"""
    const val CONDITIONS = """{"description":"SYNTHETIC ancien relevé","bodyWeight":null,"warmupDose":0,"course":null,"sound":false,"audioVersion":null,"manual":{"protocol":"pushup_submax","axis":null,"side":null,"surface":"SYNTHETIC sol régulier","terrain":null,"modality":null,"segmentId":null,"ascentM":null,"weather":null}}"""
    const val RESULT = """{"id":"SYNTHETIC-legacy-pushup","protocol":"pushup_submax","value":8.0,"at":1800000000000,"warmupDone":true,"respected":true,"audio":null,"context":"standardized","version":"1.0.0","attempt":null,"conditions":{"description":"SYNTHETIC ancien relevé","bodyWeight":null,"warmupDose":0,"course":null,"sound":false,"audioVersion":null,"manual":{"protocol":"pushup_submax","axis":null,"side":null,"surface":"SYNTHETIC sol régulier","terrain":null,"modality":null,"segmentId":null,"ascentM":null,"weather":null}},"seconds":null,"reps60":null,"rpe":null,"deviations":[],"distanceM":null,"heartRate":null,"lowerIsBetter":false,"shuttle":null}"""
}
