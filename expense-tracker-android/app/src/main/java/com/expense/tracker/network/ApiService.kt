package com.expense.tracker.network

import com.expense.tracker.model.*
import retrofit2.Response
import retrofit2.http.*

/**
 * ApiService — Retrofit interface for the Spring Boot REST API.
 *
 * Base URL: configured in ApiClient (default: http://10.0.2.2:8080 for emulator)
 * All methods are suspend functions for use with Kotlin coroutines.
 */
interface ApiService {

    // ── Health check ─────────────────────────────────────────────

    @GET("api/health")
    suspend fun health(): Response<Map<String, String>>

    // ── Transactions ──────────────────────────────────────────────

    @GET("api/transactions")
    suspend fun getAllTransactions(): Response<List<Transaction>>

    @GET("api/transactions/monthly")
    suspend fun getMonthlyTransactions(
        @Query("year")  year: Int,
        @Query("month") month: Int
    ): Response<List<Transaction>>

    @GET("api/transactions/sms-imports")
    suspend fun getSmsImports(): Response<List<Transaction>>

    @POST("api/transactions")
    suspend fun addTransaction(@Body request: TransactionRequest): Response<Transaction>

    @DELETE("api/transactions/{id}")
    suspend fun deleteTransaction(@Path("id") id: Long): Response<Map<String, String>>

    // ── Summary ───────────────────────────────────────────────────

    @GET("api/summary")
    suspend fun getSummary(): Response<SummaryResponse>

    // ── SMS Parsing ───────────────────────────────────────────────

    /**
     * Send raw SMS text to the server for parsing + saving.
     * Server handles extraction, category detection, and duplicate check.
     */
    @POST("api/sms/parse")
    suspend fun parseSms(@Body request: SmsParseRequest): Response<Transaction>

    /**
     * Validate SMS format without saving (useful for UI preview).
     */
    @POST("api/sms/validate")
    suspend fun validateSms(@Body request: SmsParseRequest): Response<Map<String, Any>>
}
