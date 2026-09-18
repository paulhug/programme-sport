package com.programmesport.adaptive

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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.BodyLocation

@Composable
fun BodyMap(zone: String, side: String, initialView: String?, formFields: Boolean = true, select: (BodyLocation.Spot) -> Unit) {
    var view by rememberSaveable {
        mutableStateOf(initialView ?: BodyLocation.preferredView(zone))
    }
    var detailed by rememberSaveable { mutableStateOf(zone in BodyLocation.detailedZones) }
    LaunchedEffect(zone, initialView) {
        if (zone.isNotBlank()) {
            detailed = zone in BodyLocation.detailedZones
            view = initialView ?: BodyLocation.preferredView(zone)
        }
    }
    val figureHeight = if (detailed) 560.dp else 460.dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Choisir sur le corps", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!detailed, { detailed = false }, label = { Text("Zones générales") }, modifier = Modifier.testTag("body-layer-general"))
            FilterChip(detailed, { detailed = true }, label = { Text("Zones détaillées") }, modifier = Modifier.testTag("body-layer-detailed"))
        }
        if (detailed) Text("Cuisses, adducteurs, mollets, bras, tronc…", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BodyLocation.views.forEach { (id, label) ->
                FilterChip(
                    view == id,
                    { view = id },
                    label = { Text(label) },
                    modifier = Modifier.testTag("body-view-$id"),
                )
            }
        }
        Empty(
            if (formFields) "Touchez un repère, puis vérifiez la zone et votre côté dans les champs ci-dessous. La liste reste disponible pour toute autre localisation."
            else "Touchez un repère pour choisir une zone. Les côtés indiqués sont les vôtres."
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (view == "front") "Votre droite" else "Votre gauche",
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                if (view == "front") "Votre gauche" else "Votre droite",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        val outline = MaterialTheme.colorScheme.outline
        val body = MaterialTheme.colorScheme.surfaceContainerHighest
        val primary = MaterialTheme.colorScheme.primary
        val background = MaterialTheme.colorScheme.surface
        BoxWithConstraints(Modifier.fillMaxWidth().height(figureHeight).testTag("body-map")) {
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                fun p(x: Float, y: Float) = Offset(x * size.width, y * size.height)
                fun limb(ax: Float, ay: Float, bx: Float, by: Float, width: Float) {
                    drawLine(outline, p(ax, ay), p(bx, by), width + 3f, StrokeCap.Round)
                    drawLine(body, p(ax, ay), p(bx, by), width, StrokeCap.Round)
                }
                val w = size.width
                drawCircle(body, w * .082f, p(.5f, .085f))
                drawCircle(outline, w * .082f, p(.5f, .085f), style = Stroke(2f))
                limb(.5f, .15f, .5f, .21f, w * .075f)
                for (s in listOf(-1, 1)) {
                    limb(.5f + s * .17f, .23f, .5f + s * .27f, .38f, w * .09f)
                    limb(.5f + s * .27f, .38f, .5f + s * .31f, .53f, w * .065f)
                    limb(.5f + s * .1f, .55f, .5f + s * .12f, .76f, w * .13f)
                    limb(.5f + s * .12f, .76f, .5f + s * .12f, .94f, w * .09f)
                    limb(.5f + s * .12f, .95f, .5f + s * .17f, .965f, w * .08f)
                }
                val torso =
                    Path().apply {
                        moveTo(w * .35f, size.height * .21f)
                        cubicTo(
                            w * .40f,
                            size.height * .18f,
                            w * .60f,
                            size.height * .18f,
                            w * .65f,
                            size.height * .21f,
                        )
                        lineTo(w * .64f, size.height * .35f)
                        lineTo(w * .60f, size.height * .46f)
                        lineTo(w * .64f, size.height * .56f)
                        quadraticTo(w * .50f, size.height * .61f, w * .36f, size.height * .56f)
                        lineTo(w * .40f, size.height * .46f)
                        lineTo(w * .36f, size.height * .35f)
                        close()
                    }
                drawPath(torso, body)
                drawPath(torso, outline, style = Stroke(2f))
                if (view == "back") drawLine(outline, p(.5f, .23f), p(.5f, .52f), 2f)
                else drawCircle(outline, 2.5f, p(.5f, .45f))
            }
            BodyLocation.spots(view).filter { (it.zone in BodyLocation.detailedZones) == detailed }.forEach { spot ->
                val chosen =
                    zone == spot.zone &&
                        (side == spot.side || side == "bilateral" && spot.side != "central")
                Box(
                    Modifier.offset(x = maxWidth * spot.x - 24.dp, y = figureHeight * spot.y - 24.dp)
                        .size(48.dp)
                        .testTag("body-${spot.id}")
                        .semantics {
                            contentDescription = spot.label
                            selected = chosen
                        }
                        .clickable(role = Role.Button) { select(spot) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(if (chosen) 23.dp else 17.dp)
                            .background(if (chosen) primary else background, CircleShape)
                            .border(2.dp, primary, CircleShape)
                    )
                }
            }
        }
        if (zone in BodyLocation.zones && side in BodyLocation.sides)
            Text(
                "Sélection : ${BodyLocation.zones[zone]} · ${BodyLocation.sides[side]}",
                Modifier.testTag("body-selection"),
                style = MaterialTheme.typography.titleSmall,
            )
        else Empty("Aucune zone ni aucun côté ne sont présélectionnés.")
    }
}
