package com.orbitara.astrology.data

import kotlinx.serialization.json.*
import kotlin.math.floor
import kotlin.math.hypot

/** The backend palm contract, shared across platforms. Missing observations never get scores. */
object PalmReadingContract {
    private val areas = listOf("life", "heart", "head", "mounts")
    private fun JsonElement?.number(): Double? = (this as? JsonPrimitive)?.takeUnless { it.isString }
        ?.doubleOrNull?.takeIf { it.isFinite() }
    private fun JsonElement?.percent(): Int? = number()?.takeIf { it in 0.0..100.0 }?.let { floor(it + 0.5).toInt() }
    private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Null is a failed response, never a valid palm with invented fallback writing. */
    fun normalize(raw: String): String? {
        if (raw.length > 512_000) return null
        val root = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
        val flag = (root["isValidPalm"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: return null
        val fields = listOf("lifeLine", "heartLine", "headLine", "mounts")
        val texts = fields.associateWith { root[it].string()?.trim().orEmpty() }
        if (flag && fields.any { root[it].string()?.length !in 1..2800 || texts.getValue(it).isBlank() }) return null
        return buildJsonObject {
            put("isValidPalm", flag)
            fields.forEach { put(it, if (flag) texts.getValue(it) else "") }
            val seen = mutableSetOf<String>()
            put("traces", buildJsonArray {
                if (flag) (root["traces"] as? JsonArray).orEmpty().take(100).forEach { entry ->
                    val trace = entry as? JsonObject ?: return@forEach
                    val id = trace["id"].string() ?: return@forEach
                    if (id !in areas.take(3) || id in seen) return@forEach
                    val points = trace["points"] as? JsonArray ?: return@forEach
                    if (points.size !in 3..24) return@forEach
                    val pairs = points.mapNotNull { point ->
                        val p = point as? JsonArray ?: return@mapNotNull null
                        if (p.size != 2) return@mapNotNull null
                        val x = p[0].number()?.takeIf { it in 0.0..1.0 } ?: return@mapNotNull null
                        val y = p[1].number()?.takeIf { it in 0.0..1.0 } ?: return@mapNotNull null
                        x to y
                    }
                    if (pairs.size != points.size) return@forEach
                    val length = pairs.zipWithNext().sumOf { (a, b) -> hypot(a.first - b.first, a.second - b.second) }
                    if (length !in 0.025..2.0) return@forEach
                    seen += id
                    add(buildJsonObject { put("id", id); put("points", points) })
                }
            })
            put("metrics", buildJsonObject {
                if (flag) areas.forEach { id ->
                    val m = (root["metrics"] as? JsonObject)?.get(id) as? JsonObject ?: return@forEach
                    val clarity = m["clarity"].percent() ?: return@forEach
                    put(id, buildJsonObject {
                        put("clarity", clarity)
                        if (clarity >= 25) m["strength"].percent()?.let { put("strength", it) }
                        m["length"].string()?.takeIf { it in setOf("short", "medium", "long") }?.let { put("length", it) }
                    })
                }
            })
        }.toString()
    }
}
