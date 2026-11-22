package com.programmesport.adaptive

import com.programmesport.RouteGeography
import com.programmesport.RouteMath

/** The exact unique synthetic response through the production parser, never a row index or fuzzy label. */
internal fun exactPlaceFixtureTag(response: String): String = "outdoor-place-" + PlaceSearchSelection.key(
    RouteGeography.disambiguate(RouteMath.parsePlaces(response)).single())
