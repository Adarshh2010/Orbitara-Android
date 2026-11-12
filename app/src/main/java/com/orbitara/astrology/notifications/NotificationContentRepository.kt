package com.orbitara.astrology.notifications

enum class NotificationCategory {
    HOROSCOPE,
    TAROT,
    DAILY_CARD,
    RELATIONSHIP,
    ASK,
    NATAL,
    CELESTIAL,
    COMPATIBILITY,
    PRO,
    NATAL_PDF,
    YOUR_2027,
    REENGAGEMENT,
    WEEKLY,
    STREAK,
    DISCOVERY
}

enum class NotificationPriority {
    CRITICAL,
    HIGH,
    NORMAL,
    LOW
}

enum class TimeWindow {
    MORNING,    // 07:30 - 10:00
    MIDDAY,     // 12:00 - 14:30
    AFTERNOON,  // 16:00 - 18:00
    EVENING,    // 18:30 - 21:00
    NIGHT,      // 21:00 - 22:30
    ANY
}

enum class ContextRequirement {
    HAS_PARTNER,
    NON_PRO,
    HAS_NATAL,
    NON_BOUGHT_REPORT,
    NON_BOUGHT_PDF,
    NON_BOUGHT_2027,
    HAS_STREAK
}

data class NotificationTemplate(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val body: String,
    val deepLink: String,
    val priority: NotificationPriority = NotificationPriority.NORMAL,
    val cooldownHours: Int = 24,
    val preferredWindow: TimeWindow = TimeWindow.ANY,
    val requiredContext: Set<ContextRequirement> = emptySet(),
    val autoAskQuestionTemplate: String? = null,
    val isShareable: Boolean = false,
    val experimentGroup: String? = null
)

object NotificationContentRepository {

    val TEMPLATES: List<NotificationTemplate> = listOf(

        // ── 0. CO-STAR STYLE DAILY REFLECTIONS (Viral Epigrams) ──────────────
        NotificationTemplate(
            id = "daily_cosmic_epigram",
            category = NotificationCategory.HOROSCOPE,
            title = "{dailyQuote}",
            body = "Focus: {dailyFocus}. Grounding: {dailyGrounding}",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            priority = NotificationPriority.HIGH,
            cooldownHours = 24,
            isShareable = true
        ),
        NotificationTemplate(
            id = "daily_midday_reflection",
            category = NotificationCategory.DAILY_CARD,
            title = "{dailyQuote}",
            body = "Today's action: {dailyGrounding}",
            deepLink = "orbitara://explore",
            preferredWindow = TimeWindow.MIDDAY,
            priority = NotificationPriority.NORMAL,
            cooldownHours = 24,
            isShareable = true
        ),

        // ── 1. HOROSCOPE (Morning Focus) ──────────────────────────────────────
        NotificationTemplate(
            id = "horoscope_theme",
            category = NotificationCategory.HOROSCOPE,
            title = "Your day has a theme.",
            body = "See what your chart says deserves your attention today.",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "horoscope_busy",
            category = NotificationCategory.HOROSCOPE,
            title = "Before the day gets busy...",
            body = "Take a quiet look at your personalized daily reading.",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "horoscope_perspective",
            category = NotificationCategory.HOROSCOPE,
            title = "Today's perspective is waiting.",
            body = "One clear insight for your day, calibrated to your chart.",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "horoscope_small_shift",
            category = NotificationCategory.HOROSCOPE,
            title = "One small shift.",
            body = "Where today goes easy for you, and where it doesn't.",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "horoscope_keep_in_mind",
            category = NotificationCategory.HOROSCOPE,
            title = "Something to keep in mind today.",
            body = "Your daily reading is ready with actionable clarity.",
            deepLink = "orbitara://horoscope",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),

        // ── 2. TAROT (Unhurried Reflection) ──────────────────────────────────
        NotificationTemplate(
            id = "tarot_pull_card",
            category = NotificationCategory.TAROT,
            title = "Pull a card?",
            body = "There's a question you've been carrying. Let the cards offer a perspective.",
            deepLink = "orbitara://tarot",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "tarot_waiting",
            category = NotificationCategory.TAROT,
            title = "Your card is waiting.",
            body = "Take a quiet minute and see what comes up for you today.",
            deepLink = "orbitara://tarot",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "tarot_dont_overthink",
            category = NotificationCategory.TAROT,
            title = "Don't overthink it.",
            body = "Ask the cards what you might want to notice right now.",
            deepLink = "orbitara://tarot",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "tarot_one_card",
            category = NotificationCategory.TAROT,
            title = "One card. One question.",
            body = "Open Tarot and see where the reflection takes you.",
            deepLink = "orbitara://tarot",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 48,
            isShareable = true
        ),
        NotificationTemplate(
            id = "tarot_tonight",
            category = NotificationCategory.TAROT,
            title = "Tonight's card might be interesting.",
            body = "Draw a card before winding down your evening.",
            deepLink = "orbitara://tarot",
            preferredWindow = TimeWindow.NIGHT,
            cooldownHours = 48
        ),

        // ── 3. DAILY CELESTIAL CARD ──────────────────────────────────────────
        NotificationTemplate(
            id = "daily_card_here",
            category = NotificationCategory.DAILY_CARD,
            title = "Today's card is face down.",
            body = "One thought for today, chosen for your Orbitara.",
            deepLink = "orbitara://daily-card",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48,
            isShareable = true
        ),
        NotificationTemplate(
            id = "daily_card_perspective",
            category = NotificationCategory.DAILY_CARD,
            title = "A little perspective for today.",
            body = "One card, one thought for today. Turn it over.",
            deepLink = "orbitara://daily-card",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 48
        ),

        // ── 4. RELATIONSHIPS (Intelligent, Empathetic Curiosity) ─────────────
        NotificationTemplate(
            id = "rel_on_your_mind",
            category = NotificationCategory.RELATIONSHIP,
            title = "{partnerName} has been on your mind.",
            body = "Want another perspective before you make your next move?",
            deepLink = "orbitara://ask?prefill=What%20would%20be%20a%20thoughtful%20way%20to%20approach%20things%20with%20{partnerName}%20right%20now%3F",
            preferredWindow = TimeWindow.MIDDAY,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What would be a thoughtful way to approach things with {partnerName} right now?",
            cooldownHours = 72,
            experimentGroup = "partner_opener"
        ),
        NotificationTemplate(
            id = "rel_thinking_about",
            category = NotificationCategory.RELATIONSHIP,
            title = "Thinking about {partnerName}?",
            body = "Ask Orbitara what might be worth considering today.",
            deepLink = "orbitara://ask?prefill=What%20should%20I%20consider%20before%20my%20next%20conversation%20with%20{partnerName}%3F",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What should I consider before my next conversation with {partnerName}?",
            cooldownHours = 72,
            experimentGroup = "partner_opener"
        ),
        NotificationTemplate(
            id = "rel_thoughtful_thing",
            category = NotificationCategory.RELATIONSHIP,
            title = "One thoughtful thing for {partnerName}.",
            body = "Ask Orbitara what you could do differently today.",
            deepLink = "orbitara://ask?prefill=What%27s%20one%20thoughtful%20thing%20I%20could%20do%20for%20{partnerName}%20this%20week%3F",
            preferredWindow = TimeWindow.AFTERNOON,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What's one thoughtful thing I could do for {partnerName} this week?",
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "rel_not_sure_say",
            category = NotificationCategory.RELATIONSHIP,
            title = "Not sure what to say to {partnerName}?",
            body = "Start with a question and get a grounded suggestion.",
            deepLink = "orbitara://ask?prefill=How%20can%20I%20start%20a%20meaningful%20conversation%20with%20{partnerName}%20without%20it%20feeling%20awkward%3F",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "How can I start a meaningful conversation with {partnerName} without it feeling awkward?",
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "rel_before_you_text",
            category = NotificationCategory.RELATIONSHIP,
            title = "Before you text {partnerName}...",
            body = "Take a second perspective with Orbitara.",
            deepLink = "orbitara://ask?prefill=What%20should%20I%20keep%20in%20mind%20before%20reaching%20out%20to%20{partnerName}%3F",
            preferredWindow = TimeWindow.NIGHT,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What should I keep in mind before reaching out to {partnerName}?",
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "rel_dynamic_layers",
            category = NotificationCategory.RELATIONSHIP,
            title = "{partnerName} + you.",
            body = "There's more to your dynamic than a simple compatibility score.",
            deepLink = "orbitara://compatibility",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            cooldownHours = 96
        ),
        NotificationTemplate(
            id = "rel_where_to_take",
            category = NotificationCategory.RELATIONSHIP,
            title = "Wondering where to take {partnerName}?",
            body = "Tell Orbitara what you're thinking and get thoughtful ideas.",
            deepLink = "orbitara://ask?prefill=What%20would%20be%20a%20great%20date%20or%20hangout%20idea%20for%20{partnerName}%3F",
            preferredWindow = TimeWindow.AFTERNOON,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What would be a great date or hangout idea for {partnerName}?",
            cooldownHours = 96
        ),
        NotificationTemplate(
            id = "rel_gift_idea",
            category = NotificationCategory.RELATIONSHIP,
            title = "Need a gift idea for {partnerName}?",
            body = "Ask Orbitara for thoughtful, personal ideas.",
            deepLink = "orbitara://ask?prefill=What%20is%20a%20thoughtful%20gift%20idea%20for%20{partnerName}%3F",
            preferredWindow = TimeWindow.MIDDAY,
            requiredContext = setOf(ContextRequirement.HAS_PARTNER),
            autoAskQuestionTemplate = "What is a thoughtful gift idea for {partnerName}?",
            cooldownHours = 96
        ),

        // ── 5. ASK / CHAT (Curiosity & Decision Framing) ───────────────────────
        NotificationTemplate(
            id = "ask_change_perspective",
            category = NotificationCategory.ASK,
            title = "One question could change the way you see it.",
            body = "Ask Orbitara whatever has been on your mind.",
            deepLink = "orbitara://ask",
            preferredWindow = TimeWindow.MIDDAY,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "ask_still_thinking",
            category = NotificationCategory.ASK,
            title = "Still thinking about it?",
            body = "Your question is probably worth asking. Talk it through.",
            deepLink = "orbitara://ask",
            preferredWindow = TimeWindow.EVENING,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "ask_ready",
            category = NotificationCategory.ASK,
            title = "Say what's on your mind.",
            body = "Orbitara is ready with a calm, grounded perspective.",
            deepLink = "orbitara://ask",
            preferredWindow = TimeWindow.NIGHT,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "ask_second_perspective",
            category = NotificationCategory.ASK,
            title = "Need another perspective?",
            body = "Ask Orbitara to look at your situation from another angle.",
            deepLink = "orbitara://ask",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "ask_before_decide",
            category = NotificationCategory.ASK,
            title = "Before you decide...",
            body = "Talk it through with Orbitara and find your footing.",
            deepLink = "orbitara://ask",
            preferredWindow = TimeWindow.MIDDAY,
            cooldownHours = 48
        ),

        // ── 6. NATAL CHART (Self-Discovery Depth) ──────────────────────────────
        NotificationTemplate(
            id = "natal_another_layer",
            category = NotificationCategory.NATAL,
            title = "Your chart has another layer.",
            body = "Go deeper into the placements that make your chart uniquely yours.",
            deepLink = "orbitara://natal",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "natal_beyond_sun",
            category = NotificationCategory.NATAL,
            title = "Beyond your Sun sign.",
            body = "Explore your Moon, Ascendant, and the quiet influences shaping you.",
            deepLink = "orbitara://natal",
            preferredWindow = TimeWindow.EVENING,
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "natal_revisiting",
            category = NotificationCategory.NATAL,
            title = "Something in your chart is worth revisiting.",
            body = "Open Orbitara and explore your active dasha period.",
            deepLink = "orbitara://natal",
            preferredWindow = TimeWindow.MIDDAY,
            cooldownHours = 72
        ),

        // ── 7. CELESTIAL & SKY EVENTS (Authentic Astronomy) ───────────────────
        NotificationTemplate(
            id = "celestial_look_up",
            category = NotificationCategory.CELESTIAL,
            title = "Look up.",
            body = "There's something interesting happening in your sky tonight.",
            deepLink = "orbitara://celestial",
            priority = NotificationPriority.HIGH,
            preferredWindow = TimeWindow.NIGHT,
            cooldownHours = 48,
            isShareable = true
        ),
        NotificationTemplate(
            id = "celestial_sky_story",
            category = NotificationCategory.CELESTIAL,
            title = "Tonight's sky has a story.",
            body = "See what's above you tonight and what it means for your week.",
            deepLink = "orbitara://celestial",
            priority = NotificationPriority.HIGH,
            preferredWindow = TimeWindow.NIGHT,
            cooldownHours = 48
        ),
        NotificationTemplate(
            id = "celestial_coming_up",
            category = NotificationCategory.CELESTIAL,
            title = "Something is shifting in the sky.",
            body = "A planetary transit is forming. Explore what it means.",
            deepLink = "orbitara://celestial",
            priority = NotificationPriority.HIGH,
            preferredWindow = TimeWindow.EVENING,
            cooldownHours = 48
        ),

        // ── 8. COMPATIBILITY (Dynamic Understanding) ───────────────────────────
        NotificationTemplate(
            id = "compat_more_layers",
            category = NotificationCategory.COMPATIBILITY,
            title = "Your connection has more layers.",
            body = "Explore the parts of your compatibility you haven't seen yet.",
            deepLink = "orbitara://compatibility",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_REPORT),
            cooldownHours = 120
        ),
        NotificationTemplate(
            id = "compat_surface",
            category = NotificationCategory.COMPATIBILITY,
            title = "You've seen the surface.",
            body = "Go deeper into your relationship dynamic with the full blueprint.",
            deepLink = "orbitara://compatibility/report",
            preferredWindow = TimeWindow.NIGHT,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_REPORT),
            cooldownHours = 120
        ),
        NotificationTemplate(
            id = "compat_full_picture",
            category = NotificationCategory.COMPATIBILITY,
            title = "Want the full picture?",
            body = "Your Compatibility Report brings the deeper relationship themes together.",
            deepLink = "orbitara://compatibility/report",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_REPORT),
            cooldownHours = 120
        ),

        // ── 9. NATAL PDF (Keepsake Chart Book) ────────────────────────────────
        NotificationTemplate(
            id = "pdf_more_than_screen",
            category = NotificationCategory.NATAL_PDF,
            title = "Your chart deserves more than a screen.",
            body = "Turn your natal chart into a personalized keepsake report you can keep.",
            deepLink = "orbitara://natal/pdf",
            preferredWindow = TimeWindow.AFTERNOON,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_PDF),
            cooldownHours = 168
        ),
        NotificationTemplate(
            id = "pdf_chart_book",
            category = NotificationCategory.NATAL_PDF,
            title = "Your personal chart book.",
            body = "Your Natal PDF brings every planetary placement together in one place.",
            deepLink = "orbitara://natal/pdf",
            preferredWindow = TimeWindow.MIDDAY,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_PDF),
            cooldownHours = 168
        ),

        // ── 10. YOUR 2027 (Annual Themes & Timelines) ─────────────────────────
        NotificationTemplate(
            id = "y2027_getting_closer",
            category = NotificationCategory.YOUR_2027,
            title = "2027 is getting closer.",
            body = "See what your personalized year ahead could look like.",
            deepLink = "orbitara://year-2027",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_2027),
            cooldownHours = 120
        ),
        NotificationTemplate(
            id = "y2027_taking_shape",
            category = NotificationCategory.YOUR_2027,
            title = "Your 2027 is taking shape.",
            body = "Explore the major themes, dasha periods, and turning points ahead.",
            deepLink = "orbitara://year-2027",
            preferredWindow = TimeWindow.MIDDAY,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_2027),
            cooldownHours = 120
        ),
        NotificationTemplate(
            id = "y2027_look_like",
            category = NotificationCategory.YOUR_2027,
            title = "What could 2027 look like for you?",
            body = "Open Your 2027 for a clear view of the upcoming planetary shifts.",
            deepLink = "orbitara://year-2027",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.NON_BOUGHT_2027),
            cooldownHours = 120
        ),

        // ── 11. PRO (Deep Analysis & Daily Questions) ────────────────────
        NotificationTemplate(
            id = "pro_getting_deeper",
            category = NotificationCategory.PRO,
            title = "You're getting deeper.",
            body = "Pro opens up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day and your full chart.",
            deepLink = "orbitara://pro",
            preferredWindow = TimeWindow.EVENING,
            requiredContext = setOf(ContextRequirement.NON_PRO),
            cooldownHours = 168
        ),
        NotificationTemplate(
            id = "pro_next_layer",
            category = NotificationCategory.PRO,
            title = "Your next layer is waiting.",
            body = "Go deeper into today's guidance with master-tier dasha analysis.",
            deepLink = "orbitara://pro",
            preferredWindow = TimeWindow.MIDDAY,
            requiredContext = setOf(ContextRequirement.NON_PRO),
            cooldownHours = 168
        ),
        NotificationTemplate(
            id = "pro_exploring_more",
            category = NotificationCategory.PRO,
            title = "There's more to explore in your chart.",
            body = "Every house, nakshatra and timing window, read for you with Pro.",
            deepLink = "orbitara://pro",
            preferredWindow = TimeWindow.AFTERNOON,
            requiredContext = setOf(ContextRequirement.NON_PRO),
            cooldownHours = 168
        ),

        // ── 12. RE-ENGAGEMENT (Warm, Non-Guilt Re-entry) ──────────────────────
        NotificationTemplate(
            id = "reengage_d1_3",
            category = NotificationCategory.REENGAGEMENT,
            title = "Your Orbitara is still here.",
            body = "Take a quiet moment whenever you're ready.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.EVENING,
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "reengage_d4_7",
            category = NotificationCategory.REENGAGEMENT,
            title = "There's something new to explore.",
            body = "Your sky has shifted. See what today's chart brings forward.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 96
        ),
        NotificationTemplate(
            id = "reengage_d8_14",
            category = NotificationCategory.REENGAGEMENT,
            title = "Something in your chart is worth revisiting.",
            body = "Open Orbitara and see where the planets stand today.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.MIDDAY,
            cooldownHours = 168
        ),

        // ── 13. WEEKLY (Sunday / Monday Overview) ─────────────────────────────
        NotificationTemplate(
            id = "weekly_glance",
            category = NotificationCategory.WEEKLY,
            title = "Your week, at a glance.",
            body = "Here's what Orbitara thinks is worth noticing over the next seven days.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.MORNING,
            cooldownHours = 144
        ),
        NotificationTemplate(
            id = "weekly_theme",
            category = NotificationCategory.WEEKLY,
            title = "Before the week begins...",
            body = "A preview of the planetary transits shaping your week ahead.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.EVENING,
            cooldownHours = 144
        ),

        // ── 14. STREAKS (Celebratory, Never Punitive) ─────────────────────────
        NotificationTemplate(
            id = "streak_ritual",
            category = NotificationCategory.STREAK,
            title = "Three days of checking in.",
            body = "Your Orbitara ritual is becoming a steady personal habit.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.NIGHT,
            requiredContext = setOf(ContextRequirement.HAS_STREAK),
            cooldownHours = 72
        ),
        NotificationTemplate(
            id = "streak_next_day",
            category = NotificationCategory.STREAK,
            title = "Your next day is waiting.",
            body = "One tap before midnight keeps your run going.",
            deepLink = "orbitara://home",
            preferredWindow = TimeWindow.NIGHT,
            requiredContext = setOf(ContextRequirement.HAS_STREAK),
            cooldownHours = 48
        ),

        // ── 15. DISCOVERY (Hidden Features) ───────────────────────────────────
        NotificationTemplate(
            id = "discovery_transits",
            category = NotificationCategory.DISCOVERY,
            title = "Planets move every day.",
            body = "Discover how current planetary transits interact with your birth chart.",
            deepLink = "orbitara://celestial",
            preferredWindow = TimeWindow.AFTERNOON,
            cooldownHours = 96
        ),
        NotificationTemplate(
            id = "discovery_journal",
            category = NotificationCategory.DISCOVERY,
            title = "A space for your reflections.",
            body = "Capture your thoughts and track how your mood shifts with the moon.",
            deepLink = "orbitara://journal",
            preferredWindow = TimeWindow.NIGHT,
            cooldownHours = 96
        )
    )

    fun getTemplateById(id: String): NotificationTemplate? =
        TEMPLATES.firstOrNull { it.id == id }

    fun getTemplatesForCategory(category: NotificationCategory): List<NotificationTemplate> =
        TEMPLATES.filter { it.category == category }
}
