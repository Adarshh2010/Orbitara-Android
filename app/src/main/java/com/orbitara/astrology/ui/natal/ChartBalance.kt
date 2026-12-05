package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * The Western chart's balance: how many of the ten bodies and the rising sign fall in each element
 * and each quality. The strongest is said in a line; tapping either row asks about it.
 */
internal object ChartBalanceMath {
    val ELEMENTS = listOf("Fire", "Earth", "Air", "Water")
    val QUALITIES = listOf("Cardinal", "Fixed", "Mutable")
    private val COUNTED = setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "uranus", "neptune", "pluto", "ascendant")

    data class Balance(val elements: List<Int>, val qualities: List<Int>)

    fun of(western: NatalChartData): Balance? {
        val signs = western.planets.filter { it.name.lowercase() in COUNTED && it.longitude.isFinite() && it.longitude != 0.0 }
            .map { (((it.longitude % 360) + 360) % 360 / 30).toInt() }
        if (signs.size < 5) return null
        return Balance(List(4) { e -> signs.count { it % 4 == e } }, List(3) { q -> signs.count { it % 3 == q } })
    }

    val ELEMENT_LINES = mapOf(
        "Fire" to "Most of your chart is fire: you act first, warm a room and lose interest when things go slow.",
        "Earth" to "Most of your chart is earth: you trust what is real, build slowly and keep your word.",
        "Air" to "Most of your chart is air: you live through ideas and talk, and need people to think with.",
        "Water" to "Most of your chart is water: you feel things early and deeply, and remember how people made you feel.",
    )
    val QUALITY_LINES = mapOf(
        "Cardinal" to "Cardinal leads: you are a starter who likes to set things moving.",
        "Fixed" to "Fixed leads: once you commit, you hold on and see it through.",
        "Mutable" to "Mutable leads: you adapt quickly and find another way when plans change.",
    )
}

@Composable
internal fun ChartBalance(western: NatalChartData, onAsk: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val balance = remember(western) { ChartBalanceMath.of(western) } ?: return
    Column(modifier.fillMaxWidth()) {
        TodayEyebrow("Your balance")
        Spacer(Modifier.height(12.dp))
        BalanceRow(ChartBalanceMath.ELEMENTS, balance.elements, ChartBalanceMath.ELEMENT_LINES, "element", onAsk)
        Spacer(Modifier.height(18.dp))
        BalanceRow(ChartBalanceMath.QUALITIES, balance.qualities, ChartBalanceMath.QUALITY_LINES, "quality", onAsk)
    }
}

@Composable
private fun BalanceRow(names: List<String>, counts: List<Int>, lines: Map<String, String>, what: String, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    val most = counts.max()
    val top = names[counts.indexOf(most)]
    val tied = counts.count { it == most } > 1
    val summary = names.zip(counts).joinToString(", ") { (n, k) -> "$n $k" }
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).pressable {
        onAsk("My Western birth chart has $summary by $what. What does that balance say about me?")
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            names.forEachIndexed { i, n ->
                Column(Modifier.weight(1f)) {
                    Text("$n ${counts[i]}", style = TodayCaption.copy(fontSize = 13.sp), color = if (counts[i] == most) c.ink else c.inkSecondary)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.hairline)) {
                        Box(Modifier.fillMaxWidth(counts[i] / counts.sum().coerceAtLeast(1).toFloat()).height(3.dp)
                            .background(if (counts[i] == most) c.gold else c.inkMuted))
                    }
                }
            }
        }
        Text(if (tied) "No single $what leads: your chart is well spread." else lines.getValue(top),
            style = TodayBody, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        Text("Ask what it means", style = TodayCaption.copy(fontSize = 13.sp), color = c.gold, modifier = Modifier.padding(top = 4.dp))
    }
}
