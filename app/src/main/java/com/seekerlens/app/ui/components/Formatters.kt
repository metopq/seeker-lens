package com.seekerlens.app.ui.components

import java.util.Locale

object Formatters {
    fun formatUsdPrice(price: Double?): String {
        if (price == null) return "—"
        return when {
            price >= 1000.0 -> String.format(Locale.US, "$%,.2f", price)
            price >= 1.0 -> String.format(Locale.US, "$%.4f", price)
            price >= 0.0001 -> String.format(Locale.US, "$%.6f", price)
            price > 0.0 -> String.format(Locale.US, "$%.8f", price)
            else -> "$0.00"
        }
    }

    fun formatCompactUsd(value: Double?): String {
        if (value == null) return "—"
        return when {
            value >= 1_000_000_000.0 -> String.format(Locale.US, "$%.2fB", value / 1_000_000_000.0)
            value >= 1_000_000.0 -> String.format(Locale.US, "$%.2fM", value / 1_000_000.0)
            value >= 1_000.0 -> String.format(Locale.US, "$%.1fK", value / 1_000.0)
            else -> String.format(Locale.US, "$%.0f", value)
        }
    }

    fun formatPct(pct: Double?): String {
        if (pct == null) return "—"
        val prefix = if (pct >= 0.0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", prefix, pct)
    }

    fun shortAddress(addr: String): String {
        if (addr.length <= 12) return addr
        return "${addr.take(6)}...${addr.takeLast(4)}"
    }
}
