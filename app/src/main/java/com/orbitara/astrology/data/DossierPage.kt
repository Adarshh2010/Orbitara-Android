package com.orbitara.astrology.data

/**
 * One page of the old compatibility dossier. Nothing writes these any more (see
 * CompatibilityReportService); the report keeps an always-empty `dossierPages` field.
 */
data class DossierPage(
    val pageNumber: Int,
    val sectionTag: String,
    val title: String,
    val subtitle: String,
    val leadParagraph: String,
    val paragraphs: List<String> = emptyList(),
    val bulletPoints: List<Pair<String, String>> = emptyList(),
    val calloutTitle: String? = null,
    val calloutBody: String? = null,
    val footerQuote: String? = null,
    val checklist: List<String> = emptyList(),
    val discoveries: List<String> = emptyList(),
    val thingsToDo: List<String> = emptyList(),
    val thingsToAvoid: List<String> = emptyList(),
    val dateIdeas: List<Pair<String, String>> = emptyList(),
)
