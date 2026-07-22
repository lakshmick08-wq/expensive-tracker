package com.expense.tracker.parser

import java.time.LocalDate
import java.util.Locale

/**
 * SmsParserUtil — Client-side Kotlin SMS parser for the Android app.
 *
 * Mirrors the server-side SmsParserService.java but runs on the device
 * to provide a fast preview before the API call completes.
 *
 * Supports SMS from:
 *   SBI, HDFC, ICICI, Axis, Kotak, Canara, Union Bank, BOB, PNB
 *   UPI: PhonePe, Google Pay, Paytm
 *
 * Rejects OTPs and promotional messages.
 */
object SmsParserUtil {

    data class ParseResult(
        val merchant: String,
        val amount: Double,
        val date: LocalDate,
        val transactionType: String,  // "Debit" / "Credit"
        val bank: String?,
        val category: String
    )

    // ── Rejection patterns (OTP / Promo) ─────────────────────────
    private val REJECT_PATTERNS = listOf(
        Regex("\\bOTP\\b", RegexOption.IGNORE_CASE),
        Regex("\\bone.?time.?password\\b", RegexOption.IGNORE_CASE),
        Regex("\\bverification.?code\\b", RegexOption.IGNORE_CASE),
        Regex("\\bpromo(?:tion)?\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcashback.?offer\\b", RegexOption.IGNORE_CASE),
    )

    // ── Amount patterns ───────────────────────────────────────────
    private val AMOUNT_PATTERNS = listOf(
        Regex("(?:INR|Rs\\.?)\\s*([\\d,]+(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE),
        Regex("[₹\u20B9]\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
        Regex("([\\d,]+(?:\\.\\d{1,2})?)\\s*(?:INR|Rs\\.?)", RegexOption.IGNORE_CASE),
        Regex("(?:debited by|of|spent|for)\\s+(?:INR|Rs\\.?|[₹\u20B9])?\\s*([\\d,]+(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE),
        Regex("Txn\\s+of\\s+(?:INR|Rs\\.?)?\\s*([\\d,]+(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE),
    )

    // ── Month name map ────────────────────────────────────────────
    private val MONTH_MAP = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4,
        "may" to 5, "jun" to 6, "jul" to 7, "aug" to 8,
        "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12
    )

    // ── Merchant → Category mapping ───────────────────────────────
    private val MERCHANT_CATEGORY = linkedMapOf(
        "zomato" to "Food", "swiggy" to "Food", "dominos" to "Food",
        "pizza hut" to "Food", "mcdonald" to "Food", "kfc" to "Food",
        "blinkit" to "Food", "bigbasket" to "Food", "dmart" to "Food",
        "reliance fresh" to "Food", "instamart" to "Food",
        "uber" to "Travel", "ola" to "Travel", "rapido" to "Travel",
        "redbus" to "Travel", "irctc" to "Travel", "makemytrip" to "Travel",
        "amazon" to "Shopping", "flipkart" to "Shopping", "myntra" to "Shopping",
        "ajio" to "Shopping", "meesho" to "Shopping", "nykaa" to "Shopping",
        "airtel" to "Bills", "jio" to "Bills", "bescom" to "Bills",
        "vodafone" to "Bills", "bsnl" to "Bills",
        "netflix" to "Entertainment", "hotstar" to "Entertainment",
        "bookmyshow" to "Entertainment", "pvr" to "Entertainment", "spotify" to "Entertainment",
        "apollo" to "Health", "medplus" to "Health", "1mg" to "Health",
        "pharmeasy" to "Health", "practo" to "Health",
        "udemy" to "Education", "coursera" to "Education", "byju" to "Education",
        "unacademy" to "Education"
    )

    // ── Bank detection ────────────────────────────────────────────
    private val BANK_PATTERNS = mapOf(
        Regex("hdfc", RegexOption.IGNORE_CASE)          to "HDFC",
        Regex("icici", RegexOption.IGNORE_CASE)         to "ICICI",
        Regex("sbi|state bank", RegexOption.IGNORE_CASE) to "SBI",
        Regex("axis", RegexOption.IGNORE_CASE)          to "Axis",
        Regex("kotak", RegexOption.IGNORE_CASE)         to "Kotak",
        Regex("canara", RegexOption.IGNORE_CASE)        to "Canara",
        Regex("union bank", RegexOption.IGNORE_CASE)    to "Union Bank",
        Regex("pnb|punjab national", RegexOption.IGNORE_CASE) to "PNB"
    )

    // ─────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────

    /**
     * Returns true if the SMS is a valid bank transaction (not OTP/promo).
     */
    fun isTransactionSms(smsText: String): Boolean {
        if (smsText.length < 20) return false
        REJECT_PATTERNS.forEach { if (it.containsMatchIn(smsText)) return false }
        return extractAmount(smsText) != null
    }

    /**
     * Parses a bank SMS into a ParseResult.
     * Returns null if the SMS is not a recognisable transaction.
     */
    fun parse(smsText: String): ParseResult? {
        if (!isTransactionSms(smsText)) return null

        val amount   = extractAmount(smsText) ?: return null
        val merchant = detectMerchant(smsText)
        val category = detectCategory(merchant)
        val date     = extractDate(smsText) ?: LocalDate.now()
        val type     = if (Regex("credited|credit|received", RegexOption.IGNORE_CASE).containsMatchIn(smsText)) "Credit" else "Debit"
        val bank     = detectBank(smsText)

        return ParseResult(merchant, amount, date, type, bank, category)
    }

    // ─────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────

    private fun extractAmount(sms: String): Double? {
        for (pattern in AMOUNT_PATTERNS) {
            val match = pattern.find(sms) ?: continue
            val raw = match.groupValues[1].replace(",", "")
            val value = raw.toDoubleOrNull() ?: continue
            if (value > 0) return Math.round(value * 100.0) / 100.0
        }
        return null
    }

    private fun extractDate(sms: String): LocalDate? {
        // "22-Jul-2026" pattern
        val named = Regex("(\\d{1,2})[\\-/\\s]([A-Za-z]{3})[\\-/\\s](\\d{2,4})")
        named.find(sms)?.let { m ->
            val day   = m.groupValues[1].toIntOrNull() ?: return@let null
            val month = MONTH_MAP[m.groupValues[2].lowercase(Locale.ROOT)] ?: return@let null
            val year  = m.groupValues[3].toIntOrNull()?.let { if (it < 100) 2000 + it else it } ?: return@let null
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()
        }
        // "22/07/2026"
        val numeric = Regex("(\\d{2})[\\-/](\\d{2})[\\-/](\\d{4})")
        numeric.find(sms)?.let { m ->
            return runCatching {
                LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
            }.getOrNull()
        }
        return null
    }

    private fun detectMerchant(sms: String): String {
        val lower = sms.lowercase(Locale.ROOT)
        for ((keyword, _) in MERCHANT_CATEGORY) {
            if (lower.contains(keyword)) {
                return keyword.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            }
        }
        // Regex fallback
        val patterns = listOf(
            Regex("(?:at|to|@)\\s+([A-Z][A-Z0-9\\s&'\\-.]{1,25})(?:\\s+UPI|\\s+POS|\\.|,|\$)", RegexOption.IGNORE_CASE),
            Regex("(?:spent at|paid to)\\s+([A-Z][A-Z0-9\\s&'\\-.]{1,25})(?:\\s+UPI|\\.|,|\$)", RegexOption.IGNORE_CASE),
        )
        val skipWords = setOf("UPI", "NEFT", "IMPS", "POS", "ATM", "VPA")
        for (p in patterns) {
            val m = p.find(sms) ?: continue
            val raw = m.groupValues[1].trim().uppercase()
            if (raw !in skipWords) return raw
        }
        return "Unknown Merchant"
    }

    private fun detectCategory(merchant: String): String {
        val lower = merchant.lowercase(Locale.ROOT)
        for ((keyword, category) in MERCHANT_CATEGORY) {
            if (lower.contains(keyword)) return category
        }
        return "Others"
    }

    private fun detectBank(sms: String): String? {
        for ((pattern, name) in BANK_PATTERNS) {
            if (pattern.containsMatchIn(sms)) return name
        }
        return null
    }
}
