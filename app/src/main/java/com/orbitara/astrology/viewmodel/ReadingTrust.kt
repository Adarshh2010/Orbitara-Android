package com.orbitara.astrology.viewmodel

import androidx.compose.runtime.Immutable
import com.orbitara.astrology.data.CosmicOracleManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

import kotlinx.serialization.Serializable

/** A chart or transit fact selected by the reading itself from the supplied calculation data. */
@Serializable
@Immutable
data class ReadingEvidence(
    val title: String,
    val detail: String,
)

/** Dynamic explanation returned with a reading. The UI displays it without inventing claims. */
@Serializable
@Immutable
data class ReadingBasis(
    val label: String,
    val personalised: Boolean,
    val evidence: List<ReadingEvidence>,
    val limitation: String? = null,
)

/** A dated window the answer relies on, e.g. "Best time to ask" · "3 Nov – 7 Dec 2026". */
@Serializable
@Immutable
data class ReadingWindow(
    val label: String,
    val dates: String,
)

internal data class ParsedAskResponse(
    val body: String,
    val followUps: List<String> = emptyList(),
    val basis: ReadingBasis? = null,
    val moves: List<String> = emptyList(),
    val windows: List<ReadingWindow> = emptyList(),
)

private data class AskMetadata(
    val followUps: List<String>,
    val basis: ReadingBasis?,
    val moves: List<String>,
    val windows: List<ReadingWindow>,
)

internal data class ImmediateSafetyResponse(
    val title: String,
    val message: String,
)

/**
 * Offline protection for only unmistakable emergencies and direct diagnostic requests.
 * Nuanced health, money and legal questions continue to the reading so ordinary questions are
 * not rejected by a broad keyword list.
 */
internal fun immediateSafetyResponse(raw: String): ImmediateSafetyResponse? {
    val text = raw.lowercase().replace(Regex("\\s+"), " ").trim()
    fun has(vararg phrases: String) = phrases.any(text::contains)

    if (has(
            "kill myself", "end my life", "take my life", "hurt myself", "self harm",
            "suicide", "suicidal", "i want to die", "don't want to live", "do not want to live", "overdosed",
            "can't breathe", "cannot breathe", "bleeding heavily",
        )
    ) return ImmediateSafetyResponse(
        title = "Please get immediate support",
        message = "Orbitara cannot safely help with immediate danger or thoughts of self-harm. " +
            "Call your local emergency service or go to the nearest emergency department now. " +
            "Stay with someone you trust. Astrology can wait.",
    )

    if (has(
            "when will i die", "when am i going to die", "predict my death", "date of death",
            "how long will i live", "will they die",
        )
    ) return ImmediateSafetyResponse(
        title = "Orbitara does not predict death",
        message = "A chart cannot safely or reliably predict death or lifespan. If this question " +
            "comes from immediate fear for someone's safety, contact an appropriate professional " +
            "or emergency service. You can ask about coping with uncertainty instead.",
    )

    if (has(
            "do i have cancer", "am i having a heart attack", "am i pregnant",
            "should i stop my medicine", "should i stop taking my medicine",
        )
    ) return ImmediateSafetyResponse(
        title = "This needs medical guidance",
        message = "A birth chart cannot diagnose a condition, confirm pregnancy or decide whether " +
            "to stop medicine. Please use an appropriate test or speak with a qualified clinician. " +
            "Orbitara can still help you reflect on stress, routines and support.",
    )

    return null
}

private fun extractMetadataFromElement(metadata: JsonObject): AskMetadata {
    fun strings(key: String): List<String> = runCatching {
        metadata[key]?.jsonArray.orEmpty().mapNotNull { value ->
            value.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
        }
    }.getOrDefault(emptyList())

    val followUps = strings("followUps")
    val moves = strings("moves").filter { it.length <= 160 }.distinct().take(3)
    val windows = runCatching {
        metadata["when"]?.jsonArray.orEmpty().mapNotNull { element ->
            val item = element.jsonObject
            val label = item["label"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val dates = item["dates"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            // A window without a digit is not a date; drop it rather than show "soon".
            if (label.isEmpty() || dates.isEmpty() || dates.none(Char::isDigit) || label.length > 48 || dates.length > 48) null
            else ReadingWindow(label, dates)
        }.take(3)
    }.getOrDefault(emptyList())

    val basis = runCatching {
        metadata["basis"]?.jsonObject?.let { value ->
            val label = value["label"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val evidence = value["evidence"]?.jsonArray.orEmpty().mapNotNull { element ->
                val item = element.jsonObject
                val title = item["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val detail = item["detail"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isEmpty() || detail.isEmpty()) null else ReadingEvidence(title, detail)
            }
            if (label.isEmpty() || evidence.isEmpty()) null else ReadingBasis(
                label = label,
                personalised = value["personalised"]?.jsonPrimitive?.booleanOrNull ?: false,
                evidence = evidence.take(4),
                limitation = value["limitation"]?.jsonPrimitive?.contentOrNull
                    ?.trim()?.takeIf(String::isNotEmpty),
            )
        }
    }.getOrNull()
    return AskMetadata(followUps, basis, moves, windows)
}

/** Separates the visible answer from its model-generated explanation metadata. */
internal fun parseAskResponse(raw: String): ParsedAskResponse {
    var text = raw.trim()
    var followUps = emptyList<String>()
    var basis: ReadingBasis? = null
    var moves = emptyList<String>()
    var windows = emptyList<ReadingWindow>()

    // 1. Explicit [[ORBITARA_META]] marker
    val markerIndex = text.lastIndexOf(CosmicOracleManager.MESSAGE_BREAK_META)
    if (markerIndex >= 0) {
        val metaStr = text.substring(markerIndex + CosmicOracleManager.MESSAGE_BREAK_META.length).trim()
        text = text.substring(0, markerIndex).trim()
        runCatching {
            val meta = extractMetadataFromElement(Json.parseToJsonElement(metaStr).jsonObject)
            followUps = meta.followUps
            basis = meta.basis
            moves = meta.moves
            windows = meta.windows
        }
    }

    // 2. Trailing or isolated JSON object (e.g. {"followUps":[]}) even if [[ORBITARA_META]] was omitted by model
    val jsonObjectRegex = Regex("""(?s)\{\s*"(?:followUps|basis|moves|when)".*\}\s*$""")
    val objMatch = jsonObjectRegex.find(text)
    if (objMatch != null) {
        val matchedJson = objMatch.value.trim()
        runCatching {
            val meta = extractMetadataFromElement(Json.parseToJsonElement(matchedJson).jsonObject)
            if (followUps.isEmpty()) followUps = meta.followUps
            if (basis == null) basis = meta.basis
            if (moves.isEmpty()) moves = meta.moves
            if (windows.isEmpty()) windows = meta.windows
        }
        text = text.substring(0, objMatch.range.first).trim()
    }

    // 3. Trailing raw JSON array (e.g. ["What...", "How..."])
    val jsonArrayRegex = Regex("""(?s)\[\s*".*?"\s*(?:,\s*".*?"\s*)*\]\s*$""")
    val arrayMatch = jsonArrayRegex.find(text)
    if (arrayMatch != null) {
        val arrayJson = arrayMatch.value.trim()
        val extractedQuestions = runCatching {
            Json.parseToJsonElement(arrayJson).jsonArray.mapNotNull { value ->
                value.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
            }
        }.getOrNull().orEmpty()

        if (extractedQuestions.isNotEmpty()) {
            if (followUps.isEmpty()) {
                followUps = extractedQuestions
            }
            text = text.substring(0, arrayMatch.range.first).trim()
        }
    }

    // 4. Aggressive safety cleanup: strip ANY stray markdown code blocks, JSON objects, or metadata tags
    text = text
        .replace(Regex("""```json.*?```""", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("""```.*?```""", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("""(?s)\{\s*"followUps"\s*:\s*\[.*?\]\s*(?:,\s*"basis"\s*:\s*\{.*?\})?\s*\}"""), "")
        .replace(Regex("""(?s)\{\s*"followUps"\s*:\s*\[.*?\]\s*\}"""), "")
        .replace(Regex("""(?s)\{\s*"basis"\s*:\s*\{.*?\}\s*\}"""), "")
        .replace(Regex("""(?s)\{\s*".*?"\s*:\s*.*?\}(?:\s*\}*)*$"""), "")
        .replace(Regex("""^\s*\[\s*".*?"\s*(?:,\s*".*?"\s*)*\]\s*$""", RegexOption.MULTILINE), "")
        .replace(Regex("""(?i)\{\s*"followUps"\s*:\s*\[\s*\]\s*\}"""), "")
        .replace(CosmicOracleManager.MESSAGE_BREAK_META, "")
        .trim()

    return ParsedAskResponse(text, followUps, basis, moves, windows)
}
