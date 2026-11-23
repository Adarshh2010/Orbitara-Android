package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ChartCalculation
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A source credit and a route into the method, never a simulated data-fetch status. */
@Composable
fun ObservatorySignature(
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    calculation: ChartCalculation? = null,
) {
    val c = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current
    var showMethod by rememberSaveable { mutableStateOf(false) }
    val trace = remember { Animatable(if (motion.reduceMotion || motion.lowPowerDevice || !expanded) 1f else 0f) }
    LaunchedEffect(expanded, motion.reduceMotion, motion.lowPowerDevice) {
        if (motion.reduceMotion || motion.lowPowerDevice || !expanded) trace.snapTo(1f)
        else trace.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
    }
    Column(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "How the calculations work") { showMethod = true }
            .padding(vertical = if (expanded) 14.dp else 12.dp),
    ) {
        if (!expanded) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("The mathematics behind the reading", fontFamily = OrbitaraNoteFamily,
                        fontSize = 15.sp, lineHeight = 21.sp, color = c.textSecondary)
                    // Both sources by name: the planets' orbits, and the catalogue every drawn star
                    // in the app comes from (the engravings' stars, via d3-celestial).
                    Text("NASA/JPL orbits · Yale Bright Star Catalogue", fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp, lineHeight = 19.sp, color = c.textSecondary,
                        modifier = Modifier.padding(top = 3.dp))
                }
                Text("↗", fontFamily = OrbitaraSansFamily, fontSize = 18.sp, color = c.textSecondary,
                    modifier = Modifier.padding(start = 12.dp))
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                // The brand lockup: mathematics meets astrology. Quiet on purpose; the story
                // below carries the promise ("Astrology that works"), this carries the proof.
                Text("MATHEMATICS", fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium, letterSpacing = 2.4.sp, color = c.textPrimary)
                Text("+", fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, color = c.accentGold,
                    modifier = Modifier.padding(horizontal = 14.dp))
                Text("ASTROLOGY", fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium, letterSpacing = 2.4.sp, color = c.textPrimary)
            }
            Text("NASA/JPL ORBITAL DATA  \u00B7  VEDIC + WESTERN", fontFamily = OrbitaraSansFamily,
                fontSize = 12.sp, lineHeight = 19.sp, letterSpacing = 2.sp, color = c.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 10.dp))
            Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                val middle = size.height / 2
                drawLine(c.separator, Offset(0f, middle), Offset(size.width, middle), .5.dp.toPx())
                drawLine(c.accentGold.copy(alpha = .6f), Offset(0f, middle), Offset(size.width * trace.value, middle), .5.dp.toPx())
            }
        }
    }
    if (showMethod) CalculationMethodSheet(calculation, onDismiss = { showMethod = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculationMethodSheet(calculation: ChartCalculation? = null, onDismiss: () -> Unit) {
    val c = OrbitaraTheme.colors
    ModalBottomSheet(dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) }, onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.canvas, contentColor = c.textPrimary) {
        Column(Modifier.fillMaxWidth().sheetMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp)
            .navigationBarsPadding().padding(bottom = 32.dp)) {
            Text("THE METHOD", fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                letterSpacing = 2.sp, color = c.textSecondary)
            Text("The mathematics\nof your sky.", style = ReadingTypography.Title,
                color = c.textPrimary, modifier = Modifier.padding(top = 12.dp, bottom = 24.dp).semantics { heading() })
            calculation?.let {
                Text(it.sourceLabel, fontFamily = OrbitaraSansFamily, fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, color = c.textPrimary)
                val time = if (it.calculatedAtMs > 0) DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm")
                    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(it.calculatedAtMs)) else null
                val frame = if (it.referenceFrame == "sidereal_lahiri") "Vedic · sidereal · Lahiri" else "Western · tropical"
                val basis = if (it.usedNoonReference == true) {
                    if (it.birthLatitude != null && it.birthLongitude != null) "Reference positions at noon in your birth place’s time zone."
                    else "Reference positions at noon UTC on your birth date."
                } else null
                Text(listOfNotNull(frame, time, basis).joinToString("\n"),
                    fontFamily = OrbitaraSansFamily, fontSize = 12.sp, lineHeight = 19.sp,
                    color = c.textSecondary, modifier = Modifier.padding(top = 5.dp, bottom = 24.dp))
            }
            MethodChapter("01", "The orbital data", "Published JPL/Standish orbital elements describe planetary motion. Our live-sky engine uses those elements with astronomical formulae for the Sun and Moon.")
            MethodChapter("02", "The calculation", "Keplerian motion, geocentric positions and the Lahiri conversion give the sky its structure. The local engine uses approximate series; an ephemeris-sourced chart carries its own calculation source. Tropical and sidereal views are labelled separately.")
            MethodChapter("03", "The stars", "Every star you see in Orbitara is a real one, from the Yale Bright Star Catalogue: the roughly nine thousand stars bright enough to see with the naked eye, each at its catalogued position and drawn by its true brightness. The constellation figures are Johannes Hevelius's, engraved in 1690.")
            MethodChapter("04", "The personal reading", "Your birth details place your chart within that sky. Orbitara interprets the supplied placements in the language of your question. The mathematics determines the positions; the reading is astrology.")
            Text("AVAILABLE OFFLINE", fontFamily = OrbitaraSansFamily, fontSize = 12.sp,
                letterSpacing = 1.6.sp, color = c.textSecondary, modifier = Modifier.padding(top = 12.dp))
            Text("Live positions, a saved birth chart and saved readings. Resolving a new birth place and writing a new answer can require a connection.",
                style = ReadingTypography.Caption, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            Text("Sources: JPL Solar System Dynamics · Approximate Positions of the Planets; the Yale Bright Star Catalogue (5th revised edition). Source attribution does not imply NASA or Yale endorsement.",
                style = ReadingTypography.Caption, color = c.textSecondary, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun MethodChapter(number: String, title: String, body: String) {
    val c = OrbitaraTheme.colors
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.separator))
    Row(Modifier.padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(number, fontFamily = OrbitaraSansFamily, fontSize = 12.sp, color = c.accentGold)
        Text(title, style = ReadingTypography.Heading.copy(fontSize = 24.sp), color = c.textPrimary,
            modifier = Modifier.padding(start = 14.dp).semantics { heading() })
    }
    Text(body, style = ReadingTypography.Body.copy(fontSize = 18.sp, lineHeight = 28.sp),
        color = c.textPrimary, modifier = Modifier.padding(bottom = 24.dp))
}
