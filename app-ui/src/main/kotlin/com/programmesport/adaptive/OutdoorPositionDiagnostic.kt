package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.programmesport.*
import java.util.Locale

internal fun positionDiagnosticOffered(locationEnabled: Boolean, diagnosticsEnabled: Boolean) =
    locationEnabled && diagnosticsEnabled

/** An opt-in measurement, never an export or a saved state. References are supplied by the
 * person (known point / another app read at the same place), not fabricated by this application. */
internal class OutdoorPositionProbe {
    var capture:((OutdoorLocationFix)->NativePositionProjection?)?=null
    val renderer=NativeRenderWitness()
    override fun toString()="OutdoorPositionProbe(REDACTED)"
}
internal data class NativePositionProjection(val rendered:GeoPoint?,val camera:GeoPoint?,
    val x:Double,val y:Double,val roundTrip:GeoPoint,val bearing:Double,val zoom:Double) {
    override fun toString()="NativePositionProjection(REDACTED)"
}
internal data class OutdoorPositionMeasurement(val raw:OutdoorLocationFix,val permission:OutdoorLocationPermission,
    val ageMs:Long,val projection:NativePositionProjection?,val reference:GeoPoint?,val start:GeoPoint?,
    val following:Boolean=false) {
    val referenceDistanceM get()=reference?.let {RouteMath.distance(raw.point,it)}
    val markerDistanceM get()=projection?.rendered?.let {RouteMath.distance(raw.point,it)}
    val projectionRoundTripM get()=projection?.let {RouteMath.distance(raw.point,it.roundTrip)}
    override fun toString()="OutdoorPositionMeasurement(REDACTED)"
}
internal fun outdoorPositionMeasurement(state:OutdoorLocationState,nowNanos:Long,projection:NativePositionProjection?,
    reference:GeoPoint?,start:GeoPoint?,following:Boolean=false):OutdoorPositionMeasurement? {
    val fix=state.fix ?: return null
    if(state.status!=OutdoorLocationStatus.ACTIVE || state.permission==OutdoorLocationPermission.NONE || !fix.fresh(nowNanos))return null
    return OutdoorPositionMeasurement(fix,state.permission,(nowNanos-fix.elapsedRealtimeNanos)/1_000_000,projection,reference?.takeIf {it.valid()},start,following)
}

@Composable internal fun OutdoorPositionDiagnostic(state:OutdoorLocationState,start:GeoPoint?,probe:OutdoorPositionProbe,
    acquisitionProbe:OutdoorLocationAcquisitionProbe?=null, following:Boolean=false,
    dismiss:()->Unit) {
    var latitude by remember {mutableStateOf("")};var longitude by remember {mutableStateOf("")}
    var measured by remember {mutableStateOf<OutdoorPositionMeasurement?>(null)}
    var attempted by remember {mutableStateOf(false)}
    var rendering by remember {mutableStateOf<NativeRenderSnapshot?>(null)}
    var acquisition by remember {mutableStateOf<OutdoorAcquisitionSnapshot?>(null)}
    var previousReference by remember {mutableStateOf<Pair<Double,Double>?>(null)}
    var zoomNote by remember {mutableStateOf<String?>(null)}
    DisposableEffect(probe,acquisitionProbe) {
        probe.renderer.begin(NativeTileDiagnostics.snapshot())
        acquisitionProbe?.begin()
        onDispose {probe.renderer.end();acquisitionProbe?.end()}
    }
    fun close() {
        // Explicit close clears before the next Compose disposal/frame, including system back.
        latitude="";longitude="";measured=null;rendering=null;acquisition=null;attempted=false;previousReference=null;zoomNote=null
        probe.renderer.end()
        acquisitionProbe?.end()
        dismiss()
    }
    fun point()=latitude.replace(',','.').toDoubleOrNull()?.let {lat->longitude.replace(',','.').toDoubleOrNull()?.let {lon->GeoPoint(lat,lon).takeIf {it.valid()}}}
    fun coord(p:GeoPoint?)=p?.let {String.format(Locale.ROOT,"%.7f, %.7f",it.lat,it.lon)} ?: "indisponible"
    fun metres(d:Double?)=d?.let {String.format(Locale.ROOT,"%.2f m",it)} ?: "non mesuré"
    Dialog(::close,properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface {Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Diagnostic de position local",style=MaterialTheme.typography.titleLarge)
            Text("Mesure volontaire, sans fichier, journal ni transmission. Les coordonnées disparaissent à la fermeture ou en quittant Outdoor.")
            Text("Référence facultative : coordonnées d’un point connu ou relevées dans une autre application au même endroit. Une caméra libre peut être éloignée de votre position.")
            OutlinedTextField(latitude,{latitude=it.take(32)},label={Text("Latitude de référence")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(longitude,{longitude=it.take(32)},label={Text("Longitude de référence")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
            val validReference=latitude.isBlank() && longitude.isBlank() || point()!=null
            Button({attempted=true;val now=android.os.SystemClock.elapsedRealtimeNanos()
                rendering=probe.renderer.snapshot(now,NativeTileDiagnostics.snapshot())
                acquisition=acquisitionProbe?.snapshot()
                val next=state.fix?.let {fix->outdoorPositionMeasurement(state,now,probe.capture?.invoke(fix),point(),start,following)}
                val gap=next?.referenceDistanceM
                val zoomNow=next?.projection?.zoom
                val earlier=previousReference
                zoomNote=if(gap!=null && zoomNow!=null && earlier!=null) PositionFidelity.zoomRead(earlier.second,earlier.first,gap,zoomNow)?.lineFr else null
                if(gap!=null && zoomNow!=null) previousReference=zoomNow to gap
                measured=next},
                enabled=validReference,modifier=Modifier.testTag("outdoor-position-measure")) {Text("Mesurer maintenant")}
            if(!validReference)Text("Coordonnées de référence invalides.")
            measured?.let {m->
                Text("Mesure ponctuelle — actualiser après un déplacement.")
                Text("Fournisseur Android : ${m.raw.provider ?: "non fourni"} · âge monotone ${m.ageMs} ms · permission ${m.permission}")
                Text("Coordonnées Android acceptées : ${coord(m.raw.point)}")
                Text("Rayon Android estimé : ${metres(m.raw.accuracyM)} ; aucune garantie de position réelle.")
                if (m.raw.accuracyM == null) Text("Aucun rayon annoncé. L'absence de précision n'est pas un écart de zéro.")
                m.markerDistanceM?.let { gap ->
                    val radius = m.raw.accuracyM
                    Text(when {
                        radius == null -> "Écart du marqueur ${metres(gap)}. Sans rayon, il n'est pas classé comme une erreur de capteur."
                        gap <= radius -> "L'écart du marqueur tient dans le rayon annoncé. Ce rayon ne prouve pas que le terrain est là."
                        else -> "L'écart du marqueur dépasse le rayon annoncé. Ce rayon ne l'explique pas."
                    })
                }
                m.projection?.rendered?.let { shown ->
                    val swapped = GeoPoint(shown.lon, shown.lat)
                    if (swapped.valid() && RouteMath.distance(m.raw.point, swapped) <= 0.05 && RouteMath.distance(m.raw.point, shown) > 1000.0)
                        Text("Latitude et longitude du marqueur semblent inversées. Aucun point de remplacement n'est calculé.")
                }
                Text("Marqueur transmis au renderer : ${coord(m.projection?.rendered)} · écart ${metres(m.markerDistanceM)}")
                Text("Caméra : ${coord(m.projection?.camera)} · orientation ${m.projection?.bearing ?: "inconnue"} · zoom ${m.projection?.zoom ?: "inconnu"}")
                Text("Projection native : pixels ${m.projection?.x ?: "?"}, ${m.projection?.y ?: "?"} · aller-retour ${metres(m.projectionRoundTripM)}")
                Text("Référence : ${coord(m.reference)} · distance au fix ${metres(m.referenceDistanceM)}")
                Text("Départ/recherche du parcours : ${coord(m.start)}")
                Text("Cet aller-retour contrôle la projection numérique, pas l’alignement du fond avec le terrain ni le placement visuel du symbole sur le GPU.")
                PositionFidelity.read(m.markerDistanceM,m.projectionRoundTripM,m.referenceDistanceM,
                    m.projection?.camera?.let { RouteMath.distance(m.raw.point,it) },
                    m.start?.let { RouteMath.distance(m.raw.point,it) },
                    m.raw.accuracyM,m.following).forEach { Text(it.lineFr) }
                zoomNote?.let { Text(it) }
            }
            if(measured==null && attempted)Text("Pas de position Android récente utilisable. Aucune mesure inventée.")
            acquisition?.let {a->
                Text("Observation volontaire : ${a.observedMs} ms · fournisseurs enregistrés ${a.providers.joinToString().ifBlank { "aucun" }} · permission ${a.permission}.")
                Text("Depuis l’ouverture : ${a.accepted} mesures retenues, ${a.rejected} callbacks non retenus, ${a.emptyCurrent} réponses ponctuelles sans mesure.")
                Text("Première mesure retenue observée : ${a.firstAcceptedMs?.let { "après $it ms" } ?: "non observée"}. La session Android avait ${a.requestAgeAtOpenMs?.let { "$it ms" } ?: "un âge non mesuré"} à l’ouverture.")
                Text("Ces durées ne reconstituent pas le premier fix avant l’ouverture et ne mesurent pas le rendu des tuiles.")
            }
            rendering?.let {r->
                Text("Renderer natif : ${if(r.attached) "attaché" else "indisponible"} · style ${if(r.styleReady) "chargé" else "non chargé"}.")
                Text("Depuis l’ouverture du diagnostic : ${r.frames} images signalées par le SDK, dont ${r.fullFrames} complètes ; ${r.failures} erreurs de chargement. Dernière image : ${r.lastFrameAgeMs?.let {"il y a $it ms"} ?: "non observée"}.")
                Text("Transport du processus depuis l’ouverture, hors cache interne : ${r.tiles.summary()}")
                Text("Une réponse HTTP ou une image complète du SDK ne prouve pas que le fond et le marqueur sont correctement visibles. Le contrôle visuel sur appareil reste nécessaire.")
            }
            TextButton(::close) {Text("Fermer et effacer la mesure")}
        }}
    }
}
