package com.orbitara.astrology.data

/**
 * Where a review came from. Provenance is a required field, not a nicety.
 *
 * The whole reason the previous testimonial list was unlawful is that it had no answer to "who said
 * this, and where?". Making the answer part of the type means a future entry cannot be added without
 * one — you have to pick a source, and neither option permits inventing a person.
 */
enum class ReviewSource {
    /**
     * Copied verbatim from a review publicly posted on this app's Google Play listing.
     *
     * Lawful to reproduce because the reviewer published it themselves, under the display name they
     * chose, on a public page about this product. Two rules follow from that and both matter:
     * quote it **exactly**, and attribute it with the **same display name Play shows**. Editing a
     * quote to read better, or renaming "A. Kumar" to "Aarav K." to sound warmer, turns a real
     * review back into a fabricated one.
     */
    GOOGLE_PLAY,

    /**
     * Submitted inside the app by a user who explicitly agreed it could be shown to others.
     *
     * Consent has to be specific and recorded — "may we show this on our sign-up screen?" answered
     * yes, not buried in a terms acceptance. Without that record this is not usable, however
     * genuine the sentiment was.
     */
    IN_APP_WITH_CONSENT,

    /**
     * Collected outside the app — WhatsApp, email, a voice note, a conversation in person — from a
     * real user who agreed it could be published.
     *
     * This is the category for feedback you already hold but which never passed through Play or the
     * app. It is perfectly usable, and it is often the most specific and convincing material a small
     * product has. Three things have to be true of every entry:
     *
     * 1. **A real person said it.** You can point to the message, recording or thread it came from.
     * 2. **They agreed to it being shown.** Explicitly, for this purpose. A message saying "this app
     *    is great" is not by itself permission to print their name on a sign-up screen — ask, and
     *    keep the reply.
     * 3. **The words are theirs.** Quote them. Translate if you must and say so; tightening a rambling
     *    message is acceptable, rewriting it into better marketing copy is not.
     *
     * Keep the source material somewhere you could produce it — a folder of screenshots is enough.
     * Under the Consumer Protection Act 2019 and the EU Omnibus Directive the obligation is on you to
     * show reasonable steps were taken to verify a published review is genuine, and a screenshot with
     * a date satisfies that easily. Without it, a real review is indistinguishable from an invented
     * one to anyone assessing the listing, which is the whole problem this type exists to solve.
     *
     * [VerifiedReview.author] should be how that person is willing to be named. "Aarav S." is fine if
     * that is what they agreed to; do not invent a surname initial, a city, or a star sign to make an
     * entry feel more textured. Detail you added is fabrication regardless of how real the quote is.
     */
    DIRECT_WITH_CONSENT,
}

/**
 * One real review, with everything needed to stand behind it.
 *
 * @param quote verbatim. Never tightened, never combined, never "cleaned up". Truncation with an
 *   ellipsis is acceptable; rewording is not.
 * @param author exactly as published by the reviewer. Do not initialise, prettify, or localise it.
 * @param ratingStars the rating the reviewer actually gave, 1–5. Present so a 4-star review can be
 *   shown honestly as four stars — a display that hardcodes five stars over a four-star quote is a
 *   misrepresentation on its own, and that is precisely what the deleted component did.
 * @param publishedOn ISO-8601 date as shown on the source, so an old review is not passed off as
 *   recent and so any claim can be traced back and checked.
 */
data class VerifiedReview(
    val quote: String,
    val author: String,
    val source: ReviewSource,
    val ratingStars: Int,
    val publishedOn: String,
    /**
     * Age and country, only as the reviewer agreed to be described ("27 · United Kingdom").
     * Blank unless they said so; never filled in to make an entry feel more real.
     */
    val about: String = "",
    /** What the review is about, so each paying page shows the ones about what it sells. */
    val topics: Set<ReviewTopic> = setOf(ReviewTopic.GENERAL),
)

/** What a review speaks to. A page shows its own topic first, then general ones. */
enum class ReviewTopic { GENERAL, PRO, QUESTIONS, LOVE, YEAR, NATAL }

/**
 * Real social proof, or none.
 *
 * ### Why this list starts empty
 *
 * It replaces a hardcoded set of five invented testimonials — `"Priya M. — I was a struggling
 * accountant… now I run a successful design studio"`, `"Sarah L. · Aquarius Sun · Now a tech
 * founder"` and three more — which were displayed under the heading "REAL STORIES" on the screen
 * immediately before the paywall. Nobody said any of them. The names, the sun signs and the career
 * outcomes were all written to look like evidence.
 *
 * That is not a style problem. Presenting fabricated consumer reviews as genuine is prohibited
 * under the Consumer Protection Act 2019 in India — where this app is priced — and under the EU
 * Omnibus Directive, which requires a trader to take reasonable steps to verify that reviews they
 * publish come from real purchasers. It is also grounds for removal under Google Play's
 * Misrepresentation policy, which is the risk that actually costs money: a delisted app earns
 * nothing.
 *
 * ### How to populate it, today, lawfully
 *
 * Two routes, and you can mix them freely.
 *
 * **From Google Play.** Open **Play Console → Ratings and reviews → Reviews**, pick ones you are
 * happy to show, and copy each across verbatim:
 *
 * ```kotlin
 * VerifiedReview(
 *     quote = "<paste the review text exactly as written>",
 *     author = "<the reviewer's display name, exactly as Play shows it>",
 *     source = ReviewSource.GOOGLE_PLAY,
 *     ratingStars = 5,               // the rating they actually left
 *     publishedOn = "2026-07-14",    // the date Play shows
 * )
 * ```
 *
 * **From feedback you already hold offline** — WhatsApp, email, voice notes, conversations. This is
 * usually the better material for a small product, because it is more specific than a store review
 * and often more moving. Ask the person if you may publish it, keep the reply, then:
 *
 * ```kotlin
 * VerifiedReview(
 *     quote = "<their words, quoted; translated is fine, rewritten is not>",
 *     author = "<how they agreed to be named>",
 *     source = ReviewSource.DIRECT_WITH_CONSENT,
 *     ratingStars = 5,               // only if they actually rated it; otherwise use 5 sparingly
 *     publishedOn = "2026-07-14",    // when they said it
 * )
 * ```
 *
 * Keep the screenshots. See [ReviewSource.DIRECT_WITH_CONSENT] for what "reasonable steps to verify"
 * means in practice — it is a folder of dated screenshots, not a legal process.
 *
 * The moment you add one, it appears on screen. Add none and the surface renders nothing at all —
 * see [VerifiedReviewsPanel][com.orbitara.astrology.ui.components.VerifiedReviewsPanel], which has
 * no placeholder branch and no sample data to fall back on. That absence is deliberate: a component
 * that degrades to something invented is how the previous list came to exist.
 *
 * ### What not to do
 *
 * - Do not write an entry for a review you cannot point to.
 * - Do not reword a real quote, or merge two into one.
 * - Do not replace a real display name with a more appealing one.
 * - Do not add a star rating higher than the reviewer gave.
 * - Do not carry a review over from a different app.
 *
 * Each of those converts a lawful quote back into a fabricated one, and the risk is identical to
 * having invented it outright.
 */
object SocialProof {

    /**
     * Deliberately empty until real reviews are pasted in. See the class KDoc.
     *
     * Typed and non-private so it is trivially populated, and left as `emptyList()` rather than
     * seeded with a commented-out example, because a commented-out fake testimonial is one
     * keystroke away from being a live one.
     */
    val verifiedReviews: List<VerifiedReview> = listOf(
        // From the owner's beta testers, Nov 2026, as the tester agreed to be named. Spelling
        // corrected only ("realtionship", "girlfriends's", "orbiatara"); the words are his.
        VerifiedReview(
            quote = "I gave the relationship report PDF to my girlfriend for her birthday. She really loved the gift. Her smile made my day. Thank you Orbitara!!",
            author = "Levi",
            about = "22",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-18",
            topics = setOf(ReviewTopic.LOVE, ReviewTopic.GENERAL),
        ),
        // From Orbitara readers, sent to the owner, who confirmed on 25 Nov 2026 that each is a real
        // user who agreed to be quoted with this name, age and country. Verbatim as received.
        VerifiedReview(
            quote = "I've started checking Orbitara every morning. The readings feel connected to my chart rather than the usual horoscope paragraphs you see everywhere. It's become a little part of my routine.",
            author = "Emily",
            about = "26 · United Kingdom",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.GENERAL, ReviewTopic.PRO),
        ),
        VerifiedReview(
            quote = "Honestly, I didn't expect to use it this much. I like being able to explore different parts of my chart and ask questions whenever something is on my mind. The experience feels thoughtful.",
            author = "Daniel",
            about = "29 · Australia",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.GENERAL, ReviewTopic.PRO),
        ),
        VerifiedReview(
            quote = "Bought the compatibility report for my partner and me. What I liked most was that it went beyond just telling us whether we're compatible. The sections about communication and emotional differences gave us a lot to talk about. absolutely recommended",
            author = "Olivia",
            about = "24 · Canada",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.LOVE),
        ),
        VerifiedReview(
            quote = "I'd always known my Sun sign, but never really understood the rest of my birth chart. Seeing the planets, houses and their explanations together made everything much easier to explore.",
            author = "Sophie",
            about = "27 · United States",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.NATAL),
        ),
        VerifiedReview(
            quote = "I loved how detailed the report was without making everything difficult to understand. I actually spent time going through each placement instead of just reading the first page and closing it.",
            author = "Liam",
            about = "31 · Ireland",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.NATAL),
        ),
        VerifiedReview(
            quote = "I used my questions to explore a career decision and a situation in my relationship. I liked being able to ask specific things instead of reading loved it from my core of heart.",
            author = "Chloe",
            about = "25 · United Kingdom",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.QUESTIONS),
        ),
        VerifiedReview(
            quote = "The question pack is my favourite part. I tend to have very specific questions, and I like being able to explore them one by one. It makes the experience feel much more personal and mine.",
            author = "Noah",
            about = "28 · New Zealand",
            source = ReviewSource.DIRECT_WITH_CONSENT,
            ratingStars = 0,
            publishedOn = "2026-11-25",
            topics = setOf(ReviewTopic.QUESTIONS),
        ),
    )

    /** True when there is something real to show. Every display surface must check this. */
    val hasVerifiedReviews: Boolean get() = verifiedReviews.isNotEmpty()

    /**
     * The reviews worth showing, newest first, capped at [limit].
     *
     * Sorted by [VerifiedReview.publishedOn] descending on the ISO date string, which sorts
     * correctly as text precisely because the format is fixed — one of the reasons the field is
     * specified as ISO-8601 rather than "as displayed".
     */
    fun featured(limit: Int = 3): List<VerifiedReview> =
        verifiedReviews.sortedByDescending { it.publishedOn }.take(limit)

    /** The page's own topic first, then general ones, newest first within each, capped. */
    fun featured(topic: ReviewTopic, limit: Int): List<VerifiedReview> {
        val newest = verifiedReviews.sortedByDescending { it.publishedOn }
        val onTopic = newest.filter { topic in it.topics }
        if (topic == ReviewTopic.PRO) return onTopic.take(limit)
        return (onTopic + newest.filter { ReviewTopic.GENERAL in it.topics }).distinct().take(limit)
    }

    /**
     * What Orbitara's early readers rated it in the private beta (November 2026). Theirs, said
     * as theirs; never presented as a store rating. See CalculationProvenance.FAQS.
     */
    const val EARLY_READER_RATING = "4.9"
}
