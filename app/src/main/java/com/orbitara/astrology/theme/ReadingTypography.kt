package com.orbitara.astrology.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared editorial type for the library, chart, relationship, tarot and journal readers. */
object ReadingTypography {
    val DevanagariSerif = FontFamily(Font(com.orbitara.astrology.R.font.notoserifdevanagari_variable))
    val DevanagariSans = FontFamily(Font(com.orbitara.astrology.R.font.notosansdevanagari_variable))
    fun forText(text: String, style: TextStyle = Body): TextStyle =
        if (text.any { it in '\u0900'..'\u097F' }) style.copy(fontFamily = DevanagariSerif) else style
    val Title = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal,
        fontSize = 42.sp, lineHeight = 47.sp, letterSpacing = (-.6).sp)
    val Heading = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal,
        fontSize = 28.sp, lineHeight = 35.sp, letterSpacing = (-.2).sp)
    val Lead = TextStyle(fontFamily = OrbitaraNoteFamily, fontWeight = FontWeight.Normal,
        fontSize = 22.sp, lineHeight = 34.sp, letterSpacing = 0.sp)
    val Body = TextStyle(fontFamily = OrbitaraNoteFamily, fontWeight = FontWeight.Normal,
        fontSize = 18.sp, lineHeight = 29.sp, letterSpacing = 0.sp)
    val Quote = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium,
        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
        fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp)
    val Caption = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 19.sp, letterSpacing = .15.sp)
}

object ReadingLayout {
    val MaxWidth = 640.dp
    val Gutter = 26.dp
    val ParagraphGap = 18.dp
    val SectionGap = 28.dp
}
