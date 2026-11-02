package com.orbitara.astrology.data.readables

import kotlinx.serialization.json.*

/** The existing Control Center article format, with optional structured library metadata. */
object PublishedLibraryParser {
    const val MAX_FEED_CHARS = 1_048_576
    private fun JsonElement?.text(max: Int): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() && it.length <= max }
    private fun JsonElement?.strings(limit: Int, length: Int): List<String> = (this as? JsonArray)?.take(limit)?.mapNotNull { it.text(length) }.orEmpty()

    /** Null is invalid and must not replace the last good feed. An empty items array removes articles. */
    fun parse(raw: String): List<Readable>? = runCatching {
        if (raw.length > MAX_FEED_CHARS) return null
        val root = Json.parseToJsonElement(raw) as? JsonObject ?: return null
        val items = root["items"] as? JsonArray ?: return null
        if (items.size > 500 || items.any { it !is JsonObject }) return null
        val articles = items.mapNotNull { it as? JsonObject }.filter { it["type"].text(40) == "article" && it["locale"].text(5) == "en" }
        val parsed = articles.mapNotNull { item ->
            val key = item["id"].text(80)?.takeIf { it.matches(Regex("[A-Za-z0-9_-]+")) } ?: return@mapNotNull null
            val title = item["title"].text(200) ?: return@mapNotNull null
            val data = ((item["data"] as? JsonObject)?.get("library") as? JsonObject) ?: JsonObject(emptyMap())
            val structured = (data["sections"] as? JsonArray)?.takeIf { it.size in 1..20 }?.mapNotNull { section ->
                val obj = section as? JsonObject ?: return@mapNotNull null
                obj["body"].text(20_000)?.let { Readable.Section(obj["heading"].text(120), it) }
            }
            val sections = structured?.takeIf { it.isNotEmpty() } ?: item["body"].text(20_000)?.let { body ->
                body.split(Regex("\\n\\s*\\n")).filter(String::isNotBlank).map { Readable.Section(null, it.trim()) }
            } ?: return@mapNotNull null
            val text = sections.joinToString(" ") { it.body }
            if (text.length > 20_000 || text.split(Regex("\\s+")).size < 60) return@mapNotNull null
            val kind = data["kind"].text(20)?.let { value -> Readable.Kind.entries.firstOrNull { it.name == value.uppercase() } }
                ?.takeIf { it in setOf(Readable.Kind.GUIDE, Readable.Kind.PRACTICE, Readable.Kind.MOTION) } ?: Readable.Kind.GUIDE
            val sources = (data["sources"] as? JsonArray)?.take(8)?.mapNotNull { value ->
                val obj = value as? JsonObject ?: return@mapNotNull null
                val url = obj["url"].text(1000)?.takeIf { it.matches(Regex("https://[A-Za-z0-9.-]+(?::[0-9]+)?(?:/[^\\s]*)?")) } ?: return@mapNotNull null
                val name = obj["title"].text(200) ?: return@mapNotNull null
                val scope = obj["scope"].text(500) ?: return@mapNotNull null
                Readable.Source(name, url, scope)
            }.orEmpty()
            Readable(
                id = "editorial_$key", kind = kind, title = title,
                eyebrow = data["eyebrow"].text(150) ?: "From the library", quote = null, sections = sections,
                related = data["related"].strings(6, 100).filter { it != "editorial_$key" }.distinct().ifEmpty { listOf("guide_showing_work", "guide_reading_rhythm", "practice_evening") },
                sources = sources, topics = data["topics"].strings(8, 20).filter { it in setOf("self", "love", "work", "money", "mind", "path") }.toSet(),
                searchTerms = item["tags"].strings(20, 40).toSet(), reflectionPrompt = data["reflectionPrompt"].text(500).orEmpty(),
            )
        }.distinctBy { it.id }
        if (articles.isNotEmpty() && parsed.isEmpty()) null else parsed
    }.getOrNull()
}
