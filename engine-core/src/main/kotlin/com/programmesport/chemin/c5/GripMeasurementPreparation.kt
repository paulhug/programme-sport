package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*

/** A constructed measurement path, never a suspension prescription or an inferred grip choice. */
object GripMeasurementPreparation {
    const val SCOPE="muscle.grip_endurance:measurement_preparation"
    private const val VERSION="v11-grip-measurement-preparation-1"
    private const val PROTOCOL_VERSION="cdc-1.9.1-internal-1"
    fun selection()=CapacitySelection("muscle.grip_endurance",scopeId=SCOPE)
    fun handles(s:CapacitySelection)=s.scopeId==SCOPE
    fun descriptor(s:CapacitySelection):PathMethod? {
        if(s!=selection()) return null
        return PathMethod("grip-measurement-preparation",VERSION,"BenchmarkReducer",s,setOf("hang_max"),
            MethodSupport.QUALIFIED_SCOPED,
            listOf("engine-core/src/test/kotlin/com/programmesport/chemin/c5/CompositeGripJourneyTest.kt#unknownGripHasAnExplicitMeasurementPathAndNoInventedDose"),
            "docs/V1.1-PLAN-CLAUDE.md §Lot 1 (préparation et mesure des repères inconnus)",
            listOf("Préparation de la mesure seulement : aucune prise, charge, performance ou dose actuelle n’est supposée.",
                "Choisis et confirme le protocole et ses conditions avant de démarrer le test ; aucun résultat n’est créé."))
    }
    fun inputsAdmitted(method:PathMethod,facts:PathFacts)=descriptor(method.selection)==method &&
        facts.pack.tests.singleOrNull { it.id=="hang_max" }?.let {
            it.version==PROTOCOL_VERSION && it.metric=="hang_max" && it.guided?.mode==BenchmarkMode.HOLD &&
                it.guided?.exercise=="dead_hang"
        }==true
    fun evaluate(r:PathRequirement,f:PathFacts):MethodOffer {
        val method=descriptor(r.selection)?.takeIf { inputsAdmitted(it,f) }
        return MethodOffer(setOf(r.id),method,if(method==null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT,
            emptyList(),null,emptyList(),
            if(method==null) listOf("Le protocole de suspension n’est plus reconnu ; relis le catalogue avant toute mesure.") else emptyList(),
            listOf("Grip inconnu : choisir le test hang_max et déclarer la prise et la condition poids du corps avant de mesurer.",
                "Une série de tractions ou de suspension de travail ne remplace pas ce test standardisé."),
            measurementProtocolIds=if(method==null) emptySet() else setOf("hang_max"))
    }
}
