package com.expense.tracker.repository;

import com.expense.tracker.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * TransactionRepository — Spring Data JPA repository.
 *
 * Provides standard CRUD + custom queries for:
 *   - Monthly filtering
 *   - Duplicate detection
 *   - Category-wise aggregation
 *   - Recent SMS imports
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Find all transactions in a given year and month, sorted newest first.
     */
    @Query("SELECT t FROM Transaction t WHERE YEAR(t.date) = :year AND MONTH(t.date) = :month ORDER BY t.date DESC")
    List<Transaction> findByYearAndMonth(@Param("year") int year, @Param("month") int month);

    /**
     * Get sum of amounts for a given year/month (for monthly total card).
     */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE YEAR(t.date) = :year AND MONTH(t.date) = :month")
    Double sumByYearAndMonth(@Param("year") int year, @Param("month") int month);

    /**
     * Duplicate check: find a transaction with same name, amount, and date.
     * Used by SMS import to prevent duplicate entries.
     */
    @Query("SELECT t FROM Transaction t WHERE LOWER(t.name) = LOWER(:name) AND t.amount = :amount AND t.date = :date")
    Optional<Transaction> findDuplicate(
        @Param("name")   String name,
        @Param("amount") Double amount,
        @Param("date")   LocalDate date
    );

    /**
     * Category-wise total — for pie chart and budget planner.
     * Returns List of Object[]{category, total}.
     */
    @Query("SELECT t.category, SUM(t.amount) FROM Transaction t GROUP BY t.category ORDER BY SUM(t.amount) DESC")
    List<Object[]> getCategoryWiseTotals();

    /**
     * Category-wise totals for current month only.
     */
    @Query("SELECT t.category, SUM(t.amount) FROM Transaction t WHERE YEAR(t.date) = :year AND MONTH(t.date) = :month GROUP BY t.category ORDER BY SUM(t.amount) DESC")
    List<Object[]> getMonthlyCategoryTotals(@Param("year") int year, @Param("month") int month);

    /**
     * All transactions ordered newest first.
     */
    List<Transaction> findAllByOrderByDateDescCreatedAtDesc();

    /**
     * Most recent SMS-imported transactions (for Android import history).
     */
    @Query("SELECT t FROM Transaction t WHERE t.source = 'SMS' ORDER BY t.createdAt DESC")
    List<Transaction> findRecentSmsImports();

    /**
     * Sum of all expenses across all time.
     */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t")
    Double getTotalAmount();
}
