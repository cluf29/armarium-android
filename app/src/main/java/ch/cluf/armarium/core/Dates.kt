package ch.cluf.armarium.core

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Date and timestamp conventions used across local storage and the backup
 * format:
 *  - timestamps: ISO-8601 UTC with explicit offset, second precision,
 *    e.g. `2027-01-01T15:00:00+00:00` (never `Z`)
 *  - business dates: `YYYY-MM-DD`
 */
object Dates {
    private val DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val TIMESTAMP_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx").withZone(ZoneOffset.UTC)

    /** Formats [instant] as `YYYY-MM-DDTHH:MM:SS+00:00`. */
    fun formatTimestamp(instant: Instant = Instant.now()): String =
        TIMESTAMP_FORMATTER.format(instant.truncatedTo(ChronoUnit.SECONDS))

    /** Current UTC timestamp (`YYYY-MM-DDTHH:MM:SS+00:00`). */
    fun nowTimestamp(): String = formatTimestamp()

    /** Local business date (`YYYY-MM-DD`) for [now] in [zone]. */
    fun today(zone: ZoneId = ZoneId.systemDefault(), now: Instant = Instant.now()): String =
        now.atZone(zone).toLocalDate().toString()

    /** Strict `YYYY-MM-DD` check that also rejects non-existent dates (e.g. 2027-02-30). */
    fun isValidDate(value: String): Boolean {
        if (!DATE_REGEX.matches(value)) return false
        return parseDate(value) != null
    }

    fun parseDate(value: String): LocalDate? = try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }

    /**
     * Trims [value]; blank becomes null, any other value must be a valid
     * `YYYY-MM-DD` date or a [ValidationException] is thrown.
     */
    fun requireDateOrNull(value: String?, field: String = "date"): String? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (!isValidDate(trimmed)) {
            throw ValidationException("$field must be a YYYY-MM-DD date")
        }
        return trimmed
    }

    /** True when [date] (`YYYY-MM-DD`) is on or before [today]. */
    fun isNotFutureDate(date: String, today: String = Dates.today()): Boolean = date <= today

    fun isTimestamp(value: String): Boolean = parseTimestamp(value) != null

    /** Parses an ISO-8601 timestamp with `Z` or an explicit offset. */
    fun parseTimestamp(value: String): Instant? = try {
        OffsetDateTime.parse(value).toInstant()
    } catch (_: DateTimeParseException) {
        try {
            Instant.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** Cutoff date [months] before [date] (e.g. `minusMonths(today, 12)`). */
    fun minusMonths(date: LocalDate, months: Long): LocalDate = date.minusMonths(months)
}
