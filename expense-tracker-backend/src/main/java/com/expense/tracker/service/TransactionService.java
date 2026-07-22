package com.expense.tracker.service;

import com.expense.tracker.config.MerchantCategoryConfig;
import com.expense.tracker.dto.SummaryResponse;
import com.expense.tracker.dto.TransactionRequest;
import com.expense.tracker.dto.TransactionResponse;
import com.expense.tracker.entity.Transaction;
import com.expense.tracker.repository.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * TransactionService — Core business logic layer.
 *
 * Responsibilities:
 *   - CRUD operations (add, delete, get all)
 *   - Duplicate detection (before SMS import)
 *   - Summary aggregation (totals, category breakdown)
 *   - Category validation
 */
@Service
@Transactional
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository  repo;
    private final MerchantCategoryConfig categoryConfig;

    public TransactionService(TransactionRepository repo, MerchantCategoryConfig categoryConfig) {
        this.repo           = repo;
        this.categoryConfig = categoryConfig;
    }

    // ─────────────────────────────────────────────────────────────
    // ADD TRANSACTION
    // ─────────────────────────────────────────────────────────────

    /**
     * Creates and persists a new manual transaction (from web dashboard).
     */
    public TransactionResponse addManualTransaction(TransactionRequest request) {
        validateRequest(request);

        Transaction t = buildTransaction(request, Transaction.Source.MANUAL, null);
        Transaction saved = repo.save(t);
        log.info("Manual transaction saved: {}", saved);
        return TransactionResponse.from(saved);
    }

    /**
     * Creates and persists an SMS-imported transaction.
     * Checks for duplicates before saving.
     *
     * @param request  Parsed transaction data
     * @param rawSms   Original SMS text (stored for audit)
     * @return Saved DTO, or throws RuntimeException if duplicate found
     */
    public TransactionResponse addSmsTransaction(TransactionRequest request, String rawSms) {
        validateRequest(request);
        LocalDate date = LocalDate.parse(request.getDate());

        // ── Duplicate check ──────────────────────────────────────
        Optional<Transaction> duplicate = repo.findDuplicate(request.getName(), request.getAmount(), date);
        if (duplicate.isPresent()) {
            log.warn("Duplicate SMS transaction rejected: name={}, amount={}, date={}",
                request.getName(), request.getAmount(), date);
            throw new IllegalStateException("Duplicate transaction: " + request.getName()
                + " ₹" + request.getAmount() + " on " + date);
        }

        Transaction t = buildTransaction(request, Transaction.Source.SMS, rawSms);
        Transaction saved = repo.save(t);
        log.info("SMS transaction saved: {}", saved);
        return TransactionResponse.from(saved);
    }

    // ─────────────────────────────────────────────────────────────
    // GET ALL
    // ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TransactionResponse> getAllTransactions() {
        return repo.findAllByOrderByDateDescCreatedAtDesc()
            .stream()
            .map(TransactionResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getMonthlyTransactions(int year, int month) {
        return repo.findByYearAndMonth(year, month)
            .stream()
            .map(TransactionResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getRecentSmsImports() {
        return repo.findRecentSmsImports()
            .stream()
            .map(TransactionResponse::from)
            .collect(Collectors.toList());
    }

    // ─────────────────────────────────────────────────────────────
    // DELETE
    // ─────────────────────────────────────────────────────────────

    public void deleteTransaction(Long id) {
        if (!repo.existsById(id)) {
            throw new EntityNotFoundException("Transaction not found: id=" + id);
        }
        repo.deleteById(id);
        log.info("Transaction deleted: id={}", id);
    }

    // ─────────────────────────────────────────────────────────────
    // SUMMARY
    // ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public SummaryResponse getSummary() {
        YearMonth current = YearMonth.now();
        int year  = current.getYear();
        int month = current.getMonthValue();

        SummaryResponse summary = new SummaryResponse();

        // Grand total
        summary.setTotalAllTime(repo.getTotalAmount());

        // Monthly total
        summary.setTotalThisMonth(repo.sumByYearAndMonth(year, month));

        // All-time category breakdown
        List<Object[]> allCats = repo.getCategoryWiseTotals();
        Map<String, Double> catBreakdown = new LinkedHashMap<>();
        for (Object[] row : allCats) {
            catBreakdown.put((String) row[0], ((Number) row[1]).doubleValue());
        }
        summary.setCategoryBreakdown(catBreakdown);

        // Monthly category breakdown
        List<Object[]> monthlyCats = repo.getMonthlyCategoryTotals(year, month);
        Map<String, Double> monthlyBreakdown = new LinkedHashMap<>();
        for (Object[] row : monthlyCats) {
            monthlyBreakdown.put((String) row[0], ((Number) row[1]).doubleValue());
        }
        summary.setMonthlyBreakdown(monthlyBreakdown);

        // Top category
        summary.setTopCategory(catBreakdown.isEmpty() ? null : catBreakdown.keySet().iterator().next());

        // Counts
        summary.setTransactionCount((int) repo.count());
        summary.setMonthlyCount(repo.findByYearAndMonth(year, month).size());

        return summary;
    }

    // ─────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────

    private Transaction buildTransaction(TransactionRequest req, Transaction.Source source, String rawSms) {
        String category = req.getCategory();
        // Auto-detect if not provided or invalid
        if (category == null || !MerchantCategoryConfig.VALID_CATEGORIES.contains(category)) {
            category = categoryConfig.detectCategory(req.getName());
        }
        return new Transaction(
            req.getName().trim(),
            req.getAmount(),
            category,
            LocalDate.parse(req.getDate()),
            source,
            rawSms
        );
    }

    private void validateRequest(TransactionRequest req) {
        if (req.getName() == null || req.getName().isBlank())
            throw new IllegalArgumentException("Name is required");
        if (req.getAmount() == null || req.getAmount() <= 0)
            throw new IllegalArgumentException("Amount must be > 0");
        if (req.getDate() == null || req.getDate().isBlank())
            throw new IllegalArgumentException("Date is required");
        try {
            LocalDate.parse(req.getDate());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid date format. Use YYYY-MM-DD");
        }
    }
}
