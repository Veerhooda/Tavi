package dev.relay

import java.math.RoundingMode

/** Verify an overall rate from repeated labelled rows of counts with matching units. */
internal data class PooledRate(val total: Long, val count: Long, val base: String, val metric: String, val breakdown: String) {
    private val percent = count.toBigDecimal().movePointRight(2)
        .divide(total.toBigDecimal(), 2, RoundingMode.HALF_UP).stripTrailingZeros()
    val observation = "Combined $base: $total. Combined $metric: $count. Overall rate: $count/$total = ${percent.toPlainString()}%. Use this percentage exactly. Individual rates are known ($breakdown). Counts alone cannot establish causes or future trends."

    fun accepts(text: String): Boolean {
        val values = Regex("""(?<![\d.,-])(\d+(?:\.\d+)?)\s*%""").findAll(text)
        return values.any { it.groupValues[1].toBigDecimal().compareTo(percent) == 0 } &&
            Regex("""\b$total\b""").containsMatchIn(text.replace(",", ""))
    }

    companion object {
        private val row = Regex("""(?i)\b([\w-]+):\s*(\d{1,9})\s+([a-z]+),\s*(\d{1,9})\s+([a-z]+)\b""")
        fun from(request: Request): PooledRate? {
            if (request.forced != null || !Regex("""(?i)\b(total|overall|combined|pooled)\b""").containsMatchIn(request.instruction)) return null
            val rows = row.findAll(request.source.ifBlank { request.instruction }).map { it.groupValues }.toList()
            if (rows.size < 2 || rows.distinctBy { it[1].lowercase() }.size != rows.size) return null
            val base = rows.first()[3].lowercase().removeSuffix("s")
            val metric = rows.first()[5].lowercase().removeSuffix("s")
            if (!request.instruction.contains("$metric rate", true)) return null
            if (rows.any { it[3].lowercase().removeSuffix("s") != base ||
                    it[5].lowercase().removeSuffix("s") != metric || it[4].toLong() > it[2].toLong() }) return null
            val total = rows.sumOf { it[2].toLong() }
            if (total == 0L) return null
            val breakdown = rows.joinToString { row ->
                val denominator = row[2].toBigDecimal()
                val value = row[4].toBigDecimal().movePointRight(2)
                val rate = if (denominator.signum() == 0) "undefined"
                    else value.divide(denominator, 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"
                "${row[1]} $rate"
            }
            return PooledRate(total, rows.sumOf { it[4].toLong() }, rows.first()[3], rows.first()[5], breakdown)
        }
    }
}
