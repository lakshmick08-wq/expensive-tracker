package com.expense.tracker.controller;

import com.expense.tracker.dto.SummaryResponse;
import com.expense.tracker.dto.TransactionRequest;
import com.expense.tracker.dto.TransactionResponse;
import com.expense.tracker.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * TransactionController — REST API for expense transactions.
 *
 * Endpoints:
 *   POST   /api/transactions          Add a new manual transaction
 *   GET    /api/transactions          Get all transactions
 *   GET    /api/transactions/monthly  Get this month's transactions
 *   DELETE /api/transactions/{id}     Delete a transaction
 *   GET    /api/summary               Dashboard summary (totals + breakdown)
 *   GET    /api/health                Health check
 */
@RestController
@RequestMapping("/api")
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    // ── POST /api/transactions ────────────────────────────────────

    @PostMapping("/transactions")
    public ResponseEntity<TransactionResponse> addTransaction(
            @Valid @RequestBody TransactionRequest request) {
        TransactionResponse saved = service.addManualTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    // ── GET /api/transactions ─────────────────────────────────────

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionResponse>> getAllTransactions() {
        return ResponseEntity.ok(service.getAllTransactions());
    }

    // ── GET /api/transactions/monthly ────────────────────────────

    @GetMapping("/transactions/monthly")
    public ResponseEntity<List<TransactionResponse>> getMonthlyTransactions(
            @RequestParam(defaultValue = "0") int year,
            @RequestParam(defaultValue = "0") int month) {
        // Default to current month
        java.time.YearMonth ym = (year == 0 || month == 0)
            ? java.time.YearMonth.now()
            : java.time.YearMonth.of(year, month);
        return ResponseEntity.ok(service.getMonthlyTransactions(ym.getYear(), ym.getMonthValue()));
    }

    // ── GET /api/transactions/sms-imports ────────────────────────

    @GetMapping("/transactions/sms-imports")
    public ResponseEntity<List<TransactionResponse>> getSmsImports() {
        return ResponseEntity.ok(service.getRecentSmsImports());
    }

    // ── DELETE /api/transactions/{id} ────────────────────────────

    @DeleteMapping("/transactions/{id}")
    public ResponseEntity<Map<String, String>> deleteTransaction(@PathVariable Long id) {
        service.deleteTransaction(id);
        return ResponseEntity.ok(Map.of("message", "Transaction deleted successfully", "id", id.toString()));
    }

    // ── GET /api/summary ─────────────────────────────────────────

    @GetMapping("/summary")
    public ResponseEntity<SummaryResponse> getSummary() {
        return ResponseEntity.ok(service.getSummary());
    }

    // ── GET /api/health ──────────────────────────────────────────

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status",  "UP",
            "service", "Expense Tracker API",
            "version", "1.0.0"
        ));
    }

    // ── Global error handler ─────────────────────────────────────

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleValidationError(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateError(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(jakarta.persistence.EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(jakarta.persistence.EntityNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }
}
