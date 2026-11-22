package com.programmesport.adaptive

import com.programmesport.map.VectorBasemapSource

/** One credit reading for inline and external chrome, based on the sources actually selected by each renderer. */
internal object NativeMapCredits {
    fun text(layer:MapLayer,native:Boolean,local:Boolean=false,regional:Boolean=false,
        regionalAttribution:String?=null,ignOverlay:Boolean=false,winter:Boolean=false,themes:Set<MapTheme> = emptySet()):String {
        if(regional)return regionalAttribution?.takeIf {it.isNotBlank()} ?: "© contributeurs OpenStreetMap · ODbL"
        if(local)return "IGN · Licence Ouverte 2.0"
        val base=when(layer) {
            MapLayer.OSM -> if(native)VectorBasemapSource.ATTRIBUTION else "© contributeurs OpenStreetMap · ODbL"
            // Native photo style retains OMT names and any qualified buildings from this same source.
            MapLayer.PHOTO -> "© IGN · Géoplateforme" + (if(native)" · Sentinel-2 cloudless 2020 © EOX · orthophotos ouvertes : USGS, PNOA, PDOK, Geobasis NRW, basemap.at, swisstopo" else "") + if(native)" · ${VectorBasemapSource.ATTRIBUTION}" else ""
            else -> "© IGN · Géoplateforme"
        }
        val overlays = buildList {
            if (MapTheme.CYCLE in themes) add("CyclOSM")
            if (MapTheme.HIKING in themes || MapTheme.MTB in themes || MapTheme.CYCLE_ROUTES in themes || MapTheme.SKI in themes) add("Waymarked Trails")
        }.joinToString("") { " · $it" }
        return base + (if(layer==MapLayer.OSM && ignOverlay)" · IGN" else "") + (if(winter)" · Petzl" else "") + overlays
    }
    fun primaryUrl(layer:MapLayer,native:Boolean,local:Boolean=false,regional:Boolean=false):String = when {
        regional || !local && layer==MapLayer.OSM && !native -> "https://www.openstreetmap.org/copyright"
        !local && layer==MapLayer.OSM -> "https://openfreemap.org/"
        else -> "https://cartes.gouv.fr"
    }
    fun primaryLabel(layer:MapLayer,native:Boolean,local:Boolean=false,regional:Boolean=false):String = when {
        regional || !local && layer==MapLayer.OSM && !native -> "Crédits OpenStreetMap ↗"
        !local && layer==MapLayer.OSM -> "Crédits OpenFreeMap · OpenMapTiles · OpenStreetMap ↗"
        else -> "Crédits IGN · Géoplateforme ↗"
    }
}
