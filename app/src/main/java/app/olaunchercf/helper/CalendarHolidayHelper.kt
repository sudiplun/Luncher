package app.olaunchercf.helper

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * Reads today's all-day holiday event from the device's Calendar provider
 * when READ_CALENDAR permission has been granted.
 */
object CalendarHolidayHelper {

    private val HOLIDAY_CALENDAR_KEYWORDS = listOf(
        "holiday", "holidays", "festival", "बिदा", "पर्व", "nepal", "nepali",
    )

    fun getTodayHoliday(
        context: Context,
        date: Date = Date(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val localCal = Calendar.getInstance(timeZone).apply { time = date }
        val utc = TimeZone.getTimeZone("UTC")
        val dayStartUtc = Calendar.getInstance(utc).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
            )
        }.timeInMillis
        val dayEndUtc = dayStartUtc + 86_400_000L

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, dayStartUtc)
            ContentUris.appendId(this, dayEndUtc - 1L)
        }.build()

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )

        val selection = "${CalendarContract.Instances.ALL_DAY} = 1 AND ${CalendarContract.Instances.VISIBLE} = 1"

        return try {
            context.contentResolver.query(uri, projection, selection, null, null)?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                if (titleIdx < 0 || calNameIdx < 0) return null

                while (cursor.moveToNext()) {
                    val calName = cursor.getString(calNameIdx).orEmpty().lowercase()
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isNotEmpty() && HOLIDAY_CALENDAR_KEYWORDS.any { calName.contains(it) }) {
                        return title
                    }
                }
                null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }
}
