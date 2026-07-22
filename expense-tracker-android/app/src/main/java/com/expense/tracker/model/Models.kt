package com.expense.tracker.model

import com.google.gson.annotations.SerializedName

/**
 * Transaction — Kotlin data class matching the Spring Boot TransactionResponse DTO.
 *
 * Used for:
 *   - Deserializing API responses (GET /api/transactions)
 *   - Displaying in RecyclerView
 */
data class Transaction(
    @SerializedName("id")        val id: Long,
    @SerializedName("name")      val name: String,
    @SerializedName("amount")    val amount: Double,
    @SerializedName("category")  val category: String,
    @SerializedName("date")      val date: String,
    @SerializedName("source")    val source: String,    // "MANUAL" or "SMS"
    @SerializedName("createdAt") val createdAt: String?
)

/**
 * TransactionRequest — Payload for POST /api/transactions.
 */
data class TransactionRequest(
    @SerializedName("name")     val name: String,
    @SerializedName("amount")   val amount: Double,
    @SerializedName("category") val category: String,
    @SerializedName("date")     val date: String,
    @SerializedName("rawSms")   val rawSms: String? = null,
    @SerializedName("source")   val source: String = "MANUAL"
)

/**
 * SmsParseRequest — Payload for POST /api/sms/parse.
 * Sent by SmsReceiver when a new bank SMS arrives.
 */
data class SmsParseRequest(
    @SerializedName("smsText")  val smsText: String,
    @SerializedName("deviceId") val deviceId: String? = null
)

/**
 * SummaryResponse — Response from GET /api/summary.
 */
data class SummaryResponse(
    @SerializedName("totalAllTime")      val totalAllTime: Double,
    @SerializedName("totalThisMonth")    val totalThisMonth: Double,
    @SerializedName("topCategory")       val topCategory: String?,
    @SerializedName("categoryBreakdown") val categoryBreakdown: Map<String, Double>,
    @SerializedName("transactionCount")  val transactionCount: Int,
    @SerializedName("monthlyCount")      val monthlyCount: Int
)
