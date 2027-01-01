package ch.cluf.armarium.ui.format

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** Pure formatting helpers for the UI (localized dates, prices, inputs). */
object Formatters {
    const val NO_VALUE = "—"

    fun parseDate(value: String?): LocalDate? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDate.parse(trimmed)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun parseInstant(value: String?): Instant? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        parseDate(trimmed)?.let { date ->
            return date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        }
        return try {
            OffsetDateTime.parse(trimmed).toInstant()
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(trimmed)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    /** Localized medium date for a timestamp or a YYYY-MM-DD business date. */
    fun formatDate(
        value: String?,
        locale: Locale = Locale.getDefault(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return NO_VALUE
        val date = parseDate(trimmed)
            ?: parseTimestampInstant(trimmed)?.let { instant -> instant.atZone(zone).toLocalDate() }
            ?: return trimmed
        return formatLocalDate(date, locale)
    }

    fun formatLocalDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)

    private fun parseTimestampInstant(value: String): Instant? = try {
        OffsetDateTime.parse(value).toInstant()
    } catch (_: DateTimeParseException) {
        try {
            Instant.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** "12.50 CHF" or null when no price. */
    fun formatPrice(price: Double?, currency: String?): String? {
        if (price == null) return null
        val cur = currency?.trim()?.takeIf { it.isNotEmpty() }
        val amount = String.format(Locale.ROOT, "%.2f", price)
        return if (cur != null) "$amount $cur" else amount
    }

    /** "1 234.00 CHF" (space-grouped thousands) or null when no price. */
    fun formatPriceGrouped(price: Double?, currency: String?): String? {
        if (price == null) return null
        val formatted = String.format(Locale.ROOT, "%.2f", price)
        val negative = formatted.startsWith("-")
        val digits = if (negative) formatted.substring(1) else formatted
        val integerPart = digits.substringBefore('.')
        val fractionPart = digits.substringAfter('.', "")
        val grouped = buildString {
            for (index in integerPart.indices) {
                if (index > 0 && (integerPart.length - index) % 3 == 0) append(' ')
                append(integerPart[index])
            }
        }
        val amount = (if (negative) "-" else "") + grouped +
            if (fractionPart.isEmpty()) "" else ".$fractionPart"
        val cur = currency?.trim()?.takeIf { it.isNotEmpty() }
        return if (cur != null) "$amount $cur" else amount
    }

    /** Compact share caption price: 25.0 -> "25 CHF", 25.5 -> "25.50 CHF". */
    fun formatSharePrice(price: Double, currency: String?): String {
        val amount = if (price % 1.0 == 0.0) {
            price.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.2f", price)
        }
        val cur = currency?.trim()?.takeIf { it.isNotEmpty() }
        return if (cur != null) "$amount $cur" else amount
    }

    /** Editable price text: 25.0 -> "25", 25.5 -> "25.5", null -> "". */
    fun formatPriceInput(price: Double?): String {
        if (price == null) return ""
        return try {
            BigDecimal.valueOf(price).stripTrailingZeros().toPlainString()
        } catch (_: NumberFormatException) {
            price.toString()
        }
    }

    /** Parses "12,5" or "12.5" as a finite Double; blank or invalid as null. */
    fun parseDecimal(text: String): Double? {
        val normalized = text.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}
