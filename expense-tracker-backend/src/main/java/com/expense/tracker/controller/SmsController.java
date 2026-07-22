package com.expense.tracker.controller;

import com.expense.tracker.dto.SmsParseRequest;
import com.expense.tracker.dto.TransactionRequest;
import com.expense.tracker.dto.TransactionResponse;
import com.expense.tracker.service.SmsParserService;
import com.expense.tracker.service.SmsParserService.ParsedTransaction;
import com.expense.tracker.service.TransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

/**
 * SmsController — REST endpoint for Android SMS import.
 *
 * Endpoints:
 *   POST /api/sms/parse     Accepts raw SMS text, parses, saves, and returns the transaction
 *   POST /api/sms/validate  Checks if an SMS is a valid transaction without saving
 */
@RestController
@RequestMapping("/api/sms")
public class SmsController {

    private static final Logger log = LoggerFactory.getLogger(SmsController.class);

    private final SmsParserService   parser;
    private final TransactionService transactionService;

    public SmsController(SmsParserService parser, TransactionService transactionService) {
        this.parser             = parser;
        this.transactionService = transactionService;
    }

    // ── POST /api/sms/parse ───────────────────────────────────────

    /**
     * Main endpoint called by the Android app when a new bank SMS arrives.
     *
     * Flow:
     *   1. Reject OTPs / promo SMS
     *   2. Extract amount, merchant, date, category
     *   3. Duplicate check
     *   4. Save to DB
     *   5. Return the saved transaction
     *
     * HTTP 201 = saved successfully
     * HTTP 400 = not a transaction SMS
     * HTTP 409 = duplicate transaction
     */
    @PostMapping("/parse")
    public ResponseEntity<?> parseSms(@RequestBody SmsParseRequest request) {
        String smsText = request.getSmsText();
        log.info("SMS parse request from device={}: {}",
            request.getDeviceId(),
            smsText != null ? smsText.substring(0, Math.min(60, smsText.length())) : "null");

        if (smsText == null || smsText.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "SMS text is required"));
        }

        // Parse the SMS
        Optional<ParsedTransaction> parsed = parser.parse(smsText);
        if (parsed.isEmpty()) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "Not a recognisable bank transaction SMS",
                       "tip",   "Only debit transaction SMS from Indian banks are supported")
            );
        }

        // Build transaction request
        ParsedTransaction pt = parsed.get();
        TransactionRequest txReq = new TransactionRequest();
        txReq.setName(pt.merchant);
        txReq.setAmount(pt.amount);
        txReq.setCategory(pt.category);
        txReq.setDate(pt.date.toString());
        txReq.setSource("SMS");

        try {
            TransactionResponse saved = transactionService.addSmsTransaction(txReq, smsText);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (IllegalStateException e) {
            // Duplicate — return 409 Conflict
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST /api/sms/validate ────────────────────────────────────

    /**
     * Validates an SMS without saving — useful for testing parser from the web dashboard.
     *
     * Returns parsed details if valid, or an error message if not a transaction SMS.
     */
    @PostMapping("/validate")
    public ResponseEntity<?> validateSms(@RequestBody SmsParseRequest request) {
        if (request.getSmsText() == null || request.getSmsText().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "SMS text is required"));
        }

        Optional<ParsedTransaction> parsed = parser.parse(request.getSmsText());
        if (parsed.isEmpty()) {
            return ResponseEntity.ok(Map.of("valid", false, "reason", "Not a recognisable transaction SMS"));
        }

        ParsedTransaction pt = parsed.get();
        return ResponseEntity.ok(Map.of(
            "valid",    true,
            "merchant", pt.merchant,
            "amount",   pt.amount,
            "date",     pt.date.toString(),
            "category", pt.category,
            "type",     pt.transactionType,
            "bank",     pt.bank != null ? pt.bank : "Unknown"
        ));
    }
}
