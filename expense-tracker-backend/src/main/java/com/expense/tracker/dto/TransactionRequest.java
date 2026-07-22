package com.expense.tracker.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * TransactionRequest — DTO for creating a new transaction.
 *
 * Used by both:
 *   - POST /api/transactions  (manual entry from web dashboard)
 *   - POST /api/sms/parse     (SMS import from Android app)
 */
public class TransactionRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 100)
    private String name;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private Double amount;

    @NotBlank(message = "Category is required")
    private String category;

    @NotBlank(message = "Date is required (YYYY-MM-DD)")
    private String date; // Received as String, parsed in service

    /** Optional: raw SMS text for SMS-imported transactions */
    private String rawSms;

    /** Optional: source identifier ("MANUAL" or "SMS") */
    private String source;

    // ── Constructors ─────────────────────────────────────────────
    public TransactionRequest() {}

    public TransactionRequest(String name, Double amount, String category, String date) {
        this.name     = name;
        this.amount   = amount;
        this.category = category;
        this.date     = date;
    }

    // ── Getters & Setters ────────────────────────────────────────
    public String getName()     { return name; }
    public Double getAmount()   { return amount; }
    public String getCategory() { return category; }
    public String getDate()     { return date; }
    public String getRawSms()   { return rawSms; }
    public String getSource()   { return source; }

    public void setName(String name)        { this.name = name; }
    public void setAmount(Double amount)    { this.amount = amount; }
    public void setCategory(String cat)     { this.category = cat; }
    public void setDate(String date)        { this.date = date; }
    public void setRawSms(String rawSms)    { this.rawSms = rawSms; }
    public void setSource(String source)    { this.source = source; }
}
