package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*

@Composable internal fun RouteSlopeSummary(points:List<GeoPoint>) {
    val slopes=remember(points) {RouteProfile.slopes(points)}
    if(slopes.pairs==0)Text("Pentes : profil insuffisant entre des points espacés de 20 m à 2 km.")
    else {
        Text("Pentes entre points du profil : montée ${slopes.uphillPercent?.let {"+${number(it)} %"} ?: "non observée"} · descente ${slopes.downhillPercent?.let {"${number(it)} %"} ?: "non observée"}.")
        Text("${slopes.pairs} tronçons de 20 m à 2 km · ${number(slopes.coveredM/1000)} km couverts. Estimation à la résolution du profil ; une portion plus raide peut se trouver entre deux points.",style=MaterialTheme.typography.bodySmall)
    }
}

@Composable internal fun RouteTerrainDetails(route:RunningRoute) {
    var open by rememberSaveable(route.id) {mutableStateOf(false)}
    val surfaces=remember(route.terrain) {route.terrain.groupBy {it.surface ?: "Non renseigné"}.mapValues {e->e.value.sumOf {it.distanceM}}}
    Text("Revêtements fournis : "+surfaces.entries.take(12).joinToString(" · ") {"${surfaceLabel(it.key)} ${number(it.value/1000)} km"})
    val grades=route.terrain.mapNotNull {it.hikingGrade ?: it.mtbGrade}.distinct()
    Text(if(grades.isEmpty())"Difficulté technique : non renseignée par la source ; elle ne se déduit pas du dénivelé seul."
        else "Cotation technique source : ${grades.joinToString()} · ne vaut pas validation des conditions actuelles.")
    TextButton({open=!open}) {Text(if(open)"Masquer les attributs du terrain" else "Voir les surfaces, accès et passages")}
    if(open) {
        route.terrain.groupBy {it.copy(distanceM=0.0)}.entries.take(30).forEach { (part,rows)->
            Text("${part.nature} · ${number(rows.sumOf {it.distanceM}/1000)} km")
            Text(listOfNotNull(part.surface?.let {"Surface : ${surfaceLabel(it)}"},part.smoothness?.let {"Régularité source : $it"},
                part.access?.let {"Accès source : $it"},part.bridge?.let {"Pont : $it"},part.ford?.let {"Gué : $it"},part.barrier?.let {"Barrière : $it"}).joinToString(" · "))
        }
        if(route.terrain.groupBy {it.copy(distanceM=0.0)}.size>30)Text("Premières 30 combinaisons d’attributs affichées ; aucun total de distance n’est recalculé à partir de cet extrait.")
        Text("${route.source}. Attribut absent = information inconnue. Carte, accès et cotations ne garantissent ni ouverture ni praticabilité.")
    }
}
private fun surfaceLabel(value:String)=mapOf("asphalt" to "Asphalte","paved" to "Revêtu","unpaved" to "Non revêtu","gravel" to "Gravier",
    "fine_gravel" to "Gravier fin","dirt" to "Terre","ground" to "Sol naturel","grass" to "Herbe","sand" to "Sable","rock" to "Roche",
    "paving_stones" to "Pavés réguliers","sett" to "Pavés","concrete" to "Béton","compacted" to "Compacté")[value] ?: value
