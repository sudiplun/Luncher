package app.olaunchercf.helper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NepaliHolidaysTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val enLocale: Locale = Locale.ENGLISH
    private val neLocale: Locale = Locale.forLanguageTag("ne")

    private val assetEntries by lazy {
        val file = listOf(
            File("src/main/assets/holidays.txt"),
            File("app/src/main/assets/holidays.txt"),
        ).first { it.exists() }
        NepaliHolidays.parse(file.readText(Charsets.UTF_8))
    }

    private fun adDate(year: Int, month: Int, day: Int): Date {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.time
    }

    @Test
    fun nepaliNewYear2083BsReturnsHolidayInEnglishAndNepali() {
        val date = adDate(2026, Calendar.APRIL, 14)
        assertEquals("Nepali New Year", NepaliHolidays.getOfflineHoliday(assetEntries, date, enLocale, utc))
        assertEquals("नयाँ वर्ष", NepaliHolidays.getOfflineHoliday(assetEntries, date, neLocale, utc))
    }

    @Test
    fun fixedAdHolidayReturnsHolidayInEnglishAndNepali() {
        val labourDay = adDate(2026, Calendar.MAY, 1)
        assertEquals("Labour Day / Buddha Jayanti / Ubhauli", NepaliHolidays.getOfflineHoliday(assetEntries, labourDay, enLocale, utc))
        assertEquals("मजदुर दिवस / बुद्ध जयन्ती / उभौली", NepaliHolidays.getOfflineHoliday(assetEntries, labourDay, neLocale, utc))

        val christmas = adDate(2026, Calendar.DECEMBER, 25)
        assertEquals("Christmas Day", NepaliHolidays.getOfflineHoliday(assetEntries, christmas, enLocale, utc))
        assertEquals("क्रिसमस डे", NepaliHolidays.getOfflineHoliday(assetEntries, christmas, neLocale, utc))
    }

    @Test
    fun specificYearEntryOverridesAndIgnoresComments() {
        val entries = NepaliHolidays.parse(
            """
            # Comment line
            
            BS:09-13 | Recurring Label | आवर्ती
            BS:2083-09-13 | Tamu Test | तमु परीक्षण
            invalid line
            """.trimIndent(),
        )
        val date = adDate(2026, Calendar.DECEMBER, 28)
        assertEquals("Tamu Test", NepaliHolidays.getOfflineHoliday(entries, date, enLocale, utc))
        assertEquals("तमु परीक्षण", NepaliHolidays.getOfflineHoliday(entries, date, neLocale, utc))
    }

    @Test
    fun regularDayReturnsNull() {
        val date = adDate(2026, Calendar.DECEMBER, 28)
        assertNull(NepaliHolidays.getOfflineHoliday(assetEntries, date, enLocale, utc))
        assertNull(NepaliHolidays.getOfflineHoliday(assetEntries, date, neLocale, utc))
    }
}
