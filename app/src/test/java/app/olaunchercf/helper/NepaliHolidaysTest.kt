package app.olaunchercf.helper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NepaliHolidaysTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val enLocale: Locale = Locale.ENGLISH
    private val neLocale: Locale = Locale.forLanguageTag("ne")

    private fun adDate(year: Int, month: Int, day: Int): Date {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.time
    }

    @Test
    fun nepaliNewYear2083BsReturnsHolidayInEnglishAndNepali() {
        val date = adDate(2026, Calendar.APRIL, 14)
        assertEquals("Nepali New Year", NepaliHolidays.getOfflineHoliday(date, enLocale, utc))
        assertEquals("नयाँ वर्ष", NepaliHolidays.getOfflineHoliday(date, neLocale, utc))
    }

    @Test
    fun fixedAdHolidayReturnsHolidayInEnglishAndNepali() {
        val labourDay = adDate(2026, Calendar.MAY, 1)
        assertEquals("International Labour Day", NepaliHolidays.getOfflineHoliday(labourDay, enLocale, utc))
        assertEquals("अन्तर्राष्ट्रिय मजदुर दिवस", NepaliHolidays.getOfflineHoliday(labourDay, neLocale, utc))

        val christmas = adDate(2026, Calendar.DECEMBER, 25)
        assertEquals("Christmas Day", NepaliHolidays.getOfflineHoliday(christmas, enLocale, utc))
        assertEquals("क्रिसमस डे", NepaliHolidays.getOfflineHoliday(christmas, neLocale, utc))
    }

    @Test
    fun regularDayReturnsNull() {
        val date = adDate(2026, Calendar.NOVEMBER, 10)
        assertNull(NepaliHolidays.getOfflineHoliday(date, enLocale, utc))
        assertNull(NepaliHolidays.getOfflineHoliday(date, neLocale, utc))
    }
}
