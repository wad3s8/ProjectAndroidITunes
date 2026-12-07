package com.example.projectandroid

import com.example.projectandroid.domain.LessonTime
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class LessonTimeTest {
    @Test fun acceptsOnlyStrict24HourTime() {
        listOf("00:00", "09:05", "12:30", "23:59").forEach { assertTrue(it, LessonTime.isValid(it)) }
        listOf("", "abc", "9:05", "09:5", "24:00", "12:60", "-1:00", " 12:00", "12:00 ", "12:00\n")
            .forEach { assertFalse(it, LessonTime.isValid(it)) }
    }

    @Test fun usesTodayEvenWhenTimeHasPassedAndClearsSeconds() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 5, 15, 30, 45); set(Calendar.MILLISECOND, 123) }
        val result = Calendar.getInstance().apply { timeInMillis = LessonTime.today("09:05", now) }
        assertEquals(2026, result.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, result.get(Calendar.MONTH))
        assertEquals(5, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, result.get(Calendar.HOUR_OF_DAY))
        assertEquals(5, result.get(Calendar.MINUTE))
        assertEquals(0, result.get(Calendar.SECOND))
        assertEquals(0, result.get(Calendar.MILLISECOND))
        assertEquals(15, now.get(Calendar.HOUR_OF_DAY))
    }
}
