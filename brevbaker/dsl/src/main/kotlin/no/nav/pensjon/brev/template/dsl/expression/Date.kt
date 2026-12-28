package no.nav.pensjon.brev.template.dsl.expression

import no.nav.pensjon.brev.template.*
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.FormatStyle
import java.time.temporal.TemporalAmount
import java.util.Locale

@JvmName("formatLocalDate")
fun Expression<LocalDate>.format(short: Boolean = false): Expression<String> = format(dateFormatter(short))

@JvmName("formatLocalDateNullable")
fun Expression<LocalDate?>.format(short: Boolean = false): Expression<String?> = format(dateFormatter(short))

@JvmName("formatLocalDateWithLocale")
fun Expression<LocalDate>.format(locale: Locale, short: Boolean = false): Expression<String> =
    format(LocalizedFormatter.DateFormatWithLocale(locale, if (short) FormatStyle.SHORT else FormatStyle.LONG))

@JvmName("formatLocalDateNullableWithLocale")
fun Expression<LocalDate?>.format(locale: Locale, short: Boolean = false): Expression<String?> =
    format(LocalizedFormatter.DateFormatWithLocale(locale, if (short) FormatStyle.SHORT else FormatStyle.LONG))

private fun dateFormatter(short: Boolean): LocalizedFormatter<LocalDate> =
    if (short) LocalizedFormatter.ShortDateFormat else LocalizedFormatter.DateFormat

fun Expression<LocalDate>.formatMonthYear(): Expression<String> = this.format(LocalizedFormatter.MonthYearFormatter)

fun Expression<Month>.format(short: Boolean = false): Expression<String> =
    if (short) this.format(LocalizedFormatter.MonthFormatterShort) else this.format(LocalizedFormatter.MonthFormatter)

private object LocalDateSelectors {
    val yearSelector = object : TemplateModelSelector<LocalDate, Int> {
        override val className = "java.time.LocalDate"
        override val propertyName = "year"
        override val propertyType = "Int"
        override val selector = LocalDate::getYear
    }
    val monthSelector = object : TemplateModelSelector<LocalDate, Month> {
        override val className = "java.time.LocalDate"
        override val propertyName = "month"
        override val propertyType = "Month"
        override val selector = LocalDate::getMonth
    }
    val yearAndMonthSelector = object : TemplateModelSelector<LocalDate, YearMonth> {
        override val className = "java.time.LocalDate"
        override val propertyName = "yearAndMonth"
        override val propertyType = "YearMonth"
        override val selector = { date: LocalDate -> YearMonth.of(date.year, date.month) }
    }

    val daySelector = object : TemplateModelSelector<LocalDate, Int> {
        override val className = "java.time.LocalDate"
        override val propertyName = "day"
        override val propertyType = "Int"
        override val selector = LocalDate::getDayOfMonth
    }

    val firstDayOfYear = object : TemplateModelSelector<LocalDate, LocalDate> {
        override val className = "java.time.LocalDate"
        override val propertyName = "firstDayOfYear"
        override val propertyType = "LocalDate"
        override val selector = {localDate: LocalDate -> localDate.withDayOfYear(1)}
    }

    val lastDayOfYear = object : TemplateModelSelector<LocalDate, LocalDate> {
        override val className = "java.time.LocalDate"
        override val propertyName = "lastDayOfYear"
        override val propertyType = "LocalDate"
        override val selector = {localDate: LocalDate -> localDate.withDayOfYear(localDate.lengthOfYear())}
    }

}

val localDateNow: Expression<LocalDate> = UnaryOperation.LocalDateNow(Unit.expr())

val Expression<LocalDate>.year: Expression<Int>
    get() = select(LocalDateSelectors.yearSelector)

val Expression<LocalDate>.month: Expression<Month>
    get() = select(LocalDateSelectors.monthSelector)

val Expression<LocalDate>.yearAndMonth: Expression<YearMonth>
    get() = select(LocalDateSelectors.yearAndMonthSelector)

operator fun Expression<LocalDate>.plus(other: TemporalAmount): Expression<LocalDate> =
    BinaryOperation.LocalDatePlus(this, other.expr())

val Expression<LocalDate>.day: Expression<Int>
    get() = select(LocalDateSelectors.daySelector)

val Expression<LocalDate>.firstDayOfYear: Expression<LocalDate>
    get() = select(LocalDateSelectors.firstDayOfYear)

val Expression<LocalDate>.lastDayOfYear: Expression<LocalDate>
    get() = select(LocalDateSelectors.lastDayOfYear)