package com.orbitara.astrology.viewmodel

import androidx.compose.runtime.Immutable
import com.orbitara.astrology.data.CosmicOracleManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonArray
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

internal data class ParsedAskResponse(
    val body: String,
    val followUps: List<String> = emptyList(),
    val basis: ReadingBasis? = null,
    /** Short durable life facts the reading chose to remember; see [com.orbitara.astrology.data.AskMemoryManager]. */
    val remember: List<com.orbitara.astrology.data.AskMemoryManager.Incoming> = emptyList(),
    val readingDepth: String? = null,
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

private data class ExtractedMetadata(
    val followUps: List<String>,
    val basis: ReadingBasis?,
    val remember: List<com.orbitara.astrology.data.AskMemoryManager.Incoming>,
)

private fun extractMetadataFromElement(metadata: JsonObject): ExtractedMetadata {
    // Read separately, each forgiving: the follow-ups are the way into the next question, and
    // they used to be lost whenever the reading notes came back in an unexpected shape (a plain
    // string for an evidence item, or a sentence for the whole basis), because both were read
    // in one step that failed as a whole.
    val followUps = runCatching {
        (metadata["followUps"] as? JsonArray).orEmpty().mapNotNull { value ->
            (value as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
        }
    }.getOrDefault(emptyList())

    // Durable life facts the reading chose to remember. Forgiving and separate for the same
    // reason: a malformed `remember` must never cost the reader their follow-ups or basis.
    // Each item is {"fact","date","ask"}, or a plain string from an older prompt.
    val remember = runCatching {
        (metadata["remember"] as? JsonArray).orEmpty().mapNotNull { value ->
            fun str(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
            when (value) {
                is JsonPrimitive -> value.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
                    ?.let { com.orbitara.astrology.data.AskMemoryManager.Incoming(it) }
                is JsonObject -> str(value, "fact")?.let { fact ->
                    com.orbitara.astrology.data.AskMemoryManager.Incoming(
                        text = fact,
                        date = str(value, "date")?.let { runCatching { java.time.LocalDate.parse(it.take(10)) }.getOrNull() },
                        ask = str(value, "ask"),
                    )
                }
                else -> null
            }
        }.take(4)
    }.getOrDefault(emptyList())

    val basis = runCatching {
        (metadata["basis"] as? JsonObject)?.let { value ->
            val label = (value["label"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val evidence = (value["evidence"] as? JsonArray).orEmpty().mapNotNull { element ->
                val item = element as? JsonObject ?: return@mapNotNull null
                val title = (item["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val detail = (item["detail"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (title.isEmpty() || detail.isEmpty()) null else ReadingEvidence(title, detail)
            }
            if (label.isEmpty() || evidence.isEmpty()) null else ReadingBasis(
                label = label,
                personalised = (value["personalised"] as? JsonPrimitive)?.booleanOrNull ?: false,
                evidence = evidence.take(4),
                limitation = (value["limitation"] as? JsonPrimitive)?.contentOrNull
                    ?.trim()?.takeIf(String::isNotEmpty),
            )
        }
    }.getOrNull()
    return ExtractedMetadata(followUps, basis, remember)
}

/** Separates the visible answer from its model-generated explanation metadata. */
internal fun parseAskResponse(raw: String): ParsedAskResponse {
    var text = raw.trim()
    var followUps = emptyList<String>()
    var basis: ReadingBasis? = null
    var remember = emptyList<com.orbitara.astrology.data.AskMemoryManager.Incoming>()
    var readingDepth: String? = null

    // 1. Explicit [[ORBITARA_META]] marker
    val markerIndex = text.lastIndexOf(CosmicOracleManager.MESSAGE_BREAK_META)
    if (markerIndex >= 0) {
        val metaStr = text.substring(markerIndex + CosmicOracleManager.MESSAGE_BREAK_META.length).trim()
            .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        text = text.substring(0, markerIndex).trim()
        runCatching {
            val metadata = Json.parseToJsonElement(metaStr).jsonObject
            val extracted = extractMetadataFromElement(metadata)
            followUps = extracted.followUps
            basis = extracted.basis
            remember = extracted.remember
            readingDepth = (metadata["readingDepth"] as? JsonPrimitive)?.contentOrNull
                ?.takeIf { it == "deep" || it == "standard" }
        }
    }

    // 2. Trailing or isolated JSON object (e.g. {"followUps":[]}) even if [[ORBITARA_META]] was omitted by model
    val jsonObjectRegex = Regex("""(?s)\{\s*"(?:followUps|basis|remember)".*?\}\s*$""")
    val objMatch = jsonObjectRegex.find(text)
    if (objMatch != null) {
        val matchedJson = objMatch.value.trim()
        runCatching {
            val metadata = Json.parseToJsonElement(matchedJson).jsonObject
            val extracted = extractMetadataFromElement(metadata)
            if (followUps.isEmpty()) followUps = extracted.followUps
            if (basis == null) basis = extracted.basis
            if (remember.isEmpty()) remember = extracted.remember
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

    return ParsedAskResponse(text, followUps, basis, remember, readingDepth)
}
