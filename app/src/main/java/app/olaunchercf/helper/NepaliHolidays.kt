package app.olaunchercf.helper

import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Offline lookup for fixed Nepali Bikram Sambat (BS) and Gregorian (AD) public holidays.
 */
object NepaliHolidays {

    data class Holiday(val en: String, val ne: String) {
        fun label(locale: Locale = Locale.getDefault()): String {
            return if (locale.language == "ne") ne else en
        }
    }

    private val FIXED_BS_HOLIDAYS: Map<Pair<Int, Int>, Holiday> = mapOf(
        (1 to 1) to Holiday("Nepali New Year", "नयाँ वर्ष"),
        (2 to 15) to Holiday("Republic Day", "गणतन्त्र दिवस"),
        (6 to 3) to Holiday("Constitution Day", "संविधान दिवस"),
        (9 to 27) to Holiday("Prithvi Jayanti", "पृथ्वी जयन्ती"),
        (10 to 1) to Holiday("Maghe Sankranti", "माघे संक्रान्ति"),
        (11 to 7) to Holiday("Democracy Day", "प्रजातन्त्र दिवस"),
    )

    private val FIXED_AD_HOLIDAYS: Map<Pair<Int, Int>, Holiday> = mapOf(
        (Calendar.MARCH to 8) to Holiday("International Women's Day", "अन्तर्राष्ट्रिय महिला दिवस"),
        (Calendar.MAY to 1) to Holiday("International Labour Day", "अन्तर्राष्ट्रिय मजदुर दिवस"),
        (Calendar.DECEMBER to 25) to Holiday("Christmas Day", "क्रिसमस डे"),
    )

    fun getOfflineHoliday(
        date: Date = Date(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String? {
        val bs = NepaliDate.toBsDate(date, timeZone)
        if (bs != null) {
            FIXED_BS_HOLIDAYS[bs.month to bs.day]?.let { return it.label(locale) }
        }
        val cal = Calendar.getInstance(timeZone).apply { time = date }
        val adKey = cal.get(Calendar.MONTH) to cal.get(Calendar.DAY_OF_MONTH)
        return FIXED_AD_HOLIDAYS[adKey]?.label(locale)
    }
}
