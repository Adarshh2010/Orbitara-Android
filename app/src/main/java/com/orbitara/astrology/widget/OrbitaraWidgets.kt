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

    fun eyebrow() = TextStyle(color = gold, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    fun serif(size: Int, italic: Boolean = false) = TextStyle(
        color = ink, fontSize = size.sp, fontFamily = FontFamily.Serif,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    )
    fun body(size: Int = 13) = TextStyle(color = inkSoft, fontSize = size.sp)
}

/** The card every widget sits on. */
@Composable
internal fun WidgetCard(open: Intent, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(WidgetTheme.paper)
            .padding(16.dp).clickable(actionStartActivity(open)),
    ) { content() }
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
        val disc = sky?.let { moonBitmap(it.illuminatedFraction.toFloat(), it.isWaxing, 220, night) }
        provideContent {
            WidgetCard(openApp(context, "orbitara://today")) {
                Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TONIGHT'S MOON", style = WidgetTheme.eyebrow())
                    Spacer(GlanceModifier.height(8.dp))
                    if (disc != null) Image(ImageProvider(disc), "Moon phase", GlanceModifier.size(64.dp))
                    Spacer(GlanceModifier.height(8.dp))
                    Text(sky?.phaseName ?: "Open Orbitara", style = WidgetTheme.serif(17), maxLines = 1)
                    if (sky != null) {
                        val sign = sky.moonSignWestern.takeIf { it.isNotBlank() }?.let { " · in $it" }.orEmpty()
                        Text("${sky.illuminatedPercent}% lit$sign", style = WidgetTheme.body(12), maxLines = 1)
                    }
                }
            }
        }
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
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ASK TODAY · ${topic.uppercase(Locale.getDefault())}", style = WidgetTheme.eyebrow(), modifier = GlanceModifier.defaultWeight())
                        Text(
                            "Another",
                            style = TextStyle(color = WidgetTheme.gold, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.cornerRadius(12.dp).background(WidgetTheme.pill)
                                .padding(horizontal = 10.dp, vertical = 4.dp).clickable(actionRunCallback<NextQuestionAction>()),
                        )
                    }
                    Spacer(GlanceModifier.height(10.dp))
                    Text(question, style = WidgetTheme.serif(19), maxLines = 3, modifier = GlanceModifier.defaultWeight())
                    Text("Tap to ask, answered from your chart", style = WidgetTheme.body(11), maxLines = 1)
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
        provideContent {
            WidgetCard(openApp(context, "orbitara://explore")) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Text("YOUR NUMBER TODAY", style = WidgetTheme.eyebrow())
                    Spacer(GlanceModifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(number?.toString() ?: "–", style = TextStyle(color = WidgetTheme.gold, fontSize = 40.sp, fontFamily = FontFamily.Serif))
                        Spacer(GlanceModifier.width(10.dp))
                        Text(dateLine, style = WidgetTheme.body(11), maxLines = 2)
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    Text(meaning ?: "Add your birth date in Orbitara to see your number.", style = WidgetTheme.serif(14, italic = true), maxLines = 3)
                }
            }
        }
    }
}

class PersonalDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PersonalDayWidget()
}
