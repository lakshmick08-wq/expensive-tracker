package com.expense.tracker.config;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * MerchantCategoryConfig — Configurable merchant → category mapping.
 *
 * To add a new merchant, simply add an entry to MERCHANT_MAP.
 * Matching is case-insensitive and uses substring matching.
 *
 * Categories supported:
 *   Food, Travel, Shopping, Bills, Health, Education, Entertainment, Others
 *
 * Future: This can be loaded from a database table or YAML config
 *         to allow runtime updates without redeploying.
 */
@Component
public class MerchantCategoryConfig {

    /**
     * Ordered map of merchant keyword → category.
     * Order matters: more specific keywords first.
     */
    private static final Map<String, String> MERCHANT_MAP = new LinkedHashMap<>();

    static {
        // ── Food ────────────────────────────────────────────────
        MERCHANT_MAP.put("zomato",         "Food");
        MERCHANT_MAP.put("swiggy",         "Food");
        MERCHANT_MAP.put("dominos",        "Food");
        MERCHANT_MAP.put("domino",         "Food");
        MERCHANT_MAP.put("pizza hut",      "Food");
        MERCHANT_MAP.put("mcdonald",       "Food");
        MERCHANT_MAP.put("kfc",            "Food");
        MERCHANT_MAP.put("burger king",    "Food");
        MERCHANT_MAP.put("starbucks",      "Food");
        MERCHANT_MAP.put("subway",         "Food");
        MERCHANT_MAP.put("blinkit",        "Food");
        MERCHANT_MAP.put("instamart",      "Food");
        MERCHANT_MAP.put("dunzo",          "Food");
        MERCHANT_MAP.put("reliance fresh", "Food");
        MERCHANT_MAP.put("bigbasket",      "Food");
        MERCHANT_MAP.put("grofers",        "Food");
        MERCHANT_MAP.put("dmart",          "Food");
        MERCHANT_MAP.put("d-mart",         "Food");
        MERCHANT_MAP.put("more supermarket","Food");
        MERCHANT_MAP.put("licious",        "Food");

        // ── Travel ──────────────────────────────────────────────
        MERCHANT_MAP.put("uber",           "Travel");
        MERCHANT_MAP.put("ola",            "Travel");
        MERCHANT_MAP.put("rapido",         "Travel");
        MERCHANT_MAP.put("redbus",         "Travel");
        MERCHANT_MAP.put("irctc",          "Travel");
        MERCHANT_MAP.put("makemytrip",     "Travel");
        MERCHANT_MAP.put("goibibo",        "Travel");
        MERCHANT_MAP.put("indigo",         "Travel");
        MERCHANT_MAP.put("air india",      "Travel");
        MERCHANT_MAP.put("spicejet",       "Travel");
        MERCHANT_MAP.put("yulu",           "Travel");
        MERCHANT_MAP.put("metro",          "Travel");
        MERCHANT_MAP.put("cleartrip",      "Travel");

        // ── Shopping ────────────────────────────────────────────
        MERCHANT_MAP.put("amazon",         "Shopping");
        MERCHANT_MAP.put("flipkart",       "Shopping");
        MERCHANT_MAP.put("myntra",         "Shopping");
        MERCHANT_MAP.put("ajio",           "Shopping");
        MERCHANT_MAP.put("meesho",         "Shopping");
        MERCHANT_MAP.put("nykaa",          "Shopping");
        MERCHANT_MAP.put("tata cliq",      "Shopping");
        MERCHANT_MAP.put("snapdeal",       "Shopping");
        MERCHANT_MAP.put("jiomart",        "Shopping");
        MERCHANT_MAP.put("decathlon",      "Shopping");
        MERCHANT_MAP.put("ikea",           "Shopping");

        // ── Bills ───────────────────────────────────────────────
        MERCHANT_MAP.put("bescom",         "Bills");
        MERCHANT_MAP.put("airtel",         "Bills");
        MERCHANT_MAP.put("jio",            "Bills");
        MERCHANT_MAP.put("vodafone",       "Bills");
        MERCHANT_MAP.put("vi",             "Bills");
        MERCHANT_MAP.put("bsnl",           "Bills");
        MERCHANT_MAP.put("bbmp",           "Bills");
        MERCHANT_MAP.put("bwssb",          "Bills");
        MERCHANT_MAP.put("electricity",    "Bills");

        // ── Entertainment ───────────────────────────────────────
        MERCHANT_MAP.put("netflix",        "Entertainment");
        MERCHANT_MAP.put("amazon prime",   "Entertainment");
        MERCHANT_MAP.put("hotstar",        "Entertainment");
        MERCHANT_MAP.put("disney",         "Entertainment");
        MERCHANT_MAP.put("bookmyshow",     "Entertainment");
        MERCHANT_MAP.put("pvr",            "Entertainment");
        MERCHANT_MAP.put("inox",           "Entertainment");
        MERCHANT_MAP.put("spotify",        "Entertainment");
        MERCHANT_MAP.put("youtube",        "Entertainment");
        MERCHANT_MAP.put("zee5",           "Entertainment");
        MERCHANT_MAP.put("sonyliv",        "Entertainment");

        // ── Health ──────────────────────────────────────────────
        MERCHANT_MAP.put("apollo",         "Health");
        MERCHANT_MAP.put("medplus",        "Health");
        MERCHANT_MAP.put("netmeds",        "Health");
        MERCHANT_MAP.put("1mg",            "Health");
        MERCHANT_MAP.put("pharmeasy",      "Health");
        MERCHANT_MAP.put("practo",         "Health");
        MERCHANT_MAP.put("cult.fit",       "Health");
        MERCHANT_MAP.put("gym",            "Health");
        MERCHANT_MAP.put("hospital",       "Health");
        MERCHANT_MAP.put("pharmacy",       "Health");
        MERCHANT_MAP.put("clinic",         "Health");

        // ── Education ───────────────────────────────────────────
        MERCHANT_MAP.put("udemy",          "Education");
        MERCHANT_MAP.put("coursera",       "Education");
        MERCHANT_MAP.put("byju",           "Education");
        MERCHANT_MAP.put("unacademy",      "Education");
        MERCHANT_MAP.put("vedantu",        "Education");
        MERCHANT_MAP.put("duolingo",       "Education");
        MERCHANT_MAP.put("college",        "Education");
        MERCHANT_MAP.put("school",         "Education");
        MERCHANT_MAP.put("tuition",        "Education");
    }

    /** Valid categories accepted by the system. */
    public static final Set<String> VALID_CATEGORIES = Set.of(
        "Food", "Travel", "Shopping", "Bills", "Health", "Education", "Entertainment", "Others"
    );

    /**
     * Detect category from a merchant name using substring matching.
     *
     * @param merchantName The merchant name extracted from SMS or entered by user.
     * @return Category string, or "Others" if no match found.
     */
    public String detectCategory(String merchantName) {
        if (merchantName == null || merchantName.isBlank()) return "Others";
        String lower = merchantName.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : MERCHANT_MAP.entrySet()) {
            if (lower.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return "Others";
    }

    /**
     * Returns the full merchant-category map (for config endpoints).
     */
    public Map<String, String> getMerchantMap() {
        return Collections.unmodifiableMap(MERCHANT_MAP);
    }
}
