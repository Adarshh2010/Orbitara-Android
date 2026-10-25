package com.orbitara.astrology.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class ReadingLanguage(val code: String, val nativeName: String, val englishName: String, val glyph: String, val rtl: Boolean = false) {
    ENGLISH("en", "English", "English", "Aa"),
    HINDI("hi", "हिन्दी", "Hindi", "अ"),
    SPANISH("es", "Español", "Spanish", "Ñ"),
    GERMAN("de", "Deutsch", "German", "Ä"),
    FRENCH("fr", "Français", "French", "Ç"),
    PORTUGUESE("pt", "Português", "Portuguese", "Ã"),
    ARABIC("ar", "العربية", "Arabic", "ع", rtl = true),
    CHINESE("zh", "中文", "Chinese", "文"),
    JAPANESE("ja", "日本語", "Japanese", "あ");

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

/** Reading language is independent of the device locale and the Ask conversation language. */
object ReadingLanguagePreferences {
    private const val PREFS = "reading_preferences"
    private const val KEY = "language"
    private val mutableLanguage = MutableStateFlow(ReadingLanguage.ENGLISH)
    val language: StateFlow<ReadingLanguage> = mutableLanguage
    @Volatile private var initialized = false

    @Synchronized fun initialize(context: Context) {
        if (initialized) return
        mutableLanguage.value = ReadingLanguage.fromCode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
        initialized = true
    }

    fun choose(context: Context, language: ReadingLanguage) {
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.code).commit()) { "Language preference could not be saved" }
        mutableLanguage.value = language
    }
}

internal interface ReadingTranslator : AutoCloseable {
    suspend fun prepare()
    suspend fun translate(text: String): String
}

private class DeviceReadingTranslator(language: ReadingLanguage) : ReadingTranslator {
    private val client = Translation.getClient(TranslatorOptions.Builder()
        .setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(language.code).build())
    override suspend fun prepare() { withTimeout(120_000) { client.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitResult() } }
    override suspend fun translate(text: String): String = client.translate(text).awaitResult()
    override fun close() = client.close()
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
    addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}

/** Models persist on-device; personal translated text is cached only in process memory. */
internal class ReadingTranslationRepository(private val factory: (ReadingLanguage) -> ReadingTranslator) {
    private val mutex = Mutex()
    private val cache = object : android.util.LruCache<String, String>(3_000_000) {
        override fun sizeOf(key: String, value: String) = key.length * 2 + value.length * 2
    }

    suspend fun translate(sources: List<String>, language: ReadingLanguage): Map<String, String> = withContext(Dispatchers.Default) {
        val unique = sources.filter { it.isNotBlank() }.distinct()
        if (language == ReadingLanguage.ENGLISH) return@withContext unique.associateWith { it }
        mutex.withLock {
            val result = LinkedHashMap<String, String>()
            val missing = unique.filter { source ->
                val translated = cache.get(key(language, source))
                if (translated != null) result[source] = translated
                translated == null
            }
            if (missing.isNotEmpty()) factory(language).use { translator ->
                translator.prepare()
                for (source in missing) {
                    // Paragraph boundaries survive translation and preserve the page's rhythm.
                    val translated = translationChunks(source).joinTranslated(translator)
                    check(translated.isNotBlank()) { "Empty translation" }
                    cache.put(key(language, source), translated)
                    result[source] = translated
                }
            }
            result
        }
    }

    private fun key(language: ReadingLanguage, text: String): String = language.code + ":" +
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private suspend fun List<String>.joinTranslated(translator: ReadingTranslator): String {
        val out = ArrayList<String>(size)
        for (chunk in this) out += translator.translate(chunk)
        return out.joinToString("\n\n")
    }
}

/** Bound model requests without dropping words or splitting a supplementary Unicode character. */
internal fun translationChunks(source: String, limit: Int = 3_000): List<String> {
    require(limit >= 2)
    val chunks = mutableListOf<String>()
    source.split(Regex("\n\\s*\n")).filter { it.isNotBlank() }.forEach { paragraph ->
        var rest = paragraph.trim()
        while (rest.length > limit) {
            var end = rest.lastIndexOf(' ', limit).takeIf { it >= limit / 2 } ?: limit
            if (Character.isHighSurrogate(rest[end - 1]) && Character.isLowSurrogate(rest[end])) end--
            chunks += rest.substring(0, end).trimEnd()
            rest = rest.substring(end).trimStart()
        }
        if (rest.isNotBlank()) chunks += rest
    }
    return chunks
}

internal val ReadingTranslations = ReadingTranslationRepository(::DeviceReadingTranslator)
