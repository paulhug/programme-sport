package com.programmesport.experience.outdoor

import com.programmesport.PlaceResult
import java.util.Locale

/**
 * Admission d'un résultat déjà reçu par le géocodeur du produit.
 * Aucune recherche, aucune coordonnée inventée. Le nom ne classe pas le lieu.
 * Seuls une adresse ou un point nommé se confirment tels quels. Une étendue, une commune,
 * une rue ou un lieu-dit demandent un placement par la personne.
 */
enum class PlacePrecision { ADDRESS, FEATURE, STREET, LOCALITY, AREA }

object PlaceAdmission {
    private val WATER = setOf("lac", "plan d'eau", "hydrographie", "cours d'eau", "étang", "réservoir")
    private val NATURAL = setOf("sommet", "pic", "col", "détail orographique", "élément topographique ou forestier")
    private val SPORT = setOf(
        "site de vol libre", "stade", "terrain de sport", "équipement sportif", "complexe sportif couvert", "piscine",
        "golf", "hippodrome", "piste de ski", "remontée mécanique", "base nautique", "centre équestre", "patinoire",
        "parcours sportif", "vélodrome",
    )

    fun precision(place: PlaceResult): PlacePrecision {
        val cats = place.categories.map { it.lowercase(Locale.ROOT) }
        val type = place.ignType?.lowercase(Locale.ROOT)
        return when {
            "commune" in cats || type == "municipality" -> PlacePrecision.AREA
            "administratif" in cats -> PlacePrecision.AREA
            "quartier" in cats -> PlacePrecision.LOCALITY
            "lieu-dit habité" in cats || "lieu-dit non habité" in cats || type == "locality" -> PlacePrecision.LOCALITY
            cats.any { it in SPORT } -> PlacePrecision.FEATURE
            cats.any { it in WATER } -> PlacePrecision.AREA
            cats.any { it in NATURAL } -> PlacePrecision.FEATURE
            type == "street" -> PlacePrecision.STREET
            type == "housenumber" -> PlacePrecision.ADDRESS
            else -> PlacePrecision.FEATURE
        }
    }

    /** Le point du fournisseur peut devenir une étape, et seulement après un geste de confirmation. */
    fun providerPointConfirmable(place: PlaceResult): Boolean {
        val precision = precision(place)
        return precision == PlacePrecision.ADDRESS || precision == PlacePrecision.FEATURE
    }

    fun waterExtent(place: PlaceResult): Boolean =
        place.categories.any { it.lowercase(Locale.ROOT) in WATER }

    fun blankQuery(query: String) = query.isBlank()

    /** Nom affiché avant la commune ajoutée par le produit. Sert à signaler les homonymes, pas à les fusionner. */
    fun baseName(label: String) = label.substringBefore(" — ").substringBefore(",").trim()

    fun sharesAName(places: List<PlaceResult>): Boolean {
        val names = places.map { baseName(it.label).lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        return names.size != names.distinct().size
    }
}
