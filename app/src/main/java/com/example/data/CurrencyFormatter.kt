package com.example.data

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {
    fun convert(amount: Double, from: CurrencyCode, to: CurrencyCode): Double {
        if (from == to) return amount
        val inInr = if (from.ratePerInr > 0) amount / from.ratePerInr else amount
        return inInr * to.ratePerInr
    }

    fun format(amount: Double, targetCurrency: CurrencyCode, sourceCurrency: CurrencyCode = CurrencyCode.INR): String {
        val converted = convert(amount, sourceCurrency, targetCurrency)
        val absVal = abs(converted)
        val sign = if (converted < 0) "-" else ""
        val formatted = when (targetCurrency) {
            CurrencyCode.INR -> formatIndian(absVal)
            CurrencyCode.JPY -> NumberFormat.getIntegerInstance(Locale.US).format(absVal.toLong())
            else -> DecimalFormat("#,##0").format(absVal)
        }
        return "$sign${targetCurrency.symbol}$formatted"
    }

    fun formatCompact(amount: Double, targetCurrency: CurrencyCode, sourceCurrency: CurrencyCode = CurrencyCode.INR): String {
        val converted = convert(amount, sourceCurrency, targetCurrency)
        val absVal = abs(converted)
        val sign = if (converted < 0) "-" else ""
        val body = when {
            targetCurrency == CurrencyCode.INR && absVal >= 100000 ->
                "${DecimalFormat("0.#").format(absVal / 100000.0)}L"
            targetCurrency == CurrencyCode.INR && absVal >= 1000 ->
                "${DecimalFormat("0.#").format(absVal / 1000.0)}K"
            absVal >= 1000000 -> "${DecimalFormat("0.#").format(absVal / 1000000.0)}M"
            absVal >= 1000 -> "${DecimalFormat("0.#").format(absVal / 1000.0)}K"
            else -> DecimalFormat("0").format(absVal)
        }
        return "$sign${targetCurrency.symbol}$body"
    }

    private fun formatIndian(value: Double): String {
        val num = value.toLong()
        val s = num.toString()
        if (s.length <= 3) return s
        val lastThree = s.substring(s.length - 3)
        val rest = s.substring(0, s.length - 3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }
}
