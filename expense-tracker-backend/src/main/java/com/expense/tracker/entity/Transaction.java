package com.expense.tracker.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Transaction — JPA entity mapped to the `transactions` table.
 *
 * Fields:
 *   - id         : auto-generated primary key
 *   - name       : merchant / expense name
 *   - amount     : transaction amount (INR)
 *   - category   : Food, Travel, Shopping, Bills, Health, Education, Entertainment, Others
 *   - date       : expense date (YYYY-MM-DD)
 *   - source     : MANUAL (user-entered) | SMS (Android app import)
 *   - rawSms     : original SMS text (nullable, stored for audit)
 *   - createdAt  : server-side timestamp of when record was created
 */
@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_date",     columnList = "date"),
    @Index(name = "idx_category", columnList = "category"),
    @Index(name = "idx_source",   columnList = "source"),
})
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Name cannot be blank")
    @Size(max = 100, message = "Name must be at most 100 characters")
    @Column(nullable = false, length = 100)
    private String name;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Column(nullable = false, precision = 10, scale = 2)
    private Double amount;

    @NotBlank(message = "Category is required")
    @Column(nullable = false, length = 30)
    private String category;

    @NotNull(message = "Date is required")
    @Column(nullable = false)
    private LocalDate date;

    /**
     * Source of this transaction.
     * MANUAL = entered by user via web dashboard
     * SMS    = auto-imported from Android SMS companion app
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Source source = Source.MANUAL;

    /** Raw SMS text — stored for debugging/audit. Nullable. */
    @Column(name = "raw_sms", columnDefinition = "TEXT")
    private String rawSms;

    /** Timestamp when the record was created on the server. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ── Enum ─────────────────────────────────────────────────────
    public enum Source { MANUAL, SMS }

    // ── Lifecycle ────────────────────────────────────────────────
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // ── Constructors ─────────────────────────────────────────────
    public Transaction() {}

    public Transaction(String name, Double amount, String category, LocalDate date, Source source, String rawSms) {
        this.name     = name;
        this.amount   = amount;
        this.category = category;
        this.date     = date;
        this.source   = source;
        this.rawSms   = rawSms;
    }

    // ── Getters & Setters ────────────────────────────────────────
    public Long          getId()        { return id; }
    public String        getName()      { return name; }
    public Double        getAmount()    { return amount; }
    public String        getCategory()  { return category; }
    public LocalDate     getDate()      { return date; }
    public Source        getSource()    { return source; }
    public String        getRawSms()    { return rawSms; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id)              { this.id = id; }
    public void setName(String name)        { this.name = name; }
    public void setAmount(Double amount)    { this.amount = amount; }
    public void setCategory(String cat)     { this.category = cat; }
    public void setDate(LocalDate date)     { this.date = date; }
    public void setSource(Source source)    { this.source = source; }
    public void setRawSms(String rawSms)    { this.rawSms = rawSms; }

    @Override
    public String toString() {
        return String.format("Transaction{id=%d, name='%s', amount=%.2f, category='%s', date=%s, source=%s}",
            id, name, amount, category, date, source);
    }
}
