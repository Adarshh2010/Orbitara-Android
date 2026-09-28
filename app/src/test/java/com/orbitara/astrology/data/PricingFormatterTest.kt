package com.orbitara.astrology.data

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

/**
 * Covers the arithmetic behind every price and discount the paywalls print.
 *
 * These assertions are the reason the percentage maths was separated from the RevenueCat
 * types: [PricingFormatter.savingPercent] takes plain micros, so the cases that used to
 * ship silently — mismatched currencies, an annual plan that is not actually cheaper —
 * are checkable without a store connection or an instrumented device.
 */
class PricingFormatterTest {

    // 1 unit of currency, in micros. RevenueCat reports amounts in this scale.
    private val unit = 1_000_000L

    @Test
    fun `saving is computed from the real ratio`() {
        // 39.99/yr against 4.99/mo (59.88/yr) is a 33% saving.
        val percent = PricingFormatter.savingPercent(
            yearlyMicros = 39_990_000L,
            yearlyCurrency = "USD",
            monthlyMicros = 4_990_000L,
            monthlyCurrency = "USD",
        )
        assertEquals(33, percent)
    }

    @Test
    fun `saving is null across different currencies`() {
        // The bug this guards: dividing rupees by dollars yields a confident, absurd
        // discount. A missing badge is the correct output, not a wrong number.
        assertNull(
            PricingFormatter.savingPercent(
                yearlyMicros = 2_999_000_000L,
                yearlyCurrency = "INR",
                monthlyMicros = 4_990_000L,
                monthlyCurrency = "USD",
            )
        )
    }

    @Test
    fun `saving is null when annual is not cheaper`() {
        // Would otherwise render "Save -8%" — a pricing mistake should surface as an
        // absent badge, never as a negative discount presented as a benefit.
        assertNull(
            PricingFormatter.savingPercent(
                yearlyMicros = 65_000_000L,
                yearlyCurrency = "USD",
                monthlyMicros = 5 * unit,
                monthlyCurrency = "USD",
            )
        )
        // Exactly twelve monthly payments is not a saving either.
        assertNull(
            PricingFormatter.savingPercent(
                yearlyMicros = 60 * unit,
                yearlyCurrency = "USD",
                monthlyMicros = 5 * unit,
                monthlyCurrency = "USD",
            )
        )
    }

    @Test
    fun `saving is null on absent or zero prices`() {
        assertNull(
            PricingFormatter.savingPercent(0L, "USD", 4_990_000L, "USD")
        )
        assertNull(
            PricingFormatter.savingPercent(39_990_000L, "USD", 0L, "USD")
        )
        // Both packages null — the state during a cold launch, before offerings resolve.
        assertNull(PricingFormatter.savingPercent(null, null))
    }

    @Test
    fun `saving under one percent is suppressed`() {
        // 59.60 against 59.88 rounds to 0%. "Save 0%" is worse than no badge.
        assertNull(
            PricingFormatter.savingPercent(
                yearlyMicros = 59_600_000L,
                yearlyCurrency = "USD",
                monthlyMicros = 4_990_000L,
                monthlyCurrency = "USD",
            )
        )
    }

    @Test
    fun `saving holds for a non-dollar currency`() {
        // 2999/yr against 399/mo (4788/yr) in rupees — the market the hardcoded USD
        // strings used to break. Same ratio maths, no currency-specific branch.
        assertEquals(
            37,
            PricingFormatter.savingPercent(
                yearlyMicros = 2999 * unit,
                yearlyCurrency = "INR",
                monthlyMicros = 399 * unit,
                monthlyCurrency = "INR",
            )
        )
    }

    @Test
    fun `null package yields no label rather than a placeholder price`() {
        // Every one of these returning null (not a dollar string) is the whole point:
        // callers decide what fills the gap, and none of them may invent an amount.
        assertNull(PricingFormatter.priceLabel(null, "/mo"))
        assertNull(PricingFormatter.annualPerMonthLabel(null))
        assertEquals(PricingFormatter.PRICE_PENDING, PricingFormatter.oneTimePrice(null))
    }

    @Test
    fun `cta omits the price segment until the store quotes one`() {
        // "Unlock my chart · —" reads as a rendering fault, so the segment is dropped
        // entirely. The button still works; it just claims no amount.
        assertEquals("Unlock my chart", PricingFormatter.ctaWithPrice("Unlock my chart", null))
    }

    @Test
    fun `per unit price uses the store currency and requested unit count`() {
        assertEquals(
            "$0.83",
            PricingFormatter.perUnitPriceLabel(
                amountMicros = 9_990_000L,
                currencyCode = "USD",
                units = 12,
                locale = Locale.US,
            )
        )
    }

    @Test
    fun `per unit price refuses invalid inputs`() {
        assertNull(PricingFormatter.perUnitPriceLabel(0L, "USD", 12, Locale.US))
        assertNull(PricingFormatter.perUnitPriceLabel(9_990_000L, "USD", 0, Locale.US))
        assertNull(PricingFormatter.perUnitPriceLabel(9_990_000L, "NOT_A_CURRENCY", 12, Locale.US))
    }

    @Test
    fun `a weekly price is shown as its monthly equivalent over 52 weeks`() {
        // 6.99/week x 52 / 12 = 30.29/month. The weekly card prints this next to the weekly
        // price so the real monthly cost is visible before purchase.
        val label = PricingFormatter.perUnitPriceLabel(6_990_000L * 52, "USD", 12, Locale.US)
        assertEquals("$30.29", label)
    }
}
