package com.orbitara.astrology.storeshots

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.PartnerProfile
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.viewmodel.ChatMessage
import java.time.LocalDate

/**
 * Account state for the listing: a Pro subscriber with the chart and dossier unlocked, so the
 * captures show the product rather than its paywalls and no price appears in the artwork.
 */
object StoreShotSeeds {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    fun account() {
        // Firebase Sessions binds a service Robolectric does not provide and fails on its own
        // background thread; that has nothing to do with what is being drawn.
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (t.name.contains("main")) throw e
        }
        if (com.google.firebase.FirebaseApp.getApps(ctx).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(ctx)
        }
        UserManager.saveProfile(ctx, StoreShotHarness.demoProfile)
        runCatching { SubscriptionManager.initialize(ctx) }
        SubscriptionManager.debugSetPremium(true)
        SubscriptionManager.debugSetNatalChartUnlocked(true)
        SubscriptionManager.debugSetForecast2027Unlocked(true)
        SubscriptionManager.debugSetCompatibilityUnlocked(true)
    }

    /**
     * Today's shared Pisces reading, in the exact shape the backend returns. The Moon position
     * it describes is the one the app itself computes for the capture date (Moon in Aries, the
     * money house counted from Pisces).
     */
    fun horoscope() {
        val result = CosmicOracleManager.DailyHoroscopeResult(
            headline = "Clear Heart, Careful Wallet",
            text = "The Moon moves through Aries, your house of money, and it brings a restless, want-it-now energy. " +
                "Your read on people is sharp today, but your read at checkout is not. The pull toward impulse " +
                "buys peaks this evening, so give anything in your cart a night before you pay. At work, one honest " +
                "conversation clears the air.",
            loveScore = 0.78f,
            mindScore = 0.71f,
            careerScore = 0.66f,
            categoryScores = mapOf(
                "finances" to 0.34f, "relationship" to 0.78f, "career" to 0.66f, "mind" to 0.71f,
                "health" to 0.62f, "travel" to 0.55f, "family" to 0.74f, "friends" to 0.69f,
                "status" to 0.58f, "physique" to 0.6f,
            ),
            why = "The Moon in Aries is crossing your 2nd house of money and possessions.",
            todo = "Wait a day before any purchase you did not plan.",
            mood = "Restless",
            luckyColor = "Sea green",
            luckyNumber = 7,
            focus = "Money",
            embrace = listOf("A 24-hour pause", "One honest talk"),
            release = listOf("Late-night carts", "Retail therapy"),
        )
        val key = DailyHoroscopeRepository.dateKeyOf(LocalDate.now())
        UserManager.saveDailyHoroscope(ctx, "Pisces", key, result)
        runCatching {
            val f = DailyHoroscopeRepository::class.java.getDeclaredField("inMemoryCache")
            f.isAccessible = true
            (f.get(DailyHoroscopeRepository) as MutableMap<*, *>).clear()
        }
    }

    fun partner() {
        PartnerManager.savePartner(
            ctx,
            PartnerProfile(name = "Hen", birthDay = 22, birthMonth = 6, birthYear = "1994", zodiacSign = getZodiacByMonth(6, 22)),
        )
    }

    fun conversation() {
        val q = System.getProperty("storeshots.question") ?: "Will I ever get over my ex?"
        val a = "Yes, and you are closer than it feels. Your Moon in Sagittarius heals by moving: new places, new people, new plans.\n\n" +
            "Venus turns retrograde on 3 October, which often brings an ex back to mind. Treat it as a review, not a sign to reach out.\n\n" +
            "Try this: write the message you want to send, then keep it in your journal instead."
        val history = mapOf(
            "Astrology" to listOf(
                ChatMessage(id = "u1", sender = "user", text = q),
                ChatMessage(
                    id = "c1", sender = "cosmos", text = a,
                    followUps = listOf("Is my ex thinking about me?", "When will I meet someone new?"),
                ),
            )
        )
        UserManager.saveFullChatHistory(ctx, history)
    }
}
