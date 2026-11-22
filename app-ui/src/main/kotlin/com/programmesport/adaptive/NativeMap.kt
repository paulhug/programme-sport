package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.*
import com.programmesport.*
import com.programmesport.regional.RegionalAtlas
import com.programmesport.regional.RegionalLabels
import com.programmesport.regional.RegionalMapStore
import java.io.File
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

enum class MapLayer(
    val title: String,
    val layer: String,
    val matrix: String,
    val format: String = "image/png",
    val style: String = "normal",
    val minZoom: Int = 0,
    val maxZoom: Int = 19,
) {
    IGN("Plan IGN", "GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2", "PM_0_19"),
    PHOTO("Photos IGN", "ORTHOIMAGERY.ORTHOPHOTOS", "PM_0_19", "image/jpeg"),
    OSM("OpenFreeMap · vectoriel", "", ""),
    RELIEF(
        "Relief ombré",
        "ELEVATION.ELEVATIONGRIDCOVERAGE.SHADOW",
        "PM_0_15",
        style = "estompage_grayscale",
        maxZoom = 15,
    ),
    CONTOURS("Courbes de niveau", "ELEVATION.CONTOUR.LINE", "PM_6_18", minZoom = 6, maxZoom = 18),
    SLOPES("Pentes ≥ 30°", "GEOGRAPHICALGRIDSYSTEMS.SLOPES.MOUNTAIN", "PM_0_17", maxZoom = 17),
    WINTER("Randonnée hivernale", "TRACES.RANDO.HIVERNALE", "PM_6_16", minZoom = 6, maxZoom = 16);

    fun nativeZoom(cameraZoom: Double): Int? =
        floor(cameraZoom).toInt().takeIf { it >= minZoom }?.coerceAtMost(maxZoom)

    fun covers(x: Int, y: Int, z: Int): Boolean {
        if (this != WINTER) return true
        val n = 2.0.pow(z)
        fun row(lat: Double) = floor((1 - asinh(tan(Math.toRadians(lat))) / PI) / 2 * n).toInt()
        return x in
            floor((5.44835 + 180) / 360 * n).toInt()..floor((7.20036 + 180) / 360 * n).toInt() &&
            y in row(46.4052)..row(44.1893)
    }

    fun url(x: Int, y: Int, z: Int) =
        if (this == OSM) "https://tile.openstreetmap.org/$z/$x/$y.png"
        else
            "https://data.geopf.fr/wmts?" +
                RouteMath.query(
                    linkedMapOf(
                        "SERVICE" to "WMTS",
                        "REQUEST" to "GetTile",
                        "VERSION" to "1.0.0",
                        "LAYER" to layer,
                        "STYLE" to style,
                        "FORMAT" to format,
                        "TILEMATRIXSET" to matrix,
                        "TILEMATRIX" to z.toString(),
                        "TILEROW" to y.toString(),
                        "TILECOL" to x.toString(),
                    )
                )
}

/**
 * IGN and OSM rasters are 256 source pixels. Shrinking the style tile with the
 * screen density made MapLibre ask for about density² more tiles and, past the
 * published zoom, for levels the transport rejects. On a Galaxy that left OSM
 * blank once the camera was close, and made every fund slow. One source pixel
 * is no longer forced onto one physical pixel: the map stays inside the
 * published zooms and asks for one tile grid, not nine.
 */
internal fun rasterStyleTileSize(density: Float): Int {
    if (!density.isFinite() || density < 2f) return 256
    // Recette 19/11 : sur écran dense, une tuile 256 px était agrandie et floue de près.
    // 128 demande le niveau IGN suivant (un seul cran, jamais deux) : la carte est nette au zoom rue.
    return 128
}

/** Canvas requests this matrix level so the drawn tile is not enlarged by the screen density. */
internal fun rasterSourceZoom(cameraZoom: Double, density: Float, minZoom: Int, maxZoom: Int): Int? {
    if (!cameraZoom.isFinite() || minZoom > maxZoom) return null
    val ratio = density.toDouble().takeIf { it.isFinite() && it >= 1.0 } ?: 1.0
    // One extra zoom at most. Density 3 used to ask for two, which is sixteen
    // times as many tiles as the camera zoom and is what made the canvas fund stall.
    val requested = ceil(cameraZoom + ln(ratio.coerceAtMost(2.0)) / ln(2.0) - 1e-6).toInt()
    if (requested < minZoom) return null
    return requested.coerceAtMost(maxZoom)
}

private data class Tile(val x: Int, val y: Int, val z: Int, val layer: MapLayer)

private object TileCache {
    private val gate = Mutex()
    private val http = MapTileHttp()
    private val networkGate = Semaphore(4)

    suspend fun bitmap(folder: File, tile: Tile, online: Boolean): ImageBitmap? =
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            val file = File(folder, "${tile.layer.name}-${tile.z}-${tile.x}-${tile.y}.png")
            if (!online)
                return@withContext if (file.isFile) SafeTileImages.cached(file)?.asImageBitmap()
                else null
            // Only visible tiles are requested. Seven-day freshness, bounded storage, no prefetch.
            val cached = SafeTileImages.cached(file)?.asImageBitmap()
            if (cached != null && System.currentTimeMillis() - file.lastModified() < 7L * 86400000)
                return@withContext cached
            if (cached == null) file.delete()
            try {
                val bytes = networkGate.withPermit {
                    http.bytes(
                        tile.layer.url(tile.x, tile.y, tile.z),
                        if (cached != null) file.lastModified() else 0,
                    )
                }
                if (bytes == null) {
                    file.setLastModified(System.currentTimeMillis())
                    return@withContext cached
                }
                val bitmap = SafeTileImages.decode(bytes) ?: return@withContext null
                currentCoroutineContext().ensureActive()
                gate.withLock { MapDiskCache(folder, 64L * 1024 * 1024, 2048).write(file, bytes) }
                bitmap.asImageBitmap()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (file.isFile) SafeTileImages.cached(file)?.asImageBitmap() else null
            }
        }
}

private fun world(p: GeoPoint): Pair<Double, Double> {
    val lat = Math.toRadians(p.lat.coerceIn(-85.0, 85.0))
    return (p.lon + 180) / 360 to (1 - ln(tan(lat) + 1 / cos(lat)) / PI) / 2
}

private fun geographic(x: Double, y: Double): GeoPoint =
    GeoPoint(
        Math.toDegrees(atan(sinh(PI * (1 - 2 * y.coerceIn(.001, .999))))).coerceIn(-85.0, 85.0),
        ((x * 360 - 180 + 540) % 360) - 180,
    )

internal class OutdoorMapControls {
    private var owner: Any? = null
    var centerOwner by mutableStateOf<Any?>(null)
        private set
    fun attachOwner(token: Any) { if(owner!==token)centerOwner=null;owner = token }
    fun markCenterReady(token:Any) {if(owns(token))centerOwner=token}
    fun centerWhenReady(token:Any,point:GeoPoint,zoom:Double):Boolean {
        if(!owns(token) || centerOwner!==token || !point.valid() || !zoom.isFinite() || zoom !in 3.0..18.0)return false
        nextCenterZoom=zoom;centerOn(point);return true
    }
    fun owns(token: Any) = owner === token
    fun detachOwner(token: Any) {
        if (!owns(token)) return
        owner = null;centerOwner=null
        zoomIn={};zoomOut={};locate={};resetNorth={};centerOn={};prepareDownload={};toggle3D={};threeD=null;tappedPoi=null
        downloadAvailable=false;nextCenterZoom=null
    }
    var bearing by mutableFloatStateOf(0f)
    var following by mutableStateOf(false)
    var attribution by mutableStateOf("© IGN · Géoplateforme")
    var layer by mutableStateOf("Plan IGN")
    var options by mutableStateOf(false)
    var zoomIn: () -> Unit = {}
    var zoomOut: () -> Unit = {}
    var locate: () -> Unit = {}
    var resetNorth: () -> Unit = {}
    /** Vue 3D en un geste depuis la carte : null tant que le rendu natif ne la propose pas. */
    var threeD by mutableStateOf<Boolean?>(null)
    /** Le point de calque touché sur la carte (sa fiche s'affiche au-dessus des actions) ; null : aucune fiche. */
    var tappedPoi by mutableStateOf<MapPoi?>(null)
    var toggle3D: () -> Unit = {}
    var centerOn: (GeoPoint) -> Unit = {}
    /** V1.1 lot 6 : zoom voulu pour le prochain centrage (commune, sommet, rue, adresse) ; null = zoom courant, au moins 13. */
    var nextCenterZoom: Double? = null
    var downloadAvailable by mutableStateOf(false)
    var prepareDownload: () -> Unit = {}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeRouteMap(
    origin: GeoPoint?,
    route: RunningRoute?,
    venue: GeoPoint?,
    online: Boolean,
    onPick: ((GeoPoint) -> Unit)? = null,
    alternatives: List<RunningRoute> = emptyList(),
    offlineManifest: OfflineMapManifest? = null,
    offlineView: OfflineMapViewport? = null,
    onOfflineViewport: (MapBounds)->Unit = {},
    inspectedPoint: GeoPoint? = null,
    onInspectPoint: (GeoPoint)->Unit = {},
    location: OutdoorLocationState = OutdoorLocationState(),
    locationEnabled: Boolean = false,
    diagnosticsEnabled: Boolean = false,
    privateViewport: Boolean = false,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    acquisitionProbe: OutdoorLocationAcquisitionProbe? = null,
    onAllowLiveTiles: (() -> Unit)? = null,
    liveTilesConsentNeeded: Boolean = false,
    onConsentLiveTiles: (() -> Unit)? = null,
    onDownloadRegion: ((MapBounds) -> Unit)? = null,
    onLocalCoverageChanged: (Boolean) -> Unit = {},
    networkAvailable: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    bare: Boolean = false,
    controls: OutdoorMapControls? = null,
    measured: List<List<GeoPoint>> = emptyList(),
    measuredAnchors: List<GeoPoint> = emptyList(),
    frameMeasured: Boolean = false,
    optionsExtra: @Composable ColumnScope.() -> Unit = {},
    regionalMaps: RegionalMapController? = null,
    /** Modules de relief téléchargeables ; null coupe le relief local (le serveur en ligne reste). */
    demModules: DemModuleControls? = null,
    pickTarget: String = "point",
    editableWaypoints: List<RouteWaypoint> = emptyList(),
    // Carte rando par défaut : Plan IGN (sentiers nommés, refuges, sommets cotés) + relief + courbes.
    initialLayer: MapLayer = MapLayer.IGN,
    onMoveWaypoint: ((String, GeoPoint) -> Unit)? = null,
    restoredCamera: com.programmesport.experience.outdoor.OutdoorCameraPose? = null,
    creationProbe: NativeMapCreationProbe? = null,
    onLongPress: ((GeoPoint) -> Unit)? = null,
    onCameraSettled: (com.programmesport.experience.outdoor.OutdoorCameraPose) -> Unit = {},
    searchPlacePoint: GeoPoint? = null,
    communeOutlineJson: String? = null,
    /** Mode fantôme : où serait la sortie de référence maintenant ; un point gris, jamais écrit. */
    ghostPoint: GeoPoint? = null,
    searchPlaceLabelFr: String = "",
    onSearchPlaceTap: () -> Unit = {},
    onMapInteraction: () -> Unit = {},
    onPerspectiveChanged: (Double) -> Unit = {},
    measuredFrameSourceId:String?=null,
    measuredFramingMemory:OutdoorMeasuredFraming?=null,
) {
    val context = LocalContext.current
    // The Canvas/raster fallback still uses light paper: match D48's light trace variants.
    val fallbackTracePalette = remember { com.programmesport.map.RouteOverlayStyle.palette(false) }
    val fallbackRouteInk = remember { Color(android.graphics.Color.parseColor(fallbackTracePalette.route)) }
    val fallbackMeasuredInk = remember { Color(android.graphics.Color.parseColor(fallbackTracePalette.measured)) }
    val fallbackTraceContour = remember { Color(android.graphics.Color.parseColor(fallbackTracePalette.contour)) }
    val uri = LocalUriHandler.current
    val density = LocalDensity.current.density
    val layoutDirection = LocalLayoutDirection.current
    val paddingPx = with(LocalDensity.current) {
        intArrayOf(
            contentPadding.calculateLeftPadding(layoutDirection).roundToPx(),
            contentPadding.calculateTopPadding().roundToPx(),
            contentPadding.calculateRightPadding(layoutDirection).roundToPx(),
            contentPadding.calculateBottomPadding().roundToPx(),
        )
    }
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val positionProbe=remember {OutdoorPositionProbe()}
    var positionDiagnostic by remember {mutableStateOf(false)}
    val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer=androidx.lifecycle.LifecycleEventObserver {_,event->if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE)positionDiagnostic=false}
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {lifecycleOwner.lifecycle.removeObserver(observer);positionProbe.capture=null}
    }
    LaunchedEffect(locationEnabled, diagnosticsEnabled) { if (!positionDiagnosticOffered(locationEnabled, diagnosticsEnabled)) positionDiagnostic = false }
    if (positionDiagnostic && positionDiagnosticOffered(locationEnabled, diagnosticsEnabled)) OutdoorPositionDiagnostic(location, origin, positionProbe, acquisitionProbe) { positionDiagnostic = false }
    val native = remember(context) { nativeMapSupported(context) }
    val nativeFailureCount by GuardedMapResources.failures.collectAsState()
    val nativeSuccesses by GuardedMapResources.successes.collectAsState()
    val nativeFailures = if (GuardedMapResources.broken(nativeFailureCount, nativeSuccesses)) nativeFailureCount else 0
    val fundLoad by MapLoadCenter.state.collectAsState()
    val fundFailed = native && fundLoad.block !in setOf(MapTileBlock.AUCUN, MapTileBlock.CONSENTEMENT_ABSENT)
    var retryRequest by remember { mutableIntStateOf(0) }
    var tilesLoading by remember { mutableStateOf(true) }
    var openingUnavailable by remember { mutableStateOf(false) }
    val mapInteraction = rememberUpdatedState(onMapInteraction)
    val inspectCallback = rememberUpdatedState(onInspectPoint)
    // Camera coordinates can contain a live fix; never put them in saved instance state.
    require(restoredCamera==null || restoredCamera.valid()) { "Caméra Outdoor restaurée invalide." }
    val cameraTarget = remember { OutdoorCameraTarget(restoredCamera?.center ?: origin ?: GeoPoint(46.6,2.5)).also { target ->
        restoredCamera?.let {target.expectViewport(it.zoom)}
    } }
    var restoreAwaitingAck by remember {mutableStateOf(restoredCamera!=null)}
    val settledCamera = rememberUpdatedState(onCameraSettled)
    var lat by cameraTarget::latitude
    var lon by cameraTarget::longitude
    var zoom by remember { mutableDoubleStateOf(restoredCamera?.zoom ?: if (origin == null) 5.0 else 14.0) }
    var pixels by remember { mutableStateOf(IntSize(1, 1)) }
    LaunchedEffect(native,lat,lon,zoom,pixels) {
        if(!native && pixels.width>1 && pixels.height>1) {
            delay(180)
            val pose=com.programmesport.experience.outdoor.OutdoorCameraPose(GeoPoint(lat,lon),zoom,0.0,0.0)
            if(pose.valid()) {
                // The fallback is actually flat; a pending native angle must not block its valid camera acknowledgement.
                onPerspectiveChanged(0.0)
                settledCamera.value(pose)
            }
        }
    }
    var columnInRoot by remember { mutableStateOf(Offset.Zero) }
    var columnSize by remember { mutableStateOf(IntSize.Zero) }
    var canvasInRoot by remember { mutableStateOf(Offset.Zero) }
    val images = remember { mutableStateMapOf<Tile, ImageBitmap>() }
    var layerName by rememberSaveable { mutableStateOf(initialLayer.name) }
    var relief by rememberSaveable { mutableStateOf(initialLayer == MapLayer.IGN) }
    var contours by rememberSaveable { mutableStateOf(initialLayer == MapLayer.IGN) }
    var slopes by rememberSaveable { mutableStateOf(false) }
    var winter by rememberSaveable { mutableStateOf(false) }
    var themeNames by rememberSaveable { mutableStateOf(listOf<String>()) }
    val themes = themeNames.mapNotNull { n -> MapTheme.entries.firstOrNull { it.name == n } }.toSet()
    val fitnessJson = rememberFitnessParksJson(MapTheme.FITNESS in themes, lat, lon, zoom)
    var expanded by rememberSaveable {mutableStateOf(false)}
    var following by remember { mutableStateOf(false) }
    // Only the person's follow choice is restorable. Neither the fix, camera coordinates
    // nor permission/activation consent is saved with it.
    var followChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var northReset by remember { mutableIntStateOf(0) }
    val perspectiveControl = remember { NativeMapPerspectiveControl() }
    var firstCenter by remember { mutableStateOf(false) }
    var confirmExternalMap by remember { mutableStateOf(false) }
    var liveTilesDeferred by remember { mutableStateOf(false) }
    var attributionHeight by remember { mutableIntStateOf(0) }
    val liveFix = location.fix.takeIf { locationEnabled && location.status == OutdoorLocationStatus.ACTIVE &&
        location.permission != OutdoorLocationPermission.NONE && it?.valid()==true }
    fun feedback() { if(haptics)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val localMeasuredFraming=remember {OutdoorMeasuredFraming()}
    val measuredFraming=measuredFramingMemory ?: localMeasuredFraming
    fun freeCamera(retireMeasured:Boolean=true) {
        if(retireMeasured)measuredFraming.explicitViewport(frameMeasured,measuredFrameSourceId)
        following=false;followChoice=false;firstCenter=false;restoreAwaitingAck=false;cameraTarget.freeCamera()
    }
    fun recenter() {
        liveFix?.let { fix ->
            measuredFraming.explicitViewport(frameMeasured,measuredFrameSourceId)
            val requestedZoom=zoom.coerceAtLeast(if(location.permission==OutdoorLocationPermission.PRECISE)15.0 else 11.0)
            cameraTarget.recenter(fix.point,requestedZoom)
            zoom=requestedZoom
            firstCenter=false
            feedback()
        }
    }
    fun toggleFollowing() {
        following=!following
        followChoice=following
        if(following)recenter() else freeCamera()
    }
    LaunchedEffect(locationEnabled) {
        following=locationEnabled && followChoice!=false
        firstCenter=following
    }
    LaunchedEffect(liveFix,following) {
        if(following && liveFix!=null) {
            restoreAwaitingAck=false
            lat=liveFix.point.lat;lon=liveFix.point.lon
            if(firstCenter) {
                zoom=zoom.coerceAtLeast(if(location.permission==OutdoorLocationPermission.PRECISE)15.0 else 11.0)
                firstCenter=false
            }
        }
    }
    var selectedPlace by remember {mutableStateOf<OfflineMapFeature?>(null)}
    fun selectPlace(place:OfflineMapFeature) {
        selectedPlace=place
        if(haptics)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    fun inspect(point: GeoPoint) {
        mapInteraction.value()
        val places=offlineView?.features.orEmpty().filter {it.layer in offlinePoiLayers && it.geometry.contains("Point")}
        val place=places.minByOrNull {RouteMath.distance(point,it.paths.first().first())}
        val tolerance=156543.0*cos(Math.toRadians(point.lat))/2.0.pow(zoom)*40*density
        if(place!=null && RouteMath.distance(point,place.paths.first().first())<=tolerance)selectPlace(place)
        val nearest=route?.points?.minByOrNull { RouteMath.distance(point,it) } ?: return
        if(RouteMath.distance(point,nearest)<=tolerance) {
            if(haptics)haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            // Highlight an actual retained profile sample when one exists. Sparse relief
            // samples need not coincide with the nearest dense routing vertex.
            val profile=route?.let { r->when {
                r.elevationProfile.isNotEmpty()->r.elevationProfile
                r.elevationSegments.isNotEmpty()->r.elevationSegments.flatten()
                r.imported->RouteMath.segments(r).filter {it.size>1 && it.all {p->p.elevation!=null}}.take(10).flatMap {RouteMath.sampled(it)}
                else->emptyList()
            } }.orEmpty()
            inspectCallback.value(profile.minByOrNull {RouteMath.distance(nearest,it)} ?: nearest)
        }
    }
    var showAll by rememberSaveable { mutableStateOf(true) }
    var offlineSelected by rememberSaveable(route?.id) { mutableStateOf(offlineManifest!=null) }
    val center = GeoPoint(lat, lon)
    val (wx, wy) = world(center)
    val inset = coveredMapInset(
        columnSize.width, columnSize.height,
        (canvasInRoot.x - columnInRoot.x).roundToInt(),
        (canvasInRoot.y - columnInRoot.y).roundToInt(),
        pixels.width, pixels.height,
        paddingPx[0], paddingPx[1], paddingPx[2], paddingPx[3],
    )
    val focalX = inset.focalX(pixels.width)
    val focalY = inset.focalY(pixels.height)
    // A conservative circle includes rotated viewport corners; it never promises full local coverage from the centre alone.
    val visibleRadius = kotlin.math.hypot(
        maxOf(focalX - inset.left, pixels.width - inset.right - focalX).toDouble(),
        maxOf(focalY - inset.top, pixels.height - inset.bottom - focalY).toDouble()) /
        ((if (native) 512 else 256) * density * 2.0.pow(zoom))
    val coverageNorthWest = geographic(wx - visibleRadius, wy - visibleRadius)
    val coverageSouthEast = geographic(wx + visibleRadius, wy + visibleRadius)
    val coverageEnvelope = MapBounds(coverageNorthWest.lon, coverageSouthEast.lat, coverageSouthEast.lon, coverageNorthWest.lat)
    val viewportKnown = pixels.width > 1 && pixels.height > 1 && coverageEnvelope.valid()
    // L'état régional est observé une seule fois ; le choix hors ligne en dépend (lint StateFlowValueCalledInComposition).
    val atlas=regionalMaps?.state?.collectAsState()?.value ?: RegionalMapState()
    val local=offlineSelected && offlineManifest!=null && !atlas.enabled
    // Canvas fallback labels use the same bundled Noto faces, loaded off Main.
    val canvasLabelFonts = computed(context.applicationContext, local, native) {
        if (local && !native) NotoMapTypefaces.load(context) else null
    }.value
    val regionalSummary = atlas.regions.firstOrNull { it.slug == atlas.selected && it.presence == RegionalMapStore.Presence.READY }
    val regionalMinimumZoom = regionalSummary?.minZoom
    val regionalMaximumZoom = regionalSummary?.maxZoom
    val regionalReadableAtZoom = regionalMinimumZoom?.let { floor(zoom).toInt() >= it } == true
    val regionalFullyCoversView = viewportKnown && regionalReadableAtZoom && atlas.opened?.card?.bounds()?.contains(coverageEnvelope) == true
    val regionalOn=atlas.enabled && (!online || regionalFullyCoversView)
    val regional=atlas.opened?.takeIf { regionalOn && (it.card.covers(center) ||
        viewportKnown && it.card.bounds().intersects(coverageEnvelope)) }
    val regionalPath=regional?.file?.absolutePath
    val regionalAttribution=regional?.card?.attribution
    val storedCoverageHere = regionalPath != null || local && offlineManifest?.let { manifest ->
        OfflineMapGeometry.coverage(manifest).any { it.contains(GeoPoint(lat, lon)) } } == true
    // Relief 3D local : le module doit couvrir toute la vue (même règle que la source en ligne),
    // et l'URL ne change que quand la couverture change — le style n'est pas réinstallé au glissement.
    val demTerrain = if (viewportKnown) demModules?.covering(coverageEnvelope) else null
    val demTerrainTiles = demTerrain?.let {
        com.programmesport.regional.RegionalMapStyle.fileUrl(it.file.absolutePath) }
    val currentCoverage = regionalPath != null && regionalReadableAtZoom || local && storedCoverageHere
    SideEffect { onLocalCoverageChanged(storedCoverageHere) }
    LaunchedEffect(online, networkAvailable, lat, lon, atlas.regions, atlas.selected, atlas.enabled, atlas.busy, viewportKnown, coverageEnvelope) {
        if ((!online || !networkAvailable) && !atlas.busy) {
            val here = GeoPoint(lat, lon)
            val covering = atlas.regions.firstOrNull { region ->
                val card = region.card
                region.presence == RegionalMapStore.Presence.READY && card?.covers(here) == true &&
                    (!online || viewportKnown && card.bounds().contains(coverageEnvelope))
            }
            if (covering != null && (atlas.selected != covering.slug || !atlas.enabled)) regionalMaps?.select(covering.slug)
        }
    }
    var regionalLabels by remember {mutableStateOf<List<RegionalLabels.Label>>(emptyList())}
    val importRegional=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null)regionalMaps?.importDocument(uri)
    }
    LaunchedEffect(regionalPath,zoom.toInt(),lat,lon,atlas.revision) {
        regionalLabels=emptyList()
        val opened=regional ?: return@LaunchedEffect
        delay(180)
        val owner=currentCoroutineContext()
        regionalLabels=try {withContext(Dispatchers.IO) {
            RegionalLabels.visible(opened.archive,opened.card,zoom.toInt(),center=GeoPoint(lat,lon)) {owner.ensureActive()}
        }} catch(c:CancellationException) {throw c} catch(t:Throwable) {
            if(ScreenFailures.fatal(t))throw t;emptyList()
        }
    }
    LaunchedEffect(offlineManifest?.downloadedAt) { if(offlineManifest!=null)offlineSelected=true }
    val chosenLayer = MapLayer.valueOf(layerName)
    // Recette 19/11 : l'IGN ne couvre que la France. Centré à l'étranger, le fond Rando prend le plan OpenStreetMap
    // (monde entier) au lieu d'une carte vide et d'un message d'erreur ; il revient à l'IGN en France.
    val abroad = !com.programmesport.FranceCoverage.contains(lat, lon)
    val layer = if (chosenLayer == MapLayer.IGN && abroad) MapLayer.OSM else chosenLayer
    val ignOverlays = !abroad
    val layers =
        listOf(layer) +
            (if (relief && ignOverlays) listOf(MapLayer.RELIEF) else emptyList()) +
            (if (contours && ignOverlays) listOf(MapLayer.CONTOURS) else emptyList()) +
            (if (slopes && ignOverlays) listOf(MapLayer.SLOPES) else emptyList()) +
            (if (winter && ignOverlays) listOf(MapLayer.WINTER) else emptyList())
    var failed by remember { mutableStateOf(false) }
    val longPress = rememberUpdatedState(onLongPress)
    val selected = rememberUpdatedState(onPick)
    val targetKey = rememberUpdatedState(pickTarget)
    val editTargets = rememberUpdatedState(editableWaypoints)
    val moveTarget = rememberUpdatedState(onMoveWaypoint)
    var tappedPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var tappedOwner by remember { mutableStateOf<MapPointOwner?>(null) }
    SideEffect {
        if (tappedOwner?.available(pickTarget, onPick != null, editableWaypoints, onMoveWaypoint != null) == false) {
            tappedOwner = null; tappedPoint = null
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE || event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                tappedPoint = null; tappedOwner = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); tappedPoint=null; tappedOwner=null }
    }
    tappedPoint?.let { point -> NativeMapPointConfirmation({ tappedPoint = null; tappedOwner = null }, label=tappedOwner?.waypoint?.let { "${editableWaypoints.indexOf(it) + 1}. ${it.label}" }) {
        val held = tappedOwner
        tappedPoint = null; tappedOwner = null
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) && held?.available(pickTarget, selected.value != null, editTargets.value, moveTarget.value != null) == true) {
            if (held.waypoint != null) moveTarget.value?.invoke(held.waypoint.id, point)
            else selected.value?.invoke(point)
        }
    } }
    val tileZoom = floor(zoom).toInt()
    val tileSize = (256 * density * 2.0.pow(zoom - tileZoom)).toFloat()
    val count = 1 shl tileZoom
    val scale = tileSize * count
    val coverageAreas = if (regionalPath != null) listOf(requireNotNull(regional).card.bounds())
        else offlineManifest?.let(OfflineMapGeometry::coverage).orEmpty()
    val partialLocalCoverage = currentCoverage && (!coverageEnvelope.valid() || !OfflineMapGeometry.covers(coverageAreas, coverageEnvelope))
    val sx = wx * scale - focalX
    val sy = wy * scale - focalY
    val visible =
        remember(lat, lon, zoom, pixels, density, layers, inset) {
            buildList {
                for (mapLayer in layers) {
                    val z = rasterSourceZoom(zoom, density, mapLayer.minZoom, mapLayer.maxZoom) ?: continue
                    val layerCount = 1 shl z
                    val layerTileSize = scale / layerCount
                    for (x in
                        floor(sx / layerTileSize).toInt()..floor(
                                    (sx + pixels.width) / layerTileSize
                                )
                                .toInt()) for (y in
                        floor(sy / layerTileSize).toInt()..floor(
                                    (sy + pixels.height) / layerTileSize
                                )
                                .toInt()) if (
                        y in 0 until layerCount &&
                            x in 0 until layerCount &&
                            mapLayer.covers(x, y, z)
                    )
                        add(Tile(x, y, z, mapLayer))
                }
            }
        }
    fun fit(points: List<GeoPoint>) {
        if (pixels.width < 2 || pixels.height < 2) return
        val frameW = inset.usableWidth(pixels.width)
        val frameH = inset.usableHeight(pixels.height)
        if (frameW < 2 || frameH < 2) return
        if (points.isNotEmpty()) {
            restoreAwaitingAck=false
            val minLat = points.minOf { it.lat }
            val maxLat = points.maxOf { it.lat }
            val minLon = points.minOf { it.lon }
            val maxLon = points.maxOf { it.lon }
            lat = (minLat + maxLat) / 2
            lon = (minLon + maxLon) / 2
            val a = world(GeoPoint(minLat, minLon))
            val b = world(GeoPoint(maxLat, maxLon))
            val spanX = abs(a.first - b.first)
            val spanY = abs(a.second - b.second)
            val fitScale =
                min(
                    frameW / ((if(native)512 else 256) * density * spanX.coerceAtLeast(1e-10)),
                    frameH / ((if(native)512 else 256) * density * spanY.coerceAtLeast(1e-10)),
                )
            zoom = if (max(spanX, spanY) > 0) log2(.78 * fitScale).coerceIn(3.0, 17.0) else 15.0
            cameraTarget.expectViewport(zoom)
        }
    }
    fun framingPoints(all: Boolean): List<GeoPoint> {
        val planned = if (all && alternatives.isNotEmpty()) alternatives.flatMap { it.points } else route?.points.orEmpty()
        val recorded = measured.flatten() + measuredAnchors
        val base = if (planned.isNotEmpty()) planned else listOfNotNull(origin, venue)
        return if (recorded.isNotEmpty()) base + recorded else base
    }
    var pendingFit by remember { mutableStateOf(restoredCamera==null) }
    var initialFraming by remember { mutableStateOf(true) }
    var seenOrigin by remember { mutableStateOf(origin?.lat to origin?.lon) }
    var frameDeparture by remember { mutableStateOf(false) }
    LaunchedEffect(origin?.lat, origin?.lon, route?.id, venue) {
        if(initialFraming) {
            initialFraming=false
            // Recette S21+ (D4) : une vue restaurée (ex. une recherche « Nimègue ») primait sur une boucle déjà sélectionnée
            // ailleurs (Ceillac) : rien n'était cadré. La vue restaurée ne reste que si elle montre déjà le parcours.
            val shown = route?.points?.takeIf { it.isNotEmpty() }?.let { pts ->
                val c = restoredCamera?.center
                c != null && c.lat in (pts.minOf { it.lat } - .2)..(pts.maxOf { it.lat } + .2) &&
                    c.lon in (pts.minOf { it.lon } - .2)..(pts.maxOf { it.lon } + .2)
            } ?: true
            if(restoredCamera!=null && shown) {pendingFit=false;return@LaunchedEffect}
        }
        val key = origin?.lat to origin?.lon
        if (origin != null && key != seenOrigin) {
            // A newly retained departure must stay on screen. Follow would keep the
            // camera on the fix and the chosen point would look unsaved.
            seenOrigin = key
            freeCamera()
            frameDeparture = true
        }
        pendingFit = true
    }
    LaunchedEffect(pendingFit, pixels, frameDeparture, inset) {
        // Changing the host size (planner ↔ outing) preserves a manually chosen camera.
        // Once this fit is consumed, a later sheet height only moves the focal point.
        if (!pendingFit) return@LaunchedEffect
        if (pixels.width < 2 || pixels.height < 2) return@LaunchedEffect
        if (inset.usableWidth(pixels.width) < 2 || inset.usableHeight(pixels.height) < 2) return@LaunchedEffect
        if (frameDeparture || frameMeasured || !following || liveFix == null) fit(framingPoints(showAll))
        frameDeparture = false
        pendingFit = false
    }
    val measuredStart = measured.firstOrNull()?.firstOrNull() ?: measuredAnchors.firstOrNull()
    LaunchedEffect(frameMeasured,measuredFrameSourceId,measuredFraming.revision,
        measuredStart?.lat,measuredStart?.lon,measured,measuredAnchors) {
        val admitted=measuredFraming.canFrame(frameMeasured,measuredFrameSourceId)
        if(admitted && measuredStart!=null) {
            freeCamera(retireMeasured=false)
            pendingFit=true
        }
    }
    LaunchedEffect(inspectedPoint) {
        inspectedPoint?.takeUnless { locationEnabled }?.let { point->
            val at=world(point)
            val cameraScale=(if(native)512 else 256)*density*2.0.pow(zoom)
            if(abs(at.first-wx)*cameraScale>pixels.width*.4 || abs(at.second-wy)*cameraScale>pixels.height*.4) {
                lat=point.lat;lon=point.lon
            }
        }
    }
    LaunchedEffect(local,offlineManifest?.downloadedAt,lat,lon,zoom,pixels,inset) {
        if(local && !native && pixels.width>1 && pixels.height>1) {
            val viewLeft = inset.left.toDouble()
            val viewTop = inset.top.toDouble()
            val viewRight = (pixels.width - inset.right).toDouble()
            val viewBottom = (pixels.height - inset.bottom).toDouble()
            val nw=geographic((sx+viewLeft)/scale,(sy+viewTop)/scale)
            val se=geographic((sx+viewRight)/scale,(sy+viewBottom)/scale)
            val box=MapBounds(nw.lon,se.lat,se.lon,nw.lat)
            if(box.valid())onOfflineViewport(box)
        }
    }
    LaunchedEffect(visible, online, local, native,regionalOn,retryRequest) {
        if(native) { images.clear(); return@LaunchedEffect }
        if(local || regionalOn) { images.clear();return@LaunchedEffect }
        delay(250) // settle gestures before fetching only the actual viewport
        failed = false
        tilesLoading = online
        loadVisibleTiles(visible.filter { images[it] == null },
            fetch={ tile -> TileCache.bitmap(File(context.cacheDir, "map-tiles"), tile, online) },
            ready={ tile, bitmap -> if (bitmap != null) images[tile] = bitmap else failed = true })
        tilesLoading = false
        if (images.size > 100)
            images.keys
                .filter { it !in visible }
                .take(images.size - 80)
                .forEach { images.remove(it) }
    }
    val ink = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.surfaceContainer
    val outline = MaterialTheme.colorScheme.outlineVariant
    @Composable fun MapOptionsTop() {
        if (native) NativeMapPerspectiveOptions(perspectiveControl)
        // Trois fonds, comme les grandes applications de randonnée : Rando (IGN), Satellite (photos), Routes (vectoriel).
        MapBasePicker2027(if (local || regionalOn) null else layer) { choice ->
            layerName = choice.name;offlineSelected=false;regionalMaps?.disable();MapLoadCenter.retry();GuardedMapResources.reset()
        }
        // Recette S21+ (B1) : le fond Rando bascule sur OpenStreetMap hors de France ; on le dit.
        if (abroad && chosenLayer == MapLayer.IGN) Text("Hors de France, Rando affiche le plan OpenStreetMap : la carte IGN ne couvre que la France. Elle revient d'elle-même en France.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("map-abroad-base"))
        if(offlineManifest!=null)FilterChip(local,{offlineSelected=true;regionalMaps?.disable()},label={Text("Zone téléchargée · sans réseau")},modifier=Modifier.testTag("offline-map-choice"))
        if(regionalMaps!=null) {
            TextButton({importRegional.launch(arrayOf("*/*"))},enabled=!atlas.busy,modifier=Modifier.testTag("regional-map-import")) {Text("Ajouter une carte hors ligne")}
            Disclosure("Cartes hors ligne · ${atlas.regions.count {it.presence==RegionalMapStore.Presence.READY}}", tag="regional-map-management") {
            FilterChip(regionalOn,{if(regionalOn)regionalMaps.disable() else regionalMaps.enable()},
                label={Text("Utiliser une carte hors ligne")},modifier=Modifier.testTag("regional-map-choice"))
            if (onDownloadRegion != null && viewportKnown) {
                TextButton({ onDownloadRegion(coverageEnvelope) }, enabled = networkAvailable && !atlas.busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("regional-download-prepare-viewport")) { Text("Préparer la carte de la zone affichée") }
            }
            RegionalMapPreparation(GeoPoint(lat, lon), currentCoverage, networkAvailable) { importRegional.launch(arrayOf("*/*")) }
            if(atlas.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                if(!atlas.publishing)TextButton(regionalMaps::cancel) {Text("Annuler la lecture")}
            }
            atlas.regions.forEach {item->
                Column(Modifier.fillMaxWidth()) {
                    Text(item.card?.titleFr ?: item.slug,style=MaterialTheme.typography.titleSmall)
                    Text(when(item.presence) {
                        RegionalMapStore.Presence.READY->"Prête · ${(item.card!!.bytes/1024)} Kio · zooms ${item.minZoom} à ${item.maxZoom}"
                        RegionalMapStore.Presence.PARTIAL->"Import incomplet · indisponible"
                        RegionalMapStore.Presence.CORRUPT->"Archive corrompue · indisponible"
                        RegionalMapStore.Presence.ABSENT->"Archive absente"
                    })
                    item.card?.let {card->
                        Text("Couverture : ${card.west}, ${card.south} → ${card.east}, ${card.north} · ${card.dateDescriptionFr()}")
                        Text("${card.attribution} · ${card.license} · ${card.methodFr}",style=MaterialTheme.typography.bodySmall)
                    }
                    if(item.presence==RegionalMapStore.Presence.READY) {
                        TextButton({regionalMaps.select(item.slug)},enabled=!atlas.busy) {Text(if(atlas.selected==item.slug)"Région sélectionnée" else "Afficher cette région")}
                        TextButton({
                            regionalMaps.select(item.slug);freeCamera()
                            val card=item.card!!;lat=(card.north+card.south)/2;lon=(card.west+card.east)/2
                            zoom=(item.minZoom ?: 12).toDouble()+1
                        },enabled=!atlas.busy) {Text("Centrer sur la région")}
                    }
                    TextButton({regionalMaps.delete(item.slug)},enabled=!atlas.busy) {Text("Retirer cette archive")}
                }
            }
            Text("64 Mio par archive · 256 Mio et 20 zones partagés avec les cartes IGN. Une carte n’est pas un itinéraire hors ligne.",style=MaterialTheme.typography.bodySmall)
            RegionalDownloadNotice(atlas.message, atlas.error)
            }
        }
        if (alternatives.size > 1) {
            FilterChip(
                showAll,
                { showAll = !showAll },
                label = { Text("Afficher les ${alternatives.size} parcours") },
                modifier = Modifier.testTag("show-all-routes"),
            )
            TextButton(
                {
                    showAll = true
                    freeCamera()
                    fit(framingPoints(true))
                },
                modifier = Modifier.testTag("fit-all-routes"),
            ) {
                Text("Cadrer tous les parcours")
            }
        }

    }
    @Composable fun MapBackgroundControls() {
        if (!openingUnavailable && !liveTilesConsentNeeded && (!online || !networkAvailable) && (currentCoverage || onAllowLiveTiles != null)) {
                    MapBackgroundNotice(online, currentCoverage, networkAvailable, onAllowLiveTiles ?: {},
                        onDownloadRegion?.takeIf { viewportKnown }?.let { download -> { download(coverageEnvelope) } },
                        fundUnavailable = !tilesLoading && images.isEmpty() && fundLoad.received == 0 &&
                            (failed || fundFailed || nativeFailures > 0), partialCoverage = partialLocalCoverage,
                        minimumLocalZoom = regionalMinimumZoom?.takeIf { regionalPath != null && !regionalReadableAtZoom },
                        onZoomToLocal = regionalMinimumZoom?.takeIf { it in 3..18 }?.let { minimum -> { freeCamera(); zoom = minimum.toDouble() } },
                        enlargedFromZoom = regionalMaximumZoom?.takeIf { regionalPath != null && floor(zoom).toInt() > it },
                        checkingLocal = regionalPath != null && regionalSummary == null)
        }
    }
    @Composable fun MapOptionsBottom() {
        // Chantier « cartes téléchargeables » (20/11) : les régions détaillées, leurs modules et leur budget. Sous la carte : au-dessus, il
        // écrasait la carte à 0 px dans les hôtes de hauteur fixe (OutdoorMapControlsOwnershipTest).
        run {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            var downloadsOpen by remember { mutableStateOf(false) }
            OutlinedButton({ downloadsOpen = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("downloaded-maps-open")) { Text("Cartes téléchargées") }
            if (downloadsOpen) androidx.compose.ui.window.Dialog({ downloadsOpen = false },
                androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column {
                        TextButton({ downloadsOpen = false }, Modifier.padding(8.dp)) { Text("Fermer") }
                        DownloadedMaps2027(OsmModulesImpl.get(appContext), DemModulesImpl.get(appContext))
                    }
                }
            }
        }
        if(locationEnabled) {
            if (positionDiagnosticOffered(locationEnabled, diagnosticsEnabled)) TextButton({positionDiagnostic=true},Modifier.heightIn(min=48.dp).testTag("outdoor-position-diagnostic")) {Text("Diagnostic de position local")}
            Text(if(following) "Caméra en suivi · fais glisser la carte pour explorer librement" else "Carte libre · la position continue à s’actualiser",Modifier.testTag("outdoor-camera-mode"),style=MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick={recenter()},enabled=liveFix!=null,modifier=Modifier.weight(1f).testTag("outdoor-recenter")) {Text("Recentrer sur moi")}
                FilterChip(selected=following,onClick={toggleFollowing();feedback()},enabled=liveFix!=null,
                    label={Text("Suivre ma position")},modifier=Modifier.weight(1f).testTag("outdoor-camera-follow"))
            }
            Text("Point bleu : position Android. Le disque indique la précision fournie, pas une zone garantie.",style=MaterialTheme.typography.bodySmall)
        }
        if(confirmExternalMap)AlertDialog(onDismissRequest={confirmExternalMap=false},title={Text("Ouvrir la zone chez IGN ?")},
            text={Text("Le centre visible de la carte sera envoyé à cartes.gouv.fr. Il peut correspondre à ta position actuelle. Cette ouverture est facultative.")},
            confirmButton={TextButton({confirmExternalMap=false;uri.openUri(topo25ViewerUrl(GeoPoint(lat,lon),zoom))}) {Text("Ouvrir chez IGN")}},
            dismissButton={TextButton({confirmExternalMap=false}) {Text("Rester sur l’appareil")}})
        selectedPlace?.let {place->
            Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(place.name ?: place.nature ?: place.layer.label,style=MaterialTheme.typography.titleMedium)
                    Text(listOfNotNull(place.nature,place.altitudeM?.let {"${number(it)} m"},place.access).distinct().joinToString(" · "),style=MaterialTheme.typography.bodySmall)
                    Text("IGN · ${place.layer.label}",style=MaterialTheme.typography.labelSmall)
                    TextButton({selectedPlace=null}) {Text("Fermer le lieu sélectionné")}
                }
            }
        }
        inspectedPoint?.let {point->
            Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text("Point du tracé sélectionné",style=MaterialTheme.typography.labelLarge)
                    Text(point.elevation?.let {"${number(it)} m"} ?: "Altitude non renseignée",style=MaterialTheme.typography.headlineSmall)
                    Text("Un point conservé dans la source. Son détail apparaît dans le profil du parcours lorsqu’il est disponible.",style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        if(!local && !regionalOn) {
        // Recette 19/11 : sections et interrupteurs, comme les applis de terrain ; tout reste cumulable.
        fun flip(t: MapTheme) { themeNames = if (t in themes) themeNames - t.name else themeNames + t.name }
        MapLayerSection2027("Relief et topographie") {
            // Recette S21+ (B2) : hors de France, ces calques IGN sont coupés ; on le dit au lieu de laisser croire à une panne.
            if (abroad) Text("Hors de France : relief ombré, courbes, pentes et pistes d'hiver viennent de l'IGN et ne couvrent que la France. Ils restent coupés ici.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("map-abroad-overlays"))
            MapLayerRow2027("Relief ombré", OutdoorIcons2027.Mountain, relief, "layer-relief") { relief = !relief }
            MapLayerRow2027("Courbes de niveau", OutdoorIcons2027.Trace, contours, "layer-contours") { contours = !contours }
            MapLayerRow2027(MapLayer.SLOPES.title, SportIcons.Mountain, slopes, "layer-slopes") { slopes = !slopes }
        }
        MapLayerSection2027("Itinéraires") {
            listOf(MapTheme.HIKING, MapTheme.RUN, MapTheme.CYCLE, MapTheme.CYCLE_ROUTES, MapTheme.MTB, MapTheme.SKI).forEach { t ->
                MapLayerRow2027(t.titleFr, mapThemeIcon(t), t in themes, "layer-theme-${t.name.lowercase()}") { flip(t) }
            }
            MapLayerRow2027(MapLayer.WINTER.title, SportIcons.Mountain, winter, "layer-winter") { winter = !winter }
        }
        MapLayerSection2027("Points utiles") {
            MapTheme.entries.filter { it !in setOf(MapTheme.HIKING, MapTheme.RUN, MapTheme.CYCLE, MapTheme.CYCLE_ROUTES, MapTheme.MTB, MapTheme.SKI) }.forEach { t ->
                MapLayerRow2027(t.titleFr, mapThemeIcon(t), t in themes, "layer-theme-${t.name.lowercase()}") { flip(t) }
            }
        }
        // Recette 19/11 : ce que signifient les traits du fond, pour ne jamais deviner.
        if (layer == MapLayer.OSM || layer == MapLayer.PHOTO) MapLegend2027(dark = MaterialTheme.colorScheme.background.luminance() < .2f)
        if (contours && zoom < 6) Empty("Zoome avec + pour les courbes de niveau.")
        if (slopes)
            Empty(
                "Pentes du terrain : classes 30–35°, 35–40°, 40–45° et plus de 45°. Il ne s’agit pas du pourcentage de pente de ton parcours ni d’une prévision d’avalanche."
            )
        if (winter)
            Empty(
                "Traces de ski et de raquette publiées dans certaines zones alpines. Ailleurs, leur absence est normale. Vérifie les conditions et l’accès sur place."
            )
        if (winter && zoom < 6) Empty("Zoome avec + pour les traces hivernales.")
        }
        if (showAll && alternatives.size > 1)
            Empty(
                "Trait continu épais : parcours sélectionné. Pointillés : autres propositions. Sélectionne un parcours dans la liste pour la mettre en avant."
            )
        if(regionalOn) {
            if(!native)Text("Le rendu régional MapLibre n’est pas disponible dans cet environnement. L’archive reste conservée.")
            if(regionalPath==null) Text(if(atlas.opened==null) "Aucune région prête sélectionnée. Importe ou choisis une archive."
                else "Zone non téléchargée dans la région sélectionnée. Aucun chemin n’est inventé.",Modifier.testTag("regional-map-absent"))
            else {
                Text("${regional?.card?.titleFr} · hors ligne",Modifier.testTag("regional-map-active"))
                regionalAttribution?.let {Text(it,Modifier.testTag("regional-map-attribution"))}
                val info=atlas.regions.firstOrNull {it.slug==atlas.selected}
                Text("Zooms préparés ${info?.minZoom} à ${info?.maxZoom} ; agrandir au-delà n’ajoute aucun détail.")
                Text(RegionalAtlas.LIMITS_FR.first())
            }
        }
        if(local) {
            Text("Carte locale détaillée · zoom jusqu’à 18 · aucune requête réseau",Modifier.testTag("offline-map-active"))
            if(offlineView==null)Text("Chargement des détails locaux…")
            if(offlineView?.insideCoverage==false)Text("Une partie de la vue est hors de la zone téléchargée. Reviens à l’intérieur de la bordure ou zoome.",Modifier.testTag("offline-coverage"))
            if(offlineView?.limited==true)Text("Vue dense : certains objets ne sont pas affichés. Zoome pour charger leur détail.",Modifier.testTag("offline-view-limit"))
            offlineView?.message?.let { Text(it,color=MaterialTheme.colorScheme.error) }
            OfflinePoiDetails(offlineView) { place->
                freeCamera()
                selectPlace(place)
                val point=if(place.geometry.contains("Point"))place.paths.first().first() else
                    GeoPoint((place.bounds.north+place.bounds.south)/2,(place.bounds.west+place.bounds.east)/2)
                lat=point.lat;lon=point.lon;zoom=zoom.coerceAtLeast(15.0)
            }
        } else if (!online && !regionalOn)
            Text("Fond de carte en ligne désactivé. Le tracé reste disponible.")
        else if (failed || native && nativeFailures>0)
            Empty(
                "Certaines tuiles sont indisponibles. Le tracé ne change pas ; réessaye avec une connexion."
            )
        MapBackgroundControls()
        Disclosure("À propos de la carte", tag="map-about") {
        TextButton(
            {
                if(locationEnabled || privateViewport)confirmExternalMap=true
                else uri.openUri(topo25ViewerUrl(GeoPoint(lat, lon), zoom))
            },
            modifier = Modifier.testTag("open-topo25"),
        ) {
            Text("Topo 25 · ouvrir chez IGN ↗")
        }
        TextButton({uri.openUri(NativeMapCredits.primaryUrl(layer,native,local,regionalOn))},
            Modifier.heightIn(min=48.dp).testTag("map-provider-credits")) {
            Text(NativeMapCredits.primaryLabel(layer,native,local,regionalOn))
        }
        }
    }
    val controlsOwner = remember { Any() }
    DisposableEffect(controls) {
        controls?.attachOwner(controlsOwner)
        onDispose { controls?.detachOwner(controlsOwner) }
    }
    SideEffect {
        controls?.let { c ->
            if (!c.owns(controlsOwner)) return@let
            c.downloadAvailable = viewportKnown && onDownloadRegion != null
            c.prepareDownload = { if (c.owns(controlsOwner) && viewportKnown) onDownloadRegion?.invoke(coverageEnvelope) }
            c.following = following
            c.threeD = if (native && perspectiveControl.ready) perspectiveControl.threeD else null
            c.layer = if(regionalOn) "Région hors ligne" else if (local) "Zone téléchargée"
                else if(layer==MapLayer.OSM && !native)"OpenStreetMap · tuiles" else layer.title
            c.attribution = NativeMapCredits.text(layer,native,local,regionalOn,regionalAttribution,
                ignOverlay=relief || contours || slopes || winter,winter=winter,themes=themes)
            c.zoomIn = { if(c.owns(controlsOwner)) { freeCamera(); zoom=(zoom+1).coerceAtMost(18.0) } }
            c.zoomOut = { if(c.owns(controlsOwner)) { freeCamera(); zoom=(zoom-1).coerceAtLeast(3.0) } }
            c.locate = { if(c.owns(controlsOwner)) toggleFollowing() }
            c.resetNorth = { if(c.owns(controlsOwner)) { restoreAwaitingAck=false; northReset++ } }
            c.toggle3D = { if(c.owns(controlsOwner) && perspectiveControl.ready) perspectiveControl.select(!perspectiveControl.threeD) }
            c.centerOn = { point -> if(c.owns(controlsOwner) && point.valid()) {
                pendingFit=false
                frameDeparture=false
                freeCamera()
                val requestedZoom=c.nextCenterZoom?.also { c.nextCenterZoom=null } ?: zoom.coerceAtLeast(13.0)
                cameraTarget.recenter(point,requestedZoom)
                zoom=requestedZoom
            } }
            c.markCenterReady(controlsOwner)
        }
    }
    if (bare && controls?.options == true) {
        ModalBottomSheet(onDismissRequest = { controls.options=false }, sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("Fonds et calques", style=MaterialTheme.typography.titleLarge)
                MapOptionsTop()
                optionsExtra()
                MapOptionsBottom()
            }
        }
    }
    Column(modifier.onGloballyPositioned {
        columnInRoot = it.positionInRoot()
        columnSize = it.size
    }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!compact && !bare) MapOptionsTop()
        Box(Modifier.fillMaxWidth().then(if (compact || bare) Modifier.weight(1f) else Modifier.height(if(expanded)620.dp else 380.dp)).then(if (bare) Modifier else Modifier.clip(RoundedCornerShape(28.dp))).testTag("route-map").onGloballyPositioned { canvasInRoot = it.positionInRoot() }) {
            if(native) MapLibreRouteRenderer(center,zoom,layers,online,route,alternatives,showAll,origin,venue,
                local,offlineView,offlineManifest,inspectedPoint,
                onCamera={at,z->
                    // MapLibre also emits idle when an old transition is cancelled. In follow
                    // mode the accepted fix owns the target; feeding an old idle target back
                    // would rewind it and restart the animation. Gestures free the camera first.
                    cameraTarget.rendererIdle(at,z,following && liveFix != null) { zoom=it }
                },
                onViewport=onOfflineViewport,onPick=onPick,onInspect=::inspect,onLongPress=onLongPress,
                pickTarget=pickTarget,editableWaypoints=editableWaypoints,onMoveWaypoint=onMoveWaypoint,
                modifier=Modifier.fillMaxSize().onSizeChanged {pixels=it},
                liveFix=liveFix,locationEnabled=locationEnabled,following=following,onUserGesture={
                    pendingFit=false;frameDeparture=false
                    mapInteraction.value();freeCamera()
                },positionProbe=positionProbe,
                communeOutlineJson=communeOutlineJson,ghostPoint=ghostPoint,themes=themes,fitnessJson=fitnessJson,searchPlacePoint=searchPlacePoint,searchPlaceLabelFr=searchPlaceLabelFr,onSearchPlaceTap=onSearchPlaceTap,
                onPoiTap={ poi -> controls?.takeIf { it.owns(controlsOwner) }?.tappedPoi =
                    liveFix?.point?.let { from -> poi.copy(distanceM = com.programmesport.RouteMath.distance(from, poi.point)) } ?: poi },
                cameraPadding=inset, externalChrome=bare, northReset=northReset, onBearing={ controls?.bearing=it }, cameraRequest=cameraTarget.request,
                measured=measured, measuredAnchors=measuredAnchors,
                regionalMode=regionalOn, regionalFile=regionalPath?.let(::File), regionalAttribution=regionalAttribution,
                regionalTypedLabels=regionalLabels, retryRequest=retryRequest, onLoading={tilesLoading=it},
                initialCamera=restoredCamera, creationProbe=creationProbe, onOpeningUnavailable={openingUnavailable=it},
                perspectiveControl=perspectiveControl, onPerspectiveRequest={restoreAwaitingAck=false},
                onPerspectiveChanged=onPerspectiveChanged,
                terrainDemTiles=demTerrainTiles, terrainDemTilesMaxZoom=demTerrain?.maxZoom ?: 14,
                onCameraSnapshot=snapshot@{pose ->
                    val initial=restoredCamera
                    if(cameraTarget.request>0L)restoreAwaitingAck=false // a newer explicit recenter owns the view
                    if(restoreAwaitingAck && initial!=null) {
                        if(abs(pose.center.lat-initial.center.lat)>1e-7 || abs(pose.center.lon-initial.center.lon)>1e-7 ||
                            abs(pose.zoom-initial.zoom)>1e-7 || abs(pose.bearing-initial.bearing)>1e-7 || abs(pose.tilt-initial.tilt)>1e-7)
                            return@snapshot
                        restoreAwaitingAck=false
                    }
                    val gpsOwnsTarget=following && liveFix!=null
                    val accepted=cameraTarget.rendererIdle(pose.center,pose.zoom,gpsOwnsTarget) {zoom=it}
                    val followsCurrentTarget=gpsOwnsTarget && abs(pose.center.lat-lat)<=1e-7 &&
                        abs(pose.center.lon-lon)<=1e-7 && abs(pose.zoom-zoom)<=1e-7
                    if(pose.valid() && (accepted || followsCurrentTarget))settledCamera.value(pose)
                })
            else Canvas(
                Modifier.fillMaxSize()
                    .clipToBounds()
                    .testTag("map-gestures")
                    .onSizeChanged { pixels = it }
                    .semantics {
                        contentDescription =
                            "Carte Outdoor. ${route?.name ?: "Choisis un point de départ"}. ${if (showAll && alternatives.isNotEmpty()) alternatives.size else if (route != null) 1 else 0} parcours affichés." +
                                if (measured.any { it.size >= 2 }) " Trace mesurée." else ""
                        customActions = if (onPick == null && onMoveWaypoint != null) editableWaypoints.map { stop ->
                            CustomAccessibilityAction("Déplacer ${stop.label} au centre de la carte") {
                                tappedOwner = MapPointOwner(pickTarget, stop); tappedPoint = GeoPoint(lat, lon); true
                            }
                        } else emptyList()
                        stateDescription = "Zoom %.2f".format(java.util.Locale.ROOT, zoom) +
                            if(locationEnabled) " · ${if(liveFix==null) "Position indisponible" else "Position live"} · ${if(following) "Caméra en suivi" else "Carte libre"}" else " · Localisation inactive"
                    }
                    .pointerInput(density, inset.left, inset.top, inset.right, inset.bottom) {
                        detectTransformGestures(panZoomLock = true) { centroid, pan, factor, _ ->
                            pendingFit=false;frameDeparture=false
                            mapInteraction.value()
                            freeCamera()
                            // Keep the geographic point under the fingers fixed while zooming.
                            // Stable keys prevent cancelling an ongoing two-finger gesture.
                            val w = world(GeoPoint(lat, lon))
                            val oldScale = 256 * density * 2.0.pow(zoom)
                            val nextZoom = (zoom + log2(factor.toDouble())).coerceIn(3.0, 18.0)
                            val newScale = 256 * density * 2.0.pow(nextZoom)
                            val dx = centroid.x - inset.focalX(pixels.width)
                            val dy = centroid.y - inset.focalY(pixels.height)
                            val c =
                                geographic(
                                    w.first + dx / oldScale - (dx + pan.x) / newScale,
                                    w.second + dy / oldScale - (dy + pan.y) / newScale,
                                )
                            zoom = nextZoom
                            lat = c.lat
                            lon = c.lon
                        }
                    }
                    .pointerInput(density, inset.left, inset.top, inset.right, inset.bottom) {
                        detectTapGestures(
                            onLongPress = { off ->
                                mapInteraction.value()
                                if (selected.value == null) {
                                    val w = world(GeoPoint(lat, lon))
                                    val scale = 256 * density * 2.0.pow(zoom)
                                    val point = geographic(w.first + (off.x - inset.focalX(pixels.width)) / scale,
                                        w.second + (off.y - inset.focalY(pixels.height)) / scale)
                                    if (point.valid()) longPress.value?.invoke(point)
                                }
                            },
                            onTap = { off ->
                                val pick=selected.value
                                run {
                                    val w = world(GeoPoint(lat, lon))
                                    val s = 256 * density * 2.0.pow(zoom)
                                    val p =
                                        geographic(
                                            w.first + (off.x - inset.focalX(pixels.width)) / s,
                                            w.second + (off.y - inset.focalY(pixels.height)) / s,
                                        )
                                    if(pick!=null) { tappedOwner=MapPointOwner(targetKey.value); tappedPoint=p } else inspect(p)
                                }
                            }
                        )
                    }
            ) {
                clipRect {
                    drawRect(Color(0xFFF0EEE5))
                    for (t in if(local)emptyList() else visible) {
                        val renderedTileSize = scale / (1 shl t.z)
                        val x = (t.x * renderedTileSize - sx).toFloat()
                        val y = (t.y * renderedTileSize - sy).toFloat()
                        val image = images[t]
                        if (image != null)
                            drawImage(
                                image,
                                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                                dstSize =
                                    IntSize(renderedTileSize.ceilInt(), renderedTileSize.ceilInt()),
                                filterQuality = FilterQuality.Medium,
                                alpha = if (t.layer == MapLayer.RELIEF) .32f else 1f,
                            )
                        else
                            drawRect(
                                outline.copy(alpha = .35f),
                                Offset(x, y),
                                androidx.compose.ui.geometry.Size(
                                    renderedTileSize,
                                    renderedTileSize,
                                ),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1f),
                            )
                    }
                    fun position(point: GeoPoint): Offset {
                        val w = world(point)
                        return Offset(
                            (w.first * scale - sx).toFloat(),
                            (w.second * scale - sy).toFloat(),
                        )
                    }
                    if(local) {
                        // Match the marker circles drawn below in this exact Canvas projection.
                        // Accuracy disks are uncertainty, not a reason to remove an entire area's names.
                        val labelMarkers=buildList<androidx.compose.ui.geometry.Rect> {
                            fun marker(point:GeoPoint?,radius:Float) {
                                point?.takeIf {it.valid()}?.let {p ->
                                    val at=position(p);val r=(radius+3)*density
                                    add(androidx.compose.ui.geometry.Rect(at.x-r,at.y-r,at.x+r,at.y+r))
                                }
                            }
                            marker(liveFix?.point,11f);marker(searchPlacePoint,10f)
                            marker(origin,10f);marker(venue,10f);marker(tappedPoint ?: inspectedPoint,15f)
                            (if(onMoveWaypoint!=null)editableWaypoints else route?.waypoints.orEmpty()).forEach {marker(it.point,5f)}
                        }
                        drawOfflineFeatures(offlineView?.features.orEmpty(),::position,density,zoom,canvasLabelFonts,labelMarkers)
                        offlineManifest?.let(OfflineMapGeometry::coverage)?.forEach { b->
                            val path=Path().apply {
                                listOf(GeoPoint(b.south,b.west),GeoPoint(b.north,b.west),GeoPoint(b.north,b.east),GeoPoint(b.south,b.east)).forEachIndexed { i,p->
                                    val pt=position(p);if(i==0)moveTo(pt.x,pt.y) else lineTo(pt.x,pt.y)
                                };close()
                            }
                            drawPath(path,Color(0xFF7B4AA0),style=androidx.compose.ui.graphics.drawscope.Stroke(2*density,pathEffect=PathEffect.dashPathEffect(floatArrayOf(6*density,4*density))))
                        }
                    }
                    fun drawRoute(r: RunningRoute, selected: Boolean) {
                        val path = Path()
                        RouteMath.segments(r).forEach { segment ->
                            segment.forEachIndexed { i, p ->
                                val at = position(p)
                                if (i == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
                            }
                        }
                        if(selected)drawPath(path,fallbackRouteInk.copy(alpha=.25f),style=androidx.compose.ui.graphics.drawscope.Stroke(14*density,cap=StrokeCap.Round,join=StrokeJoin.Round))
                        drawPath(
                            path,
                            if (selected) fallbackTraceContour else Color(0xFFFFFDF7),
                            style =
                                androidx.compose.ui.graphics.drawscope.Stroke(
                                    (if (selected) com.programmesport.map.RouteOverlayStyle.haloWidth(4f) else 4f) * density
                                ),
                        )
                        drawPath(
                            path,
                            if (selected) fallbackRouteInk else Color(0xFF8C8198),
                            style =
                                androidx.compose.ui.graphics.drawscope.Stroke(
                                    (if (selected) 4f else 2.5f) * density,
                                    cap=StrokeCap.Round,join=StrokeJoin.Round,
                                    pathEffect =
                                        if (selected) null
                                        else
                                            PathEffect.dashPathEffect(
                                                floatArrayOf(8 * density, 5 * density)
                                            ),
                                ),
                        )
                    }
                    if (showAll)
                        alternatives.filter { it.id != route?.id }.forEach { drawRoute(it, false) }
                    route?.let { drawRoute(it, true) }
                    run {
                        val path = Path()
                        com.programmesport.outing.MeasuredTrace.strokes(measured).forEach { stroke ->
                            val at = position(GeoPoint(stroke.lat, stroke.lon))
                            if (stroke.pen == com.programmesport.outing.MeasuredTrace.Pen.MOVE) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
                        }
                        if (measured.any { it.size >= 2 }) {
                            drawPath(path, fallbackTraceContour, style = androidx.compose.ui.graphics.drawscope.Stroke(com.programmesport.map.RouteOverlayStyle.haloWidth(4.5f) * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawPath(path, fallbackMeasuredInk, style = androidx.compose.ui.graphics.drawscope.Stroke(4.5f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        if (measured.none { it.size >= 2 }) measuredAnchors.forEach { point ->
                            drawCircle(Color.White, 8 * density, position(point))
                            drawCircle(Color(0xFF0E7C66), 5 * density, position(point))
                        }
                    }
                    (tappedPoint ?: inspectedPoint)?.let { point->
                        drawCircle(Color(0xFF7051CA).copy(alpha=.22f),15*density,position(point))
                        drawCircle(Color.White,9*density,position(point));drawCircle(Color(0xFF7051CA),6*density,position(point))
                    }
                    (if(onMoveWaypoint != null) editableWaypoints else route?.waypoints.orEmpty()).forEach {point->drawCircle(Color.White,5*density,position(point.point));drawCircle(Color(0xFF7051CA),3*density,position(point.point))}
                    origin?.let {
                        drawCircle(Color.White, 10 * density, position(it))
                        drawCircle(ink, 7 * density, position(it))
                    }
                    venue?.let {
                        drawCircle(Color.White, 10 * density, position(it))
                        drawCircle(Color(0xFFB75520), 7 * density, position(it))
                    }
                    liveFix?.let { fix ->
                        val at=position(fix.point)
                        fix.accuracyM?.let { accuracy ->
                            val radius=(accuracy/(156543.03392*cos(Math.toRadians(fix.point.lat)))*density*2.0.pow(zoom)).toFloat()
                            drawCircle(Color(0xFF267BC4).copy(alpha=.18f),radius,at)
                            drawCircle(Color(0xFF267BC4).copy(alpha=.5f),radius,at,style=Stroke(density))
                        }
                        drawCircle(Color(0xFF267BC4).copy(alpha=.18f),11*density,at)
                        drawCircle(Color.White,8*density,at);drawCircle(Color(0xFF267BC4),6*density,at)
                    }
                }
            }
            // The fallback uses the same geographic projection as its map, never a fixed screen pin.
            if (!native) searchPlacePoint?.takeIf { it.valid() }?.let { point ->
                val world = world(point)
                val x = (world.first * scale - sx).toFloat()
                val y = (world.second * scale - sy).toFloat()
                val touchRadius = 24 * density
                if (x in 0f..pixels.width.toFloat() && y in 0f..pixels.height.toFloat()) {
                    Box(Modifier.offset { IntOffset((x-touchRadius).roundToInt(), (y-touchRadius).roundToInt()) }
                        .size(48.dp).testTag("outdoor-search-marker")
                        .semantics { contentDescription = "Afficher la fiche de $searchPlaceLabelFr" }
                        .clickable(onClick=onSearchPlaceTap), contentAlignment=Alignment.Center) {
                        Canvas(Modifier.size(20.dp)) {
                            drawCircle(Color.White)
                            drawCircle(Color(0xFF7051CA), radius=size.minDimension*.35f)
                        }
                    }
                }
            }
            if (!openingUnavailable && liveTilesConsentNeeded && !liveTilesDeferred && onConsentLiveTiles!=null) {
                Surface(Modifier.align(Alignment.TopCenter).padding(top=80.dp,start=56.dp,end=56.dp),shape=RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Afficher la carte autour de toi ? Elle se charge depuis internet.")
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            TextButton(onConsentLiveTiles,Modifier.testTag("map-private-consent-allow")) {Text("Autoriser")}
                            TextButton({liveTilesDeferred=true},Modifier.testTag("map-private-consent-later")) {Text("Plus tard")}
                        }
                    }
                }
            }
            if (!openingUnavailable && online && networkAvailable && !local && !regionalOn && (tilesLoading || failed || fundFailed || native && nativeFailures>0)) {
                Surface(Modifier.align(Alignment.TopCenter).padding(top=80.dp,start=56.dp,end=56.dp),
                    shape=RoundedCornerShape(16.dp), color=MaterialTheme.colorScheme.surface.copy(alpha=.96f)) {
                    MapLoadStatus(online, tilesLoading, failed || native && nativeFailures>0,
                        if(native) fundLoad else MapLoadSnapshot(),
                        provider = if (layer == MapLayer.OSM) TileProvider.OPEN_FREE_MAP else TileProvider.IGN,
                        useIgn = { layerName=MapLayer.IGN.name;offlineSelected=false;regionalMaps?.disable()
                            failed=false;GuardedMapResources.reset();MapLoadCenter.retry();retryRequest++ }) {
                        failed=false;GuardedMapResources.reset();tilesLoading=true
                        if(native) MapLoadCenter.retry() else retryRequest++
                    }
                }
            }
            if (!openingUnavailable && !networkAvailable) Surface(
                Modifier.align(Alignment.TopStart).padding(top=80.dp,start=12.dp).testTag("map-offline-badge"),
                shape=RoundedCornerShape(50.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.96f)) {
                Text("Hors ligne",Modifier.padding(horizontal=12.dp,vertical=6.dp),style=MaterialTheme.typography.labelMedium)
            }
            if ((route?.points?.size ?: 0)>=2 || measured.any {it.size>=2}) {
                if (bare || attributionHeight>0) Text(if(route?.closed==true) "● Départ / retour" else "● Départ · ○ Arrivée",
                    Modifier.align(Alignment.BottomStart).padding(start=12.dp,
                        bottom=12.dp+(if(bare)contentPadding.calculateBottomPadding() else (attributionHeight/density).dp))
                        .testTag("map-route-legend"),style=MaterialTheme.typography.labelSmall)
            }
            if (!bare) {
            if (!compact) Surface(Modifier.align(Alignment.TopStart).padding(12.dp),shape=RoundedCornerShape(50.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.92f)) {
                TextButton({expanded=!expanded},modifier=Modifier.testTag("map-expand")) {Text(if(expanded)"Réduire" else "Agrandir")}
            }
            Column(Modifier.align(Alignment.TopEnd).padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                FilledTonalButton({freeCamera();fit(framingPoints(showAll));feedback()},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).testTag("map-fit-route")
                    .semantics {contentDescription="Recentrer sur les parcours affichés"}) { Text("⌖") }
                FilledTonalButton(
                    { freeCamera(); zoom = (zoom + 1).coerceAtMost(18.0) },
                    Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("+")
                }
                FilledTonalButton(
                    { freeCamera(); zoom = (zoom - 1).coerceAtLeast(3.0) },
                    Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("−")
                }
            }
            Box(Modifier.align(Alignment.BottomStart).onSizeChanged {attributionHeight=it.height}.testTag("map-inline-attribution")) {
                OutdoorAttribution2027(
                    NativeMapCredits.text(layer,native,local,regionalOn,regionalAttribution,
                        ignOverlay=relief || contours || slopes || winter,winter=winter,themes=themes))
            }
            }
        }
        if (!compact && !bare) MapOptionsBottom()

    }
}

private fun Float.ceilInt() = ceil(toDouble()).toInt()

fun topo25ViewerUrl(center: GeoPoint, zoom: Double): String {
    require(center.valid() && zoom.isFinite())
    return "https://cartes.gouv.fr/explorer-les-cartes?" +
        RouteMath.query(
            linkedMapOf(
                "c" to "${center.lon},${center.lat}",
                "z" to floor(zoom).toInt().coerceIn(3, 18).toString(),
                "l" to "GEOGRAPHICALGRIDSYSTEMS.MAPS.SCAN25TOUR\$GEOPORTAIL:OGC:WMTS(1;1;1;0)",
                "permalink" to "yes",
            )
        )
}
