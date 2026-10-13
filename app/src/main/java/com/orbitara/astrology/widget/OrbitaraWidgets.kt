package com.orbitara.astrology.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import com.orbitara.astrology.ui.components.sky.SkyPlate
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNight
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.data.AskQuestionBank
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.NumerologyEngine
import com.orbitara.astrology.data.UserManager
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Orbitara's home-screen widgets, in the app's own look: night paper with gold in dark mode,
 * parchment with ink in light mode, a serif line where the app would use one. Every figure is
 * computed on the device (the Moon, the personal day) or is the reading the app already showed;
 * nothing is invented for decoration.
 */
internal object WidgetTheme {
    val paper: ColorProvider = DayNight(day = Color(0xFFF7F2E8), night = Color(0xFF0F0E15))
    val ink: ColorProvider = DayNight(day = Color(0xFF261F17), night = Color(0xFFF2EBDD))
    val inkSoft: ColorProvider = DayNight(day = Color(0xFF6B5E4E), night = Color(0xFFB7AE9F))
    val gold: ColorProvider = DayNight(day = Color(0xFF8C6720), night = Color(0xFFD9B75E))
    val pill: ColorProvider = DayNight(day = Color(0xFFEDE3D0), night = Color(0xFF1D1B25))
    val engraving: ColorProvider = DayNight(day = Color(0x2E4A3828), night = Color(0x3DD9B75E))
    val onGold: ColorProvider = DayNight(day = Color(0xFFFFFCF5), night = Color(0xFF14120F))

    fun eyebrow() = TextStyle(color = gold, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    fun serif(size: Int, italic: Boolean = false) = TextStyle(
        color = ink, fontSize = size.sp, fontFamily = FontFamily.Serif,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    )
    fun body(size: Int = 13) = TextStyle(color = inkSoft, fontSize = size.sp)
}

/**
 * The card every widget sits on: paper, then the sign's engraved constellation faint at the
 * right edge (the same plates the app uses), then the content.
 *
 * The engraving is pre-drawn into a bitmap at a fixed faint gold, faded out toward the words.
 * Some launchers ignore a widget image's colour filter and drew the plate at full white, right
 * over the text; a baked bitmap looks the same on every launcher and in both themes.
 */
@Composable
internal fun WidgetCard(open: Intent, plate: SkyPlate? = null, content: @Composable () -> Unit) {
    val context = androidx.glance.LocalContext.current
    val art = plate?.let { WidgetPlateArt.bitmap(context, it.night) }
    Box(
        modifier = GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(WidgetTheme.paper)
            .clickable(actionStartActivity(open)),
    ) {
        if (art != null) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                Image(
                    provider = ImageProvider(art),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.fillMaxHeight(),
                )
            }
        }
        Box(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) { content() }
    }
}

/** The faint, pre-tinted plate behind a widget. One small bitmap per plate, cached. */
internal object WidgetPlateArt {
    /** Warm gold that sits quietly on both the cream and the night paper. */
    private const val TINT = 0xFFC2A15E.toInt()
    /** About 17% opacity: present as texture, never competing with the words. */
    private const val ALPHA = 44
    private const val MAX_SIDE = 480
    private val cache = android.util.LruCache<Int, Bitmap>(4)

    fun bitmap(context: Context, res: Int): Bitmap? {
        cache.get(res)?.let { return it }
        return runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inScaled = false }
            val src = android.graphics.BitmapFactory.decodeResource(context.resources, res, opts) ?: return null
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(src.width, src.height))
            val w = (src.width * scale).toInt().coerceAtLeast(1)
            val h = (src.height * scale).toInt().coerceAtLeast(1)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.PorterDuffColorFilter(TINT, android.graphics.PorterDuff.Mode.SRC_IN)
                alpha = ALPHA
            }
            canvas.drawBitmap(src, null, android.graphics.Rect(0, 0, w, h), paint)
            // Fade the left side away so the words always sit on clean paper.
            val fade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(
                    0f, 0f, w * 0.6f, 0f,
                    0x00FFFFFF, 0xFFFFFFFF.toInt(), Shader.TileMode.CLAMP,
                )
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fade)
            if (src != out) src.recycle()
            out
        }.getOrNull()?.also { cache.put(res, it) }
    }
}

internal fun openApp(context: Context, link: String? = null): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        if (link != null) data = Uri.parse(link)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

/** Keeps every widget current and lets the app place one on the home screen. */
object OrbitaraWidgets {
    enum class Kind(val receiver: Class<out GlanceAppWidgetReceiver>) {
        TODAY(DailyHoroscopeWidgetReceiver::class.java),
        MOON(CosmicGlanceWidgetProvider::class.java),
        QUESTION(QuestionWidgetReceiver::class.java),
        NUMBER(PersonalDayWidgetReceiver::class.java),
    }

    suspend fun refreshAll(context: Context) {
        runCatching { DailyHoroscopeWidget().updateAll(context) }
        runCatching { MoonWidget().updateAll(context) }
        runCatching { QuestionWidget().updateAll(context) }
        runCatching { PersonalDayWidget().updateAll(context) }
    }

    fun canPin(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)
    }

    /** Asks the launcher to place [kind]; false when the launcher can't pin widgets. */
    fun requestPin(context: Context, kind: Kind): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val manager = AppWidgetManager.getInstance(context)
            manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(ComponentName(context, kind.receiver), null, null)
        }.getOrDefault(false)
    }

    fun placedCount(context: Context): Int = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        Kind.entries.sumOf { manager.getAppWidgetIds(ComponentName(context, it.receiver)).size }
    }.getOrDefault(0)
}

// ── Moon ─────────────────────────────────────────────────────────────────────────

class MoonWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val zone = ZoneId.systemDefault()
        // Phase, light and sign do not depend on where the reader is; rise and set are not shown.
        val sky = runCatching { LocalMoon.at(0.0, 0.0, zone) }.getOrNull()
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val disc = sky?.let { moonBitmap(it.illuminatedFraction.toFloat(), it.isWaxing, 240, night) }
        val next = sky?.let { nextPhaseLine(it.ageDays) }
        provideContent {
            WidgetCard(openApp(context, "orbitara://today")) {
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    if (disc != null) Image(ImageProvider(disc), "Tonight's Moon", GlanceModifier.size(78.dp))
                    Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text("TONIGHT", style = WidgetTheme.eyebrow())
                        Spacer(GlanceModifier.height(2.dp))
                        Text(sky?.phaseName ?: "Open Orbitara", style = WidgetTheme.serif(19), maxLines = 2)
                        if (sky != null) {
                            val sign = sky.moonSignWestern.takeIf { it.isNotBlank() }?.let { " · in $it" }.orEmpty()
                            Text("${sky.illuminatedPercent}% lit$sign", style = WidgetTheme.body(12), maxLines = 1)
                        }
                        if (next != null) {
                            Spacer(GlanceModifier.height(4.dp))
                            Text(next, style = TextStyle(color = WidgetTheme.gold, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** "Full Moon in 3 days" from the Moon's age in the 29.53-day cycle. */
internal fun nextPhaseLine(ageDays: Double): String {
    val synodic = 29.530588853
    val toFull = (synodic / 2.0 - ageDays).let { if (it < 0) it + synodic else it }
    val toNew = synodic - ageDays
    val (name, days) = if (toFull <= toNew) "Full Moon" to toFull else "New Moon" to toNew
    val n = Math.round(days).toInt()
    return when {
        n <= 0 -> "$name today"
        n == 1 -> "$name tomorrow"
        else -> "$name in $n days"
    }
}

/** A lit disc for [fraction] of the Moon: limb on the lit side, terminator back across it. */
internal fun moonBitmap(fraction: Float, waxing: Boolean, sizePx: Int, night: Boolean): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val r = sizePx * 0.40f
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx, cy, sizePx / 2f, intArrayOf(0x40D9B75E, 0x00D9B75E), null, Shader.TileMode.CLAMP)
    }
    canvas.drawCircle(cx, cy, sizePx / 2f, glow)
    canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (night) 0xFF26232E.toInt() else 0xFFD9CFBC.toInt() })
    val f = fraction.coerceIn(0f, 1f)
    if (f > 0.01f) {
        val side = if (waxing) 1f else -1f
        val path = Path()
        val steps = 48
        for (i in 0..steps) {
            val t = Math.PI * i / steps
            val x = cx + side * r * sin(t).toFloat()
            val y = cy - r * cos(t).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val t = Math.PI * i / steps
            path.lineTo(cx + side * r * (1f - 2f * f) * sin(t).toFloat(), cy - r * cos(t).toFloat())
        }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.4f,
                intArrayOf(0xFFFBF5E6.toInt(), 0xFFE7DABD.toInt()), null, Shader.TileMode.CLAMP)
        })
    }
    canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = sizePx * 0.008f; color = 0x66D9B75E
    })
    return bmp
}

// ── Question of the day ───────────────────────────────────────────────────────

private const val QUESTION_PREFS = "orbitara_widget_question"
private const val KEY_OFFSET = "offset"

/** One real-life question a day from the Ask bank; "Another" turns to the next one. */
internal fun widgetQuestion(date: LocalDate, offset: Int): Pair<String, String> {
    val topics = AskQuestionBank.topics.filterNot { it.isPro }
    val all = topics.flatMap { topic -> AskQuestionBank.questions(topic, null).map { topic.label to it } }
    val index = Math.floorMod(date.toEpochDay().toInt() * 7 + offset, all.size)
    return all[index]
}

class QuestionWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val offset = context.getSharedPreferences(QUESTION_PREFS, Context.MODE_PRIVATE).getInt(KEY_OFFSET, 0)
        val (topic, question) = widgetQuestion(LocalDate.now(), offset)
        val link = "orbitara://ask?prefill=" + Uri.encode(question)
        provideContent {
            WidgetCard(openApp(context, link)) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Text("ASK TODAY · ${topic.uppercase(Locale.getDefault())}", style = WidgetTheme.eyebrow(), maxLines = 1)
                    Spacer(GlanceModifier.height(8.dp))
                    Text("\u201C$question\u201D", style = WidgetTheme.serif(20, italic = true), maxLines = 3, modifier = GlanceModifier.defaultWeight())
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Ask now",
                            style = TextStyle(color = WidgetTheme.onGold, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.cornerRadius(14.dp).background(WidgetTheme.gold)
                                .padding(horizontal = 14.dp, vertical = 6.dp).clickable(actionStartActivity(openApp(context, link))),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            "Another",
                            style = TextStyle(color = WidgetTheme.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.cornerRadius(14.dp).background(WidgetTheme.pill)
                                .padding(horizontal = 14.dp, vertical = 6.dp).clickable(actionRunCallback<NextQuestionAction>()),
                        )
                    }
                }
            }
        }
    }
}

class NextQuestionAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prefs = context.getSharedPreferences(QUESTION_PREFS, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_OFFSET, prefs.getInt(KEY_OFFSET, 0) + 1).apply()
        QuestionWidget().update(context, glanceId)
    }
}

class QuestionWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuestionWidget()
}

// ── Personal day ──────────────────────────────────────────────────────────────

class PersonalDayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
        val today = LocalDate.now()
        val number = profile?.let { NumerologyEngine.personalDay(it.birthDay, it.birthMonth, today) }
        val meaning = number?.let(NumerologyEngine::personalDayMeaning)
        val dateLine = today.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
        val plate = profile?.zodiacSign?.name?.let(SkyPlate::forSign)
        provideContent {
            WidgetCard(openApp(context, "orbitara://explore"), plate) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Text("YOUR DAY NUMBER", style = WidgetTheme.eyebrow(), maxLines = 1)
                    Text(dateLine, style = WidgetTheme.body(11), maxLines = 1)
                    Spacer(GlanceModifier.defaultWeight())
                    Text(number?.toString() ?: "\u2013", style = TextStyle(color = WidgetTheme.gold, fontSize = 44.sp, fontFamily = FontFamily.Serif))
                    Text(meaning ?: "Add your birth date in Orbitara to see it.", style = WidgetTheme.serif(13, italic = true), maxLines = 3)
                }
            }
        }
    }
}

class PersonalDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PersonalDayWidget()
}
