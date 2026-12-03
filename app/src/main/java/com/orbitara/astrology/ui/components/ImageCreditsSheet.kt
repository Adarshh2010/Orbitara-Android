package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*

private data class CreditEntry(
    val title: String,
    val description: String,
    val license: String,
)

private val CREDITS = listOf(
    CreditEntry(
        title = "Star-atlas engravings",
        description = "Johannes Hevelius, Firmamentum Sobiescianum sive Uranographia (Gdańsk, 1690), public domain, via Wikimedia Commons / University of Tartu Library. Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute.",
        license = "Public Domain"
    ),
    CreditEntry(
        title = "Moon imagery",
        description = "NASA's Scientific Visualization Studio (public domain).",
        license = "Public Domain"
    ),
    CreditEntry(
        title = "Space photographs",
        description = "Cosmic Cliffs: NASA, ESA, CSA, STScI. Whirlpool Galaxy and Horsehead Nebula: NASA, ESA and the Hubble Heritage Team (STScI/AURA). Earthset: NASA. 2017 solar eclipse: NASA/Carla Thomas. Cropped and toned. NASA does not endorse Orbitara.",
        license = "NASA image use"
    ),
    CreditEntry(
        title = "Palm engraving",
        description = "F. H. van Houe, 1600s, from a book of palmistry, via DPLA and Wikimedia Commons. Ink lifted from the page.",
        license = "Public Domain"
    ),
    CreditEntry(
        title = "Tarot cards",
        description = "Pamela Colman Smith, 1909, via Wikimedia Commons, toned to ink and paper. Six cards lightly retouched.",
        license = "Public Domain"
    ),
    CreditEntry(
        title = "Planet surface maps",
        description = "Solar System Scope (solarsystemscope.com/textures), based on NASA imagery, resized. Licensed under CC BY 4.0 (creativecommons.org/licenses/by/4.0).",
        license = "CC BY 4.0"
    ),
    CreditEntry(
        title = "Night-sky video",
        description = "ESO/B. Tafreshi, licensed under CC BY 4.0 (creativecommons.org/licenses/by/4.0).",
        license = "CC BY 4.0"
    ),
    CreditEntry(
        title = "Paper texture",
        description = "ambientCG (CC0).",
        license = "CC0"
    ),
    CreditEntry(
        title = "Star positions",
        description = "d3-celestial (BSD-3-Clause), Yale Bright Star / Hipparcos catalogues.",
        license = "BSD-3-Clause"
    ),
    CreditEntry(
        title = "Typography",
        description = "Cormorant Garamond, DM Sans, Newsreader, Cinzel and IBM Plex Mono are licensed under the SIL Open Font License (OFL).",
        license = "SIL OFL 1.1"
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageCreditsSheet(onDismiss: () -> Unit) {
    val palette = OrbitaraTheme.colors
    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Image credits",
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 21.sp,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            CREDITS.forEachIndexed { index, credit ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = palette.separator, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = credit.title,
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 18.sp,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Normal,
                    )
                    Text(
                        text = credit.license,
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp,
                        color = palette.textMuted,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = credit.description,
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}
