package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object Formatters {
    private val indonesiaLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
    private val currencyFormat: NumberFormat = NumberFormat.getNumberInstance(indonesiaLocale)

    fun rupiah(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        val absVal = kotlin.math.abs(amount)
        return "${sign}Rp ${currencyFormat.format(absVal)}"
    }

    fun number(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        val absVal = kotlin.math.abs(amount)
        return "$sign${currencyFormat.format(absVal)}"
    }

    fun todayDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun currentTime(): String {
        return SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }

    fun currentMonthYear(): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }

    fun formatDateDisplay(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
            SimpleDateFormat("dd MMM yyyy", indonesiaLocale).format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun generateId(prefix: String): String {
        val stamp = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
        val rand = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "$prefix-$stamp-$rand"
    }

    fun generateBarcodeNumber(): String {
        val digits = (100000000000L..999999999999L).random()
        return digits.toString()
    }
}
