package com.expense.tracker.service;

import com.expense.tracker.config.MerchantCategoryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SmsParserService — Server-side SMS transaction parser.
 *
 * Supports SMS formats from:
 *   SBI, HDFC, ICICI, Axis, Kotak, Canara, Union Bank, BOB, PNB
 *   UPI apps: PhonePe, Google Pay, Paytm
 *
 * Rejects OTP messages and promotional SMS.
 *
 * Designed for extensibility: add new patterns in AMOUNT_PATTERNS / DATE_PATTERNS.
 */
@Service
public class SmsParserService {

    private static final Logger log = LoggerFactory.getLogger(SmsParserService.class);

    private final MerchantCategoryConfig categoryConfig;

    public SmsParserService(MerchantCategoryConfig categoryConfig) {
        this.categoryConfig = categoryConfig;
    }

    // ── Result record ─────────────────────────────────────────────

    /** Holds all extracted fields from a parsed SMS. */
    public static class ParsedTransaction {
        public String  merchant;
        public double  amount;
        public LocalDate date;
        public String  transactionType; // "Debit" or "Credit"
        public String  bank;
        public String  category;
    }

    // ── OTP / Promo detection ─────────────────────────────────────

    /** Patterns that indicate an OTP or promotional message — skip these. */
    private static final Pattern[] REJECT_PATTERNS = {
        Pattern.compile("(?i)\\bOTP\\b"),
        Pattern.compile("(?i)\\bone.?time.?password\\b"),
        Pattern.compile("(?i)\\bverification.?code\\b"),
        Pattern.compile("(?i)\\bpromo(?:tion)?\\b"),
        Pattern.compile("(?i)\\boffer\\b.*\\bvalid\\b"),
        Pattern.compile("(?i)\\bcashback.?offer\\b"),
        Pattern.compile("(?i)\\bwelcome.?bonus\\b"),
    };

    // ── Amount patterns (ordered most-specific first) ─────────────

    private static final Pattern[] AMOUNT_PATTERNS = {
        // INR 1,234.56 / INR1234.56
        Pattern.compile("(?i)INR\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
        // Rs. 1,234 / Rs.1234.50
        Pattern.compile("(?i)Rs\\.?\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
        // ₹1,234.56
        Pattern.compile("[₹\u20B9]\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
        // "debited by 1234.56" / "of 1234" / "spent 1234"
        Pattern.compile("(?i)(?:debited by|of|spent|for)\\s+(?:INR|Rs\\.?|[₹\u20B9])?\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
        // "Txn of 99"
        Pattern.compile("(?i)Txn\\s+of\\s+(?:INR|Rs\\.?)?\\s*([\\d,]+(?:\\.\\d{1,2})?)"),
    };

    // ── Date patterns ─────────────────────────────────────────────

    private static final Map<Pattern, DateTimeFormatter> DATE_PATTERNS = new HashMap<>();

    static {
        // 22-Jul-2026 / 22-Jul-26
        DATE_PATTERNS.put(
            Pattern.compile("(\\d{1,2})[\\-/\\s]([A-Za-z]{3})[\\-/\\s](\\d{2,4})"),
            null // handled specially
        );
        // 22/07/2026 or 22-07-2026
        DATE_PATTERNS.put(
            Pattern.compile("(\\d{2})[\\-/](\\d{2})[\\-/](\\d{4})"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy")
        );
        // 2026-07-22 (ISO)
        DATE_PATTERNS.put(
            Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})"),
            DateTimeFormatter.ISO_LOCAL_DATE
        );
    }

    private static final Map<String, String> MONTH_MAP = Map.ofEntries(
        Map.entry("jan","01"), Map.entry("feb","02"), Map.entry("mar","03"),
        Map.entry("apr","04"), Map.entry("may","05"), Map.entry("jun","06"),
        Map.entry("jul","07"), Map.entry("aug","08"), Map.entry("sep","09"),
        Map.entry("oct","10"), Map.entry("nov","11"), Map.entry("dec","12")
    );

    // ── Bank detection ────────────────────────────────────────────

    private static final Map<Pattern, String> BANK_PATTERNS = Map.of(
        Pattern.compile("(?i)hdfc"),   "HDFC",
        Pattern.compile("(?i)icici"),  "ICICI",
        Pattern.compile("(?i)sbi|state bank"), "SBI",
        Pattern.compile("(?i)axis"),   "Axis",
        Pattern.compile("(?i)kotak"),  "Kotak",
        Pattern.compile("(?i)canara"), "Canara",
        Pattern.compile("(?i)union bank"), "Union Bank",
        Pattern.compile("(?i)bob|bank of baroda"), "BOB",
        Pattern.compile("(?i)pnb|punjab national"), "PNB"
    );

    // ── Merchant patterns ─────────────────────────────────────────

    private static final Pattern[] MERCHANT_PATTERNS = {
        // "at MERCHANT UPI" / "at MERCHANT POS"
        Pattern.compile("(?i)(?:at|to|@)\\s+([A-Z][A-Z0-9\\s&'\\-\\.]{1,30}?)(?:\\s+UPI|\\s+POS|\\.|,|$)"),
        // "spent at MERCHANT" / "paid to MERCHANT"
        Pattern.compile("(?i)(?:spent at|debited at|paid to|purchase at)\\s+([A-Z][A-Z0-9\\s&'\\-\\.]{1,30}?)(?:\\s+UPI|\\.|,|$)"),
        // PhonePe: "Transaction at MERCHANT"
        Pattern.compile("(?i)Transaction\\s+at\\s+([A-Z][A-Z0-9\\s&'\\-\\.]{1,30}?)(?:\\s|\\.|,)"),
    };

    private static final String[] MERCHANT_SKIP_WORDS =
        {"UPI", "NEFT", "IMPS", "RTGS", "POS", "ATM", "VPA", "A/C", "AC", "DEBIT", "CREDIT"};

    // ─────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────

    /**
     * Checks if the SMS should be processed as a bank transaction.
     * Rejects OTPs, promotions, and non-debit messages.
     *
     * @param smsText Raw SMS text
     * @return true if it looks like a bank debit transaction
     */
    public boolean isTransactionSms(String smsText) {
        if (smsText == null || smsText.length() < 20) return false;

        // Reject OTP / promo
        for (Pattern p : REJECT_PATTERNS) {
            if (p.matcher(smsText).find()) {
                log.debug("SMS rejected (OTP/Promo): {}", smsText.substring(0, Math.min(50, smsText.length())));
                return false;
            }
        }

        // Must have an amount
        return extractAmount(smsText).isPresent();
    }

    /**
     * Parses a raw bank SMS into a ParsedTransaction.
     *
     * @param smsText Raw SMS text
     * @return Optional containing parsed data, or empty if parsing failed
     */
    public Optional<ParsedTransaction> parse(String smsText) {
        if (!isTransactionSms(smsText)) return Optional.empty();

        Optional<Double> amount = extractAmount(smsText);
        if (amount.isEmpty()) return Optional.empty();

        ParsedTransaction result = new ParsedTransaction();
        result.amount          = amount.get();
        result.date            = extractDate(smsText).orElse(LocalDate.now());
        result.merchant        = detectMerchant(smsText);
        result.transactionType = detectTransactionType(smsText);
        result.bank            = detectBank(smsText);
        result.category        = categoryConfig.detectCategory(result.merchant);

        log.info("SMS parsed: merchant={}, amount={}, category={}, date={}",
            result.merchant, result.amount, result.category, result.date);

        return Optional.of(result);
    }

    // ─────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────

    private Optional<Double> extractAmount(String sms) {
        for (Pattern p : AMOUNT_PATTERNS) {
            Matcher m = p.matcher(sms);
            if (m.find()) {
                try {
                    double val = Double.parseDouble(m.group(1).replace(",", ""));
                    if (val > 0) return Optional.of(Math.round(val * 100.0) / 100.0);
                } catch (NumberFormatException ignored) {}
            }
        }
        return Optional.empty();
    }

    private Optional<LocalDate> extractDate(String sms) {
        // Try "22-Jul-2026" pattern first
        Pattern named = Pattern.compile("(\\d{1,2})[\\-/\\s]([A-Za-z]{3})[\\-/\\s](\\d{2,4})");
        Matcher m = named.matcher(sms);
        if (m.find()) {
            String day   = m.group(1).length() == 1 ? "0" + m.group(1) : m.group(1);
            String month = MONTH_MAP.get(m.group(2).toLowerCase());
            String year  = m.group(3).length() == 2 ? "20" + m.group(3) : m.group(3);
            if (month != null) {
                try {
                    return Optional.of(LocalDate.parse(year + "-" + month + "-" + day, DateTimeFormatter.ISO_LOCAL_DATE));
                } catch (Exception ignored) {}
            }
        }
        // Try dd/mm/yyyy
        Pattern numeric = Pattern.compile("(\\d{2})[\\-/](\\d{2})[\\-/](\\d{4})");
        Matcher m2 = numeric.matcher(sms);
        if (m2.find()) {
            try {
                return Optional.of(LocalDate.parse(m2.group(1) + "-" + m2.group(2) + "-" + m2.group(3),
                    DateTimeFormatter.ofPattern("dd-MM-yyyy")));
            } catch (Exception ignored) {}
        }
        return Optional.empty();
    }

    private String detectMerchant(String sms) {
        // First: check known merchant list via category config
        String lower = sms.toLowerCase();
        for (String keyword : categoryConfig.getMerchantMap().keySet()) {
            if (lower.contains(keyword)) {
                // Capitalize nicely
                return capitalise(keyword);
            }
        }
        // Fallback: regex extraction
        for (Pattern p : MERCHANT_PATTERNS) {
            Matcher m = p.matcher(sms);
            if (m.find()) {
                String raw = m.group(1).trim();
                if (!isSkipWord(raw.toUpperCase())) return raw.trim();
            }
        }
        return "Unknown Merchant";
    }

    private String detectTransactionType(String sms) {
        if (sms.matches("(?i).*\\b(credited|credit|received|deposited)\\b.*")) return "Credit";
        return "Debit";
    }

    private String detectBank(String sms) {
        for (Map.Entry<Pattern, String> e : BANK_PATTERNS.entrySet()) {
            if (e.getKey().matcher(sms).find()) return e.getValue();
        }
        return null;
    }

    private boolean isSkipWord(String word) {
        for (String skip : MERCHANT_SKIP_WORDS) {
            if (word.equals(skip)) return true;
        }
        return false;
    }

    private String capitalise(String s) {
        if (s == null || s.isEmpty()) return s;
        String[] words = s.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
            }
        }
        return sb.toString().trim();
    }
}
