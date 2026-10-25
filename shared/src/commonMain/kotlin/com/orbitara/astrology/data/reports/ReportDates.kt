package com.orbitara.astrology.data.reports

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal fun LocalDate.plusDays(days: Int): LocalDate = LocalDate.fromEpochDays(toEpochDays() + days)
internal fun LocalDate.minusDays(days: Int): LocalDate = plusDays(-days)
internal fun LocalDate.plusMonths(months: Int): LocalDate = plus(DatePeriod(months = months))
internal fun LocalDate.isBefore(other: LocalDate): Boolean = this < other
internal fun LocalDate.isAfter(other: LocalDate): Boolean = this > other
internal fun daysBetween(a: LocalDate, b: LocalDate): Long = b.toEpochDays().toLong() - a.toEpochDays()
