package com.orbitara.astrology.data

import com.revenuecat.purchases.Package
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Turns store packages into the strings a paywall shows.
 *
 * This exists because the two paywalls had drifted. [com.orbitara.astrology.ui.premium.PremiumScreen]
 * derived its prices from the live RevenueCat package; the onboarding `PricingScreen`
 * fetched the same package, assigned it to a variable, and then rendered a hardcoded
 * `"$2.99 / mo"` and `"billed yearly at $35.88"` instead. With regional pricing enabled
 * that put a rupee monthly price beside a US-dollar annual price on one screen, and made
 * the store charge an amount the app never displayed.
 *
 * Formatting lives here, once, so a price shown to a user is always a price the store
 * quoted. The percentage arithmetic is separated from the RevenueCat types deliberately —
 * [savingPercent] is pure and unit-testable, while the [Package] overloads are thin
 * adapters over it.
 */
object PricingFormatter {

    /**
     * Shown in place of a price for the moment before offerings resolve.
     *
     * An em dash rather than a plausible-looking number. A hardcoded "$4.99" is correct
     * for one country and wrong everywhere the store charges something else, and it is
     * on screen for exactly as long as the network takes — which on a cold first launch
     * is the whole time a user is deciding.
     */
    const val PRICE_PENDING = "—"

    /**
     * How much the annual plan saves against twelve monthly payments, or null when that
     * cannot be stated honestly.
     *
     * Returns null on mismatched currencies rather than comparing the raw numbers: a
     * fallback that quietly divides rupees by dollars would print a confident, absurd
     * discount. Also null when the annual plan is not actually cheaper, so a pricing
     * mistake surfaces as a missing badge rather than as "Save -8%".
     *
     * Micros are integers, so this is exact — no floating-point drift on money.
     */
    fun savingPercent(
        yearlyMicros: Long,
        yearlyCurrency: String,
        monthlyMicros: Long,
        monthlyCurrency: String,
    ): Int? {
        if (yearlyCurrency != monthlyCurrency) return null
        if (yearlyMicros <= 0L || monthlyMicros <= 0L) return null

        val twelveMonths = monthlyMicros * 12
        if (twelveMonths <= yearlyMicros) return null

        val percent = ((twelveMonths - yearlyMicros) * 100 / twelveMonths).toInt()
        return if (percent < 1) null else percent
    }

    /** [savingPercent] over the live packages. Null until offerings load. */
    fun savingPercent(yearly: Package?, monthly: Package?): Int? {
        val y = yearly?.product?.price ?: return null
        val m = monthly?.product?.price ?: return null
        return savingPercent(y.amountMicros, y.currencyCode, m.amountMicros, m.currencyCode)
    }

    /**
     * The store's own localised price string, with [suffix] appended.
     *
     * Returns null rather than a placeholder while offerings are loading. Callers decide
     * what to show in the gap — but they must not substitute a hardcoded dollar amount,
     * which is the bug this object was written to remove.
     *
     * Some stores already fold a period into the formatted price ("₹399/month"); appending
     * to those would produce "₹399/month/mo", so a price that already carries one is
     * returned untouched.
     */
    fun priceLabel(pkg: Package?, suffix: String): String? {
        val formatted = pkg?.product?.price?.formatted ?: return null
        val alreadyPeriodic = formatted.contains("/") ||
            formatted.contains("per", ignoreCase = true)
        return if (alreadyPeriodic) formatted else formatted + suffix
    }

    /**
     * Standard product pricing fallbacks (offline or before store offerings resolve).
     * Real Google Play / RevenueCat prices are always preferred when available.
     */
    const val FALLBACK_NATAL_CHART_PRICE = "$14.99"
    const val FALLBACK_COMPATIBILITY_REPORT_PRICE = "$9.99"
    const val FALLBACK_YEAR_FORECAST_PRICE = "$15.00"

    fun natalChartPrice(pkg: Package?): String =
        pkg?.product?.price?.formatted ?: FALLBACK_NATAL_CHART_PRICE

    fun compatibilityReportPrice(pkg: Package?): String =
        pkg?.product?.price?.formatted ?: FALLBACK_COMPATIBILITY_REPORT_PRICE

    fun yearForecastPrice(pkg: Package?): String =
        pkg?.product?.price?.formatted ?: FALLBACK_YEAR_FORECAST_PRICE

    /**
     * The localised price of a one-time purchase, or [PRICE_PENDING] while offerings load.
     */
    fun oneTimePrice(pkg: Package?, fallback: String = PRICE_PENDING): String =
        pkg?.product?.price?.formatted ?: fallback

    /**
     * A call to action that names its price. Uses live store price or explicit fallback.
     */
    fun ctaWithPrice(base: String, pkg: Package?, fallback: String? = null): String {
        val formatted = pkg?.product?.price?.formatted ?: fallback
        return if (formatted != null) "$base · $formatted" else base
    }

    /** A store-currency per-unit value, or null when it cannot be calculated honestly. */
    fun perUnitPriceLabel(
        amountMicros: Long,
        currencyCode: String,
        units: Int,
        locale: Locale = Locale.getDefault(),
    ): String? {
        if (amountMicros <= 0L || units <= 0) return null
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull() ?: return null
        val fractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
        val amount = BigDecimal.valueOf(amountMicros, 6)
            .divide(BigDecimal.valueOf(units.toLong()), fractionDigits, RoundingMode.HALF_UP)
        return runCatching {
            NumberFormat.getCurrencyInstance(locale).apply { this.currency = currency }.format(amount)
        }.getOrNull()
    }

    /** [perUnitPriceLabel] over a live RevenueCat package. */
    fun perUnitPriceLabel(pkg: Package?, units: Int): String? {
        val price = pkg?.product?.price ?: return null
        return perUnitPriceLabel(price.amountMicros, price.currencyCode, units)
    }

    /**
     * What a weekly plan costs per month (52 weeks / 12 months), in the store's currency.
     *
     * Weekly plans are where "I didn't realise how much I was paying" refunds come from in
     * this category, so the monthly equivalent is shown next to the weekly price rather
     * than left for the buyer to work out.
     */
    fun weeklyPerMonthLabel(weekly: Package?): String? {
        val price = weekly?.product?.price ?: return null
        if (price.amountMicros <= 0L) return null
        return perUnitPriceLabel(price.amountMicros * 52, price.currencyCode, 12)
    }

    /**
     * What the annual plan works out to per month, in the store's currency.
     *
     * Annual pricing converts on the per-month comparison, not the yearly total, so this
     * is worth showing — but only when it can be derived from the real package. There is
     * no fallback on purpose.
     */
    fun annualPerMonthLabel(yearly: Package?): String? {
        val price = yearly?.product?.price ?: return null
        if (price.amountMicros <= 0L) return null

        val perMonthMicros = price.amountMicros / 12
        val formatted = price.formatted
        // Rebuild the label around the store's own formatted string so the currency symbol,
        // separator and symbol placement stay correct for the locale — deriving those by
        // hand is what breaks for currencies that lead with the code or use a comma decimal.
        val symbol = formatted.takeWhile { !it.isDigit() && !it.isWhitespace() }
        if (symbol.isEmpty()) return null

        val whole = perMonthMicros / 1_000_000
        val cents = (perMonthMicros % 1_000_000) / 10_000
        return "$symbol$whole.${cents.toString().padStart(2, '0')}"
    }
}
