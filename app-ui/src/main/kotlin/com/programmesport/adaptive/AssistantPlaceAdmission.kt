package com.programmesport.adaptive

import com.programmesport.PlaceResult
import com.programmesport.experience.outdoor.PlaceAdmission

/** Same provider precision contract as Outdoor. An extent is never silently a precise origin. */
internal object AssistantPlaceAdmission {
    const val PRECISE_REQUIRED="Ce résultat désigne une rue ou une zone. Choisis une adresse ou un point nommé précis, ou place ce point dans Outdoor."
    const val EXPIRED="Ce lieu n’est plus dans les résultats actuels. Recherche-le à nouveau avant de calculer."
    fun precise(place:PlaceResult)=place.point.valid() && place.label.isNotBlank() && PlaceAdmission.providerPointConfirmable(place)
    fun current(place:PlaceResult,results:List<PlaceResult>):PlaceResult? =
        results.firstOrNull {it==place}?.takeIf(::precise)
}
