package com.expense.tracker.dto;

import com.expense.tracker.entity.Transaction;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * TransactionResponse — DTO returned by the API.
 *
 * Maps from Transaction entity → JSON response.
 * Avoids exposing JPA internals (rawSms) by default;
 * rawSms is only included when explicitly requested.
 */
public class TransactionResponse {

    private Long          id;
    private String        name;
    private Double        amount;
    private String        category;
    private String        date;        // ISO string YYYY-MM-DD
    private String        source;      // "MANUAL" or "SMS"
    private String        createdAt;   // ISO datetime string

    // ── Factory method ───────────────────────────────────────────

    /**
     * Build a TransactionResponse from a Transaction entity.
     * @param t The entity from the database.
     * @return  Populated DTO.
     */
    public static TransactionResponse from(Transaction t) {
        TransactionResponse r = new TransactionResponse();
        r.id        = t.getId();
        r.name      = t.getName();
        r.amount    = t.getAmount();
        r.category  = t.getCategory();
        r.date      = t.getDate().toString();
        r.source    = t.getSource().name();
        r.createdAt = t.getCreatedAt() != null ? t.getCreatedAt().toString() : null;
        return r;
    }

    // ── Getters ──────────────────────────────────────────────────
    public Long   getId()        { return id; }
    public String getName()      { return name; }
    public Double getAmount()    { return amount; }
    public String getCategory()  { return category; }
    public String getDate()      { return date; }
    public String getSource()    { return source; }
    public String getCreatedAt() { return createdAt; }

    // ── Setters ──────────────────────────────────────────────────
    public void setId(Long id)              { this.id = id; }
    public void setName(String name)        { this.name = name; }
    public void setAmount(Double amount)    { this.amount = amount; }
    public void setCategory(String cat)     { this.category = cat; }
    public void setDate(String date)        { this.date = date; }
    public void setSource(String source)    { this.source = source; }
    public void setCreatedAt(String ts)     { this.createdAt = ts; }
}
