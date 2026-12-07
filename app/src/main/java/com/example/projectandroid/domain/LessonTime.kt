package com.example.projectandroid.domain

import java.util.Calendar

object LessonTime {
    fun isValid(value: String) = value.matches(Regex("([01][0-9]|2[0-3]):[0-5][0-9]"))

    fun today(value: String, now: Calendar = Calendar.getInstance()): Long {
        require(isValid(value))
        return (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, value.substring(0, 2).toInt())
            set(Calendar.MINUTE, value.substring(3).toInt())
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
