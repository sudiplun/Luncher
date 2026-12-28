package app.olaunchercf.helper

import android.content.Context
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Loads and looks up offline holidays from `app/src/main/assets/holidays.txt`.
 */
object NepaliHolidays {

    private const val ASSET_FILE = "holidays.txt"

    data class HolidayEntry(
        val calendar: String, // "BS" or "AD"
        val year: Int?,       // null for recurring annual holidays
        val month: Int,       // 1..12
        val day: Int,         // 1..32
        val en: String,
        val ne: String,
    ) {
        fun label(locale: Locale = Locale.getDefault()): String {
            return if (locale.language == "ne" && ne.isNotBlank()) ne else en
        }
    }

    @Volatile
    private var cachedEntries: List<HolidayEntry>? = null

    fun parse(text: String): List<HolidayEntry> {
        val entries = mutableListOf<HolidayEntry>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) continue

            val parts = line.split('|').map { it.trim() }
            if (parts.size < 2) continue

            val key = parts[0]
            val en = parts[1]
            val ne = parts.getOrNull(2).orEmpty().ifBlank { en }
            if (en.isEmpty()) continue

            val colonIndex = key.indexOf(':')
            if (colonIndex <= 0) continue

            val calendar = key.substring(0, colonIndex).uppercase(Locale.ROOT)
            if (calendar != "BS" && calendar != "AD") continue

            val dateParts = key.substring(colonIndex + 1).split('-').mapNotNull { it.toIntOrNull() }
            val entry = when (dateParts.size) {
                2 -> HolidayEntry(
                    calendar = calendar,
                    year = null,
                    month = dateParts[0],
                    day = dateParts[1],
                    en = en,
                    ne = ne,
                )
                3 -> HolidayEntry(
                    calendar = calendar,
                    year = dateParts[0],
                    month = dateParts[1],
                    day = dateParts[2],
                    en = en,
                    ne = ne,
                )
                else -> null
            }
            if (entry != null && entry.month in 1..12 && entry.day in 1..32) {
                entries.add(entry)
            }
        }
        return entries
    }

    fun getEntries(context: Context): List<HolidayEntry> {
        cachedEntries?.let { return it }
        val loaded = try {
            context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
        } catch (_: Exception) {
            emptyList()
        }
        cachedEntries = loaded
        return loaded
    }

    fun getOfflineHoliday(
        context: Context,
        date: Date = Date(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String? {
        return getOfflineHoliday(getEntries(context), date, locale, timeZone)
    }

    fun getOfflineHoliday(
        entries: List<HolidayEntry>,
        date: Date = Date(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String? {
        if (entries.isEmpty()) return null

        val bs = NepaliDate.toBsDate(date, timeZone)
        val cal = Calendar.getInstance(timeZone).apply { time = date }
        val adYear = cal.get(Calendar.YEAR)
        val adMonth = cal.get(Calendar.MONTH) + 1
        val adDay = cal.get(Calendar.DAY_OF_MONTH)

        val exactBs = bs?.let { b ->
            entries.firstOrNull { it.calendar == "BS" && it.year == b.year && it.month == b.month && it.day == b.day }
        }
        if (exactBs != null) return exactBs.label(locale)

        val exactAd = entries.firstOrNull {
            it.calendar == "AD" && it.year == adYear && it.month == adMonth && it.day == adDay
        }
        if (exactAd != null) return exactAd.label(locale)

        val recurringBs = bs?.let { b ->
            entries.firstOrNull { it.calendar == "BS" && it.year == null && it.month == b.month && it.day == b.day }
        }
        if (recurringBs != null) return recurringBs.label(locale)

        val recurringAd = entries.firstOrNull {
            it.calendar == "AD" && it.year == null && it.month == adMonth && it.day == adDay
        }
        return recurringAd?.label(locale)
    }
}
