package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object BengaliFormatter {
    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    val MONTH_NAMES = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    fun toBengaliDigits(input: String): String {
        val sb = java.lang.StringBuilder()
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(BENGALI_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toBengaliDigits(number: Long): String {
        return toBengaliDigits(number.toString())
    }

    fun toBengaliDigits(number: Int): String {
        return toBengaliDigits(number.toString())
    }

    /**
     * Converts Bengali digits to standard Latin digits for parsing user input.
     */
    fun toLatinDigits(input: String): String {
        val sb = java.lang.StringBuilder()
        for (ch in input) {
            val idx = BENGALI_DIGITS.indexOf(ch)
            if (idx != -1) {
                sb.append(idx)
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Formats currency: rounds to whole taka, groups with comma every 3 digits, prefixes with ৳
     * e.g. 1050.0 -> ৳১,০৫০
     * -50.0 -> -৳৫০
     */
    fun formatTaka(amount: Double): String {
        val rounded = Math.round(amount)
        val isNegative = rounded < 0
        val absVal = Math.abs(rounded)

        // Custom 3-digit grouping
        val formattedNumber = formatWithGrouping(absVal)
        val bengaliNumber = toBengaliDigits(formattedNumber)
        return if (isNegative) "-৳$bengaliNumber" else "৳$bengaliNumber"
    }

    /**
     * Format taka without the ৳ symbol
     */
    fun formatTakaNumber(amount: Double): String {
        val rounded = Math.round(amount)
        val isNegative = rounded < 0
        val absVal = Math.abs(rounded)
        val formattedNumber = formatWithGrouping(absVal)
        val bengaliNumber = toBengaliDigits(formattedNumber)
        return if (isNegative) "-$bengaliNumber" else bengaliNumber
    }

    private fun formatWithGrouping(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val sb = StringBuilder()
        var count = 0
        for (i in str.length - 1 downTo 0) {
            sb.append(str[i])
            count++
            if (count % 3 == 0 && i > 0) {
                sb.append(',')
            }
        }
        return sb.reverse().toString()
    }

    /**
     * Format quantities up to 4 decimals, trailing zeros removed.
     * e.g. 1.0 -> ১, 0.5 -> ০.৫, 2.25 -> ২.২৫
     */
    fun formatQuantity(qty: Double): String {
        val df = DecimalFormat("#.####", DecimalFormatSymbols(Locale.US))
        val str = df.format(qty)
        return toBengaliDigits(str)
    }

    /**
     * Formats Month Key "YYYY-MM" to "অক্টোবর ২০২৬"
     */
    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull() ?: 1
        val monthName = MONTH_NAMES.getOrElse(monthIdx - 1) { "অজানা" }
        val bengaliYear = toBengaliDigits(year)
        return "$monthName $bengaliYear"
    }

    /**
     * Move to previous month key: "2026-10" -> "2026-09"
     */
    fun previousMonthKey(currentKey: String): String {
        val parts = currentKey.split("-")
        if (parts.size != 2) return currentKey
        var year = parts[0].toIntOrNull() ?: 2026
        var month = parts[1].toIntOrNull() ?: 1
        month--
        if (month < 1) {
            month = 12
            year--
        }
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    /**
     * Move to next month key: "2026-10" -> "2026-11"
     */
    fun nextMonthKey(currentKey: String): String {
        val parts = currentKey.split("-")
        if (parts.size != 2) return currentKey
        var year = parts[0].toIntOrNull() ?: 2026
        var month = parts[1].toIntOrNull() ?: 1
        month++
        if (month > 12) {
            month = 1
            year++
        }
        return String.format(Locale.US, "%04d-%02d", year, month)
    }
}
