package com.expense.tracker.dto;

import java.util.Map;

/**
 * SummaryResponse — Aggregated data for the dashboard summary cards.
 *
 * Returned by GET /api/summary
 */
public class SummaryResponse {

    private Double              totalAllTime;       // Grand total
    private Double              totalThisMonth;     // Current calendar month
    private String              topCategory;        // Highest spending category
    private Map<String, Double> categoryBreakdown;  // category → total (all time)
    private Map<String, Double> monthlyBreakdown;   // category → total (this month)
    private int                 transactionCount;   // Total number of records
    private int                 monthlyCount;       // Records this month

    // ── Constructor ──────────────────────────────────────────────
    public SummaryResponse() {}

    // ── Getters & Setters ────────────────────────────────────────
    public Double              getTotalAllTime()       { return totalAllTime; }
    public Double              getTotalThisMonth()     { return totalThisMonth; }
    public String              getTopCategory()        { return topCategory; }
    public Map<String, Double> getCategoryBreakdown()  { return categoryBreakdown; }
    public Map<String, Double> getMonthlyBreakdown()   { return monthlyBreakdown; }
    public int                 getTransactionCount()   { return transactionCount; }
    public int                 getMonthlyCount()       { return monthlyCount; }

    public void setTotalAllTime(Double v)                    { this.totalAllTime = v; }
    public void setTotalThisMonth(Double v)                  { this.totalThisMonth = v; }
    public void setTopCategory(String v)                     { this.topCategory = v; }
    public void setCategoryBreakdown(Map<String, Double> v)  { this.categoryBreakdown = v; }
    public void setMonthlyBreakdown(Map<String, Double> v)   { this.monthlyBreakdown = v; }
    public void setTransactionCount(int v)                   { this.transactionCount = v; }
    public void setMonthlyCount(int v)                       { this.monthlyCount = v; }
}
