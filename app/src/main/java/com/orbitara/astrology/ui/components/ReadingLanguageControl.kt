package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ReadingLanguage
import com.orbitara.astrology.data.ReadingLanguagePreferences
import com.orbitara.astrology.data.ReadingTranslations
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.ui.home.today.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LocalReadingStrings = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
internal fun rememberReadingLanguage(): ReadingLanguage {
    val context = LocalContext.current
    remember(context) { ReadingLanguagePreferences.initialize(context); true }
    return ReadingLanguagePreferences.language.collectAsState().value
}

/** A compact, shared control. The sheet uses language names instead of country flags. */
@Composable
fun ReadingLanguageButton(modifier: Modifier = Modifier) {
    val language = rememberReadingLanguage()
    var open by remember { mutableStateOf(false) }
    ReadingLanguageChip(language, onClick = { open = true }, modifier)
    if (open) ReadingLanguageSheet(language, onDismiss = { open = false })
}

@Composable
internal fun ReadingLanguageChip(language: ReadingLanguage, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Row(
        modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Reading language: ${language.englishName}. Change language" }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LanguageGlobe(Modifier.size(15.dp), c.gold)
        Text(language.nativeName, style = TodayCaption.copy(fontSize = 11.sp), color = c.inkSecondary)
        Icon(OrbitaraIcons.ChevronDown, null, Modifier.size(11.dp), tint = c.inkSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingLanguageSheet(selected: ReadingLanguage, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(34.dp, 4.dp).background(c.hairline, CircleShape)) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(c.gold.copy(alpha = .07f), CircleShape).border(.7.dp, c.gold.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
                    LanguageGlobe(Modifier.size(31.dp), c.gold)
                }
                Column(Modifier.weight(1f).padding(start = 15.dp)) {
                    Text("Reading language", style = ReadingTypography.Heading.copy(fontSize = 27.sp), color = c.ink)
                    Text("Make yourself at home in the words.", style = TodayCaption.copy(fontSize = 11.sp), color = c.inkSecondary)
                }
                IconButton(onClick = onDismiss) { Icon(OrbitaraIcons.Close, "Close language choices", Modifier.size(18.dp), tint = c.inkSecondary) }
            }
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 490.dp).clip(RoundedCornerShape(20.dp)).background(p.card).selectableGroup(),
            ) {
                items(ReadingLanguage.entries, key = { it.code }) { language ->
                    ReadingLanguageOption(language, language == selected, enabled = !busy) {
                        if (busy) return@ReadingLanguageOption
                        busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { ReadingLanguagePreferences.choose(context, language) }
                                onDismiss()
                            } catch (cancelled: CancellationException) { throw cancelled
                            } catch (_: Exception) { error = true; busy = false }
                        }
                    }
                }
            }
            Text(
                if (error) "Couldn't remember that choice. Please try again."
                else "Your choice stays with you. First use needs internet; then you can read offline.",
                style = TodayCaption.copy(fontSize = 11.sp), color = c.inkSecondary,
                modifier = Modifier.padding(top = 15.dp, bottom = 22.dp),
            )
        }
    }
}

@Composable
internal fun ReadingLanguageOption(language: ReadingLanguage, selected: Boolean, enabled: Boolean = true, onSelect: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 17.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(35.dp).background(c.gold.copy(alpha = .06f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            Text(language.glyph, style = ReadingTypography.Heading.copy(fontSize = 19.sp, fontFamily = FontFamily.Serif), color = c.gold)
        }
        Column(Modifier.weight(1f).padding(start = 13.dp)) {
            Text(language.nativeName, style = TodayBody.copy(fontSize = 15.sp), color = c.ink)
            if (language.englishName != language.nativeName) Text(language.englishName, style = TodayCaption.copy(fontSize = 10.sp), color = c.inkSecondary)
        }
        if (selected) Icon(OrbitaraIcons.Check, "Selected", Modifier.size(18.dp), tint = c.gold)
    }
}

@Composable
private fun LanguageGlobe(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val r = size.minDimension * .43f
        val stroke = Stroke(.8.dp.toPx())
        drawCircle(color, r, style = stroke)
        drawOval(color, Offset(center.x - r * .43f, center.y - r), Size(r * .86f, r * 2), style = stroke)
        drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = .8.dp.toPx())
        drawOval(color.copy(alpha = .6f), Offset(center.x - r, center.y - r * .46f), Size(r * 2, r * .92f), style = stroke)
    }
}

/** Resolve a document as one batch to avoid showing a mixture of old and new languages. */
@Composable
internal fun ReadingLanguageContent(sources: List<String>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val language = rememberReadingLanguage()
    var retry by remember { mutableIntStateOf(0) }
    var error by remember(language, sources) { mutableStateOf(false) }
    val translated by produceState<Map<String, String>?>(null, language, sources, retry) {
        value = null
        error = false
        try { value = ReadingTranslations.translate(sources, language) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = true }
    }
    val resolved = if (language == ReadingLanguage.ENGLISH) sources.associateWith { it } else translated
    if (resolved != null) {
        CompositionLocalProvider(
            LocalReadingStrings provides resolved,
            LocalLayoutDirection provides if (language.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            content = content,
        )
    } else {
        val c = rememberTodayColors()
        Column(modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LanguageGlobe(Modifier.size(44.dp), c.gold)
            Spacer(Modifier.height(20.dp))
            Text(if (error) "This language isn't ready yet" else "Preparing ${language.nativeName}…", style = ReadingTypography.Heading, color = c.ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(if (error) "Connect to the internet and try again, or choose English above." else "The words will appear here as soon as they're ready.", style = TodayCaption, color = c.inkSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            if (error) TodaySecondaryPill("Try again", onClick = { retry++ })
            else ActivityIndicator(Modifier.size(20.dp), color = c.gold)
        }
    }
}

/** Text resolves only against the current document; original data and shared exports stay intact. */
@Composable
internal fun ReadingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = LocalTextStyle.current,
) {
    val translated = LocalReadingStrings.current[text] ?: text
    val resolvedStyle = ReadingTypography.forText(translated, style)
    val resolvedFamily = if (translated.any { it in '\u0900'..'\u097F' }) ReadingTypography.DevanagariSerif else fontFamily
    Text(text = translated, modifier = modifier, color = color, fontSize = fontSize,
        fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = resolvedFamily,
        letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
        lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines,
        minLines = minLines, style = resolvedStyle)
}
