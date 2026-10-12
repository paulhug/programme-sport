package com.programmesport.adaptive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.BodyLocation

/** Original anatomical vector atlas. Hit targets use the canonical location/side coordinates. */
@Composable
fun BodyMap(zone: String, side: String, initialView: String?, formFields: Boolean = true, select: (BodyLocation.Spot) -> Unit) {
    var view by rememberSaveable { mutableStateOf(initialView ?: BodyLocation.preferredView(zone)) }
    var detailed by rememberSaveable { mutableStateOf(zone in BodyLocation.detailedZones) }
    LaunchedEffect(zone, initialView) {
        if (zone.isNotBlank()) {
            detailed = zone in BodyLocation.detailedZones
            view = initialView ?: BodyLocation.preferredView(zone)
        }
    }
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val motion = rememberSportMotion()
    val emphasis by animateFloatAsState(if (zone.isNotBlank()) 1f else 0f,
        if (motion) tween(240) else snap(), label = "body-zone-emphasis")
    fun feedback() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val figureHeight = if (detailed) 560.dp else 460.dp
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Votre corps, précisément", style = MaterialTheme.typography.titleLarge)
        Text("Localisez une sensation. Retrouvez les mêmes repères à chaque visite.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!detailed, { feedback(); detailed = false }, label = { Text("Zones générales") }, modifier = Modifier.testTag("body-layer-general"))
            FilterChip(detailed, { feedback(); detailed = true }, label = { Text("Zones détaillées") }, modifier = Modifier.testTag("body-layer-detailed"))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BodyLocation.views.forEach { (id, label) ->
                FilterChip(view == id, { feedback(); view = id }, label = { Text(label) }, modifier = Modifier.testTag("body-view-$id"))
            }
        }
        Text(if (formFields) "Touchez une zone, puis vérifiez votre côté dans les champs. La liste permet de préciser toute autre localisation."
            else "Touchez une zone pour la sélectionner. Les côtés indiqués sont les vôtres.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val colors = MaterialTheme.colorScheme
        val dark = colors.surface.luminance() < .2f
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (view == "front") "Votre droite" else "Votre gauche", style = MaterialTheme.typography.labelMedium)
                    Text(if (view == "front") "Votre gauche" else "Votre droite", style = MaterialTheme.typography.labelMedium)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().height(figureHeight).testTag("body-map")) {
                    Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                        drawBodyAtlas(view, zone, side, colors.primary, colors.onSurface, dark, emphasis)
                    }
                    BodyLocation.spots(view).filter { (it.zone in BodyLocation.detailedZones) == detailed }.forEach { spot ->
                        val chosen = zone == spot.zone && (side == spot.side || side == "bilateral" && spot.side != "central")
                        Box(Modifier.offset(x = maxWidth * spot.x - 24.dp, y = figureHeight * spot.y - 24.dp)
                            .size(48.dp).testTag("body-${spot.id}")
                            .semantics { contentDescription = spot.label; selected = chosen }
                            .clickable(role = Role.Button) { feedback(); select(spot) }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (chosen) 24.dp else 13.dp)
                                .background(if (chosen) colors.primary else colors.surface.copy(alpha = .90f), CircleShape)
                                .border(if (chosen) 3.dp else 1.5.dp, if (chosen) colors.onPrimary.copy(alpha = .7f) else colors.primary.copy(alpha = .85f), CircleShape))
                        }
                    }
                }
                Text("Repères anatomiques · vue ${if (view == "front") "avant" else "arrière"}",
                    Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        if (zone in BodyLocation.zones && side in BodyLocation.sides)
            Text("Sélection : ${BodyLocation.zones[zone]} · ${BodyLocation.sides[side]}", Modifier.testTag("body-selection"), style = MaterialTheme.typography.titleSmall)
        else Text("Aucune zone ni aucun côté ne sont présélectionnés.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Curved skin contours and muscle planes rather than a skeleton made from rounded lines. */
private fun DrawScope.drawBodyAtlas(view: String, zone: String, selectedSide: String, accent: Color, ink: Color, dark: Boolean, emphasis: Float) {
    fun at(x: Float, y: Float) = Offset(x * size.width, y * size.height)
    val skin = if (dark) Color(0xFF748A9E) else Color(0xFFD8E4ED)
    val light = if (dark) Color(0xFFAAC0CB) else Color(0xFFF1F6FA)
    val shadow = if (dark) Color(0xFF536779) else Color(0xFFAEBECF)
    val muscle = if (dark) Color(0xFFAEA3CF) else Color(0xFFC0B5DD)
    val contour = ink.copy(alpha = if (dark) .24f else .27f)
    val lineWidth = size.width * .003f
    fun shape(mirror: Boolean = false, block: AtlasPath.() -> Unit): Path = AtlasPath(size.width, size.height, mirror).apply(block).path
    fun skinPath(path: Path) {
        drawPath(path, Brush.linearGradient(listOf(light, skin, shadow), at(.27f, .15f), at(.73f, .86f)))
        drawPath(path, contour, style = Stroke(lineWidth))
    }
    fun plane(path: Path, color: Color = muscle) {
        drawPath(path, color.copy(alpha = if (dark) .35f else .42f))
        drawPath(path, contour.copy(alpha = .18f), style = Stroke(lineWidth * .7f))
    }
    fun selected(path: Path, matches: String, mirror: Boolean = false, central: Boolean = false) {
        val canonicalSide = if ((view == "front") != mirror) "gauche" else "droit"
        if (zone == matches && (central || selectedSide == canonicalSide || selectedSide == "bilateral")) {
            drawPath(path, accent.copy(alpha = .28f * emphasis))
            drawPath(path, accent.copy(alpha = .7f * emphasis), style = Stroke(lineWidth * 1.5f))
        }
    }
    // Halo and floor ground the figure while leaving the touch markers legible.
    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .07f), Color.Transparent), at(.5f, .43f), size.height * .4f),
        size.height * .4f, at(.5f, .43f))
    drawOval(ink.copy(alpha = .06f), at(.31f, .972f), Size(size.width * .38f, size.height * .017f))
    // Head: temples, cheeks and chin. Neck blends into the trapezius/shoulder plane.
    skinPath(shape {
        m(.50f,.025f); c(.445f,.025f,.427f,.052f,.432f,.092f)
        c(.436f,.126f,.452f,.143f,.475f,.149f); l(.475f,.176f)
        c(.452f,.19f,.399f,.185f,.344f,.212f); l(.656f,.212f)
        c(.601f,.185f,.548f,.19f,.525f,.176f); l(.525f,.149f)
        c(.548f,.143f,.564f,.126f,.568f,.092f); c(.573f,.052f,.555f,.025f,.50f,.025f); close()
    })
    drawOval(shadow.copy(alpha = .45f), at(.426f,.079f), Size(size.width*.014f,size.height*.031f))
    drawOval(shadow.copy(alpha = .45f), at(.56f,.079f), Size(size.width*.014f,size.height*.031f))
    if (view == "front") {
        drawLine(contour, at(.473f,.092f), at(.478f,.092f),lineWidth,StrokeCap.Round)
        drawLine(contour, at(.522f,.092f), at(.527f,.092f),lineWidth,StrokeCap.Round)
        drawLine(contour.copy(alpha=.20f),at(.486f,.127f),at(.514f,.127f),lineWidth,StrokeCap.Round)
    }
    val torso = shape {
        m(.35f,.207f); c(.395f,.19f,.445f,.195f,.50f,.204f)
        c(.555f,.195f,.605f,.19f,.65f,.207f); c(.696f,.242f,.667f,.324f,.62f,.37f)
        c(.607f,.402f,.594f,.434f,.599f,.466f); c(.608f,.494f,.644f,.518f,.653f,.556f)
        c(.632f,.58f,.57f,.587f,.50f,.581f); c(.43f,.587f,.368f,.58f,.347f,.556f)
        c(.356f,.518f,.392f,.494f,.401f,.466f); c(.406f,.434f,.393f,.402f,.38f,.37f)
        c(.333f,.324f,.304f,.242f,.35f,.207f); close()
    }
    skinPath(torso)
    for (mirrored in listOf(false,true)) {
        val arm = shape(mirrored) {
            m(.641f,.21f); c(.687f,.195f,.727f,.21f,.742f,.241f)
            c(.765f,.268f,.794f,.305f,.799f,.348f); c(.800f,.36f,.796f,.377f,.800f,.39f)
            c(.824f,.432f,.84f,.48f,.833f,.514f); l(.844f,.539f)
            c(.854f,.552f,.854f,.572f,.843f,.580f); c(.834f,.589f,.824f,.578f,.817f,.567f)
            c(.818f,.59f,.805f,.587f,.797f,.565f); l(.784f,.538f)
            c(.781f,.501f,.768f,.471f,.749f,.435f); c(.738f,.416f,.732f,.403f,.731f,.384f)
            c(.707f,.358f,.688f,.333f,.672f,.307f); c(.65f,.278f,.631f,.245f,.641f,.21f); close()
        }
        skinPath(arm)
        val shoulder = shape(mirrored) { m(.65f,.214f); c(.694f,.202f,.724f,.216f,.740f,.242f); c(.750f,.266f,.724f,.284f,.696f,.286f); c(.674f,.266f,.653f,.242f,.65f,.214f); close() }
        plane(shoulder); selected(shoulder,"epaule",mirrored)
        val upperArm = shape(mirrored) { m(.697f,.279f); c(.738f,.265f,.777f,.319f,.782f,.357f); c(.781f,.372f,.767f,.379f,.754f,.367f); c(.739f,.34f,.713f,.306f,.697f,.279f); close() }
        plane(upperArm); selected(upperArm,"bras",mirrored)
        val forearm = shape(mirrored) { m(.775f,.395f); c(.803f,.423f,.821f,.466f,.82f,.514f); l(.799f,.525f); c(.791f,.484f,.762f,.438f,.755f,.413f); c(.752f,.399f,.760f,.392f,.775f,.395f); close() }
        plane(forearm); selected(forearm,"avant_bras",mirrored)
        val leg = shape(mirrored) {
            m(.515f,.552f); c(.55f,.52f,.62f,.527f,.65f,.553f)
            c(.69f,.60f,.693f,.664f,.659f,.721f); c(.646f,.747f,.645f,.767f,.654f,.793f)
            c(.683f,.837f,.665f,.878f,.651f,.913f); l(.65f,.943f)
            c(.665f,.950f,.693f,.951f,.698f,.97f); c(.68f,.982f,.629f,.984f,.602f,.97f)
            c(.591f,.955f,.596f,.939f,.598f,.916f); c(.584f,.88f,.577f,.842f,.587f,.812f)
            c(.597f,.781f,.594f,.752f,.577f,.724f); c(.544f,.667f,.527f,.6f,.515f,.552f); close()
        }
        skinPath(leg)
        val thigh = shape(mirrored) { m(.573f,.581f); c(.61f,.554f,.66f,.563f,.668f,.607f); c(.678f,.65f,.646f,.714f,.627f,.745f); c(.603f,.72f,.59f,.698f,.579f,.669f); c(.563f,.636f,.558f,.605f,.573f,.581f); close() }
        plane(thigh); selected(thigh,if(view=="front") "cuisse" else "ischios",mirrored)
        // Distinguish quadriceps heads from posterior hamstrings, rather than relabeling one plane.
        val tendon = shape(mirrored) {
            if(view=="front") {
                m(.64f,.61f); c(.655f,.642f,.645f,.69f,.621f,.727f)
                c(.605f,.713f,.606f,.69f,.616f,.665f); c(.626f,.644f,.633f,.621f,.64f,.61f)
            } else {
                m(.60f,.601f); c(.616f,.627f,.625f,.676f,.629f,.728f)
                l(.612f,.735f); c(.596f,.683f,.584f,.638f,.60f,.601f)
            }; close()
        }
        plane(tendon,light)
        val inner = shape(mirrored) { m(.52f,.559f); c(.543f,.551f,.574f,.566f,.582f,.594f); c(.60f,.631f,.60f,.667f,.594f,.694f); c(.563f,.666f,.539f,.606f,.52f,.559f); close() }
        plane(inner,shadow); if(view=="front") selected(inner,"adducteurs",mirrored)
        val calf = shape(mirrored) { m(.625f,.78f); c(.657f,.803f,.665f,.836f,.644f,.87f); l(.623f,.916f); c(.601f,.876f,.59f,.837f,.604f,.8f); c(.61f,.786f,.618f,.778f,.625f,.78f); close() }
        if(view=="back") {
            plane(calf); selected(calf,"mollet",mirrored)
            val calfCleft = shape(mirrored) {
                m(.626f,.8f); c(.642f,.813f,.64f,.844f,.624f,.869f)
                c(.615f,.848f,.613f,.818f,.626f,.8f); close()
            }
            plane(calfCleft,light)
        } else {
            val tibia = shape(mirrored) {
                m(.621f,.797f); c(.641f,.82f,.63f,.868f,.623f,.916f)
                l(.609f,.916f); c(.603f,.867f,.604f,.823f,.621f,.797f); close()
            }
            plane(tibia,shadow); selected(tibia,"tibia",mirrored)
            val knee = shape(mirrored) {
                m(.619f,.744f); c(.638f,.744f,.643f,.763f,.626f,.776f)
                c(.606f,.773f,.600f,.752f,.619f,.744f); close()
            }
            plane(knee,light); selected(knee,"genou",mirrored)
        }
        if (view == "front") {
            val pec = shape(mirrored) { m(.51f,.224f); c(.55f,.21f,.608f,.217f,.651f,.246f); c(.663f,.268f,.631f,.303f,.588f,.309f); c(.551f,.312f,.523f,.301f,.511f,.287f); close() }
            plane(pec); selected(pec,"thorax",mirrored)
            drawLine(contour.copy(alpha=.20f), if(mirrored) at(.385f,.346f) else at(.615f,.346f), if(mirrored) at(.405f,.453f) else at(.595f,.453f), lineWidth)
        } else {
            val scapula = shape(mirrored) { m(.515f,.226f); c(.554f,.216f,.628f,.225f,.654f,.255f); c(.633f,.301f,.592f,.333f,.559f,.359f); c(.54f,.326f,.526f,.277f,.515f,.226f); close() }
            plane(scapula)
            val lat = shape(mirrored) { m(.559f,.341f); c(.586f,.324f,.622f,.307f,.645f,.302f); c(.624f,.363f,.607f,.404f,.596f,.459f); l(.521f,.475f); c(.53f,.422f,.546f,.377f,.559f,.341f); close() }
            plane(lat,shadow)
            val glute = shape(mirrored) { m(.515f,.496f); c(.553f,.482f,.612f,.492f,.64f,.525f); c(.669f,.56f,.642f,.593f,.593f,.6f); c(.551f,.602f,.52f,.579f,.515f,.551f); close() }
            plane(glute); selected(glute,"fessiers",mirrored)
        }
    }
    if(view=="front") {
        val abs = shape { m(.46f,.322f); c(.48f,.313f,.52f,.313f,.54f,.322f); l(.559f,.46f); c(.534f,.481f,.466f,.481f,.441f,.46f); close() }
        plane(abs); selected(abs,"abdos",central=true)
        for(y in listOf(.356f,.393f,.433f)) drawLine(contour.copy(alpha=.18f),at(.461f,y),at(.539f,y),lineWidth)
        drawLine(contour.copy(alpha=.18f),at(.5f,.321f),at(.5f,.468f),lineWidth)
        drawCircle(contour,size.width*.006f,at(.5f,.45f))
    } else {
        drawLine(contour,at(.5f,.208f),at(.5f,.49f),lineWidth)
        val back = shape { m(.464f,.229f); l(.536f,.229f); l(.559f,.474f); l(.441f,.474f); close() }
        selected(back,"dos",central=true)
        val neck = shape { m(.46f,.148f); l(.54f,.148f); l(.567f,.214f); l(.433f,.214f); close() }
        selected(neck,"nuque",central=true)
    }
}

private class AtlasPath(private val width: Float, private val height: Float, private val mirror: Boolean) {
    val path = Path()
    private fun x(v: Float) = (if(mirror) 1f-v else v) * width
    fun m(a: Float,b: Float) = path.moveTo(x(a),b*height)
    fun l(a: Float,b: Float) = path.lineTo(x(a),b*height)
    fun c(a: Float,b: Float,c: Float,d: Float,e: Float,f: Float) = path.cubicTo(x(a),b*height,x(c),d*height,x(e),f*height)
    fun close() = path.close()
}
