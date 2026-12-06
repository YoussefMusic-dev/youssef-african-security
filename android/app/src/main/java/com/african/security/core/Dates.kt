package com.african.security.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** تواريخ وأرقام بصيغة عربية/إنجليزية، كلها محلية على الجهاز. */
object Dates {

    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun formatDate(epochDay: Long?, arabicDigits: Boolean = false): String {
        if (epochDay == null) return "—"
        val text = dateFmt.format(LocalDate.ofEpochDay(epochDay))
        return if (arabicDigits) ArabicText.toArabicDigits(text) else text
    }

    fun formatDate(date: LocalDate, arabicDigits: Boolean = false): String {
        val text = dateFmt.format(date)
        return if (arabicDigits) ArabicText.toArabicDigits(text) else text
    }

    fun formatDateTime(millis: Long, arabicDigits: Boolean = false): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
        val text = dateTimeFmt.format(dt)
        return if (arabicDigits) ArabicText.toArabicDigits(text) else text
    }

    fun formatTime(millis: Long): String =
        timeFmt.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()))

    fun nowTimeString(): String = timeFmt.format(LocalDateTime.now())

    fun parseDate(text: String): Long? {
        val cleaned = ArabicText.digitsToAscii(text).trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('/', '-', '.')
        if (parts.size != 3) return null
        return try {
            val d = parts[0].toInt()
            val m = parts[1].toInt()
            val y = parts[2].toInt().let { if (it < 100) 2000 + it else it }
            LocalDate.of(y, m, d).toEpochDay()
        } catch (e: Exception) {
            null
        }
    }

    fun epochDayToDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    /** تاريخ بصيغة ISO (2026-01-15) كما في ملف Excel، بأرقام إنجليزية دائمًا. */
    fun isoDate(epochDay: Long?): String =
        if (epochDay == null) "" else LocalDate.ofEpochDay(epochDay).toString()

    fun formatNumber(value: Long, arabicDigits: Boolean): String {
        val text = value.toString()
        return if (arabicDigits) ArabicText.toArabicDigits(text) else text
    }

    fun isExpired(expirationEpochDay: Long?): Boolean {
        if (expirationEpochDay == null) return false
        return expirationEpochDay < todayEpochDay()
    }

    /** عدد الأيام المتبقية قبل انتهاء الصلاحية (سالب إذا انتهت). */
    fun daysLeft(expirationEpochDay: Long?): Long? =
        expirationEpochDay?.let { it - todayEpochDay() }
}
