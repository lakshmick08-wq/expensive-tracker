package java;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ExpenseService.java
 *
 * Business logic layer for the Expense Tracker.
 * Delegates file I/O to FileUtil and operates on Expense objects.
 *
 * Mirrors the JavaScript ExpenseService in script.js.
 */
public class ExpenseService {

    private final FileUtil fileUtil;

    /** Valid categories enforced by the service */
    private static final Set<String> VALID_CATEGORIES = Set.of(
        "Food", "Travel", "Shopping", "Bills", "Health", "Education", "Others"
    );

    // ── Constructor ─────────────────────────────────────────────

    public ExpenseService(FileUtil fileUtil) {
        this.fileUtil = fileUtil;
    }

    // ── addExpense ───────────────────────────────────────────────

    /**
     * Validates and persists a new expense.
     *
     * @param name     Expense name (non-empty, max 80 chars)
     * @param amount   Amount in ₹ (must be > 0)
     * @param category Must be one of the valid categories
     * @param date     ISO-8601 date string (YYYY-MM-DD)
     * @return The newly created Expense, or throws IllegalArgumentException on bad input.
     */
    public Expense addExpense(String name, double amount, String category, String date) {
        // Validate
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Expense name cannot be empty.");
        if (name.trim().length() > 80)
            throw new IllegalArgumentException("Name must not exceed 80 characters.");
        if (amount <= 0)
            throw new IllegalArgumentException("Amount must be greater than zero.");
        if (!VALID_CATEGORIES.contains(category))
            throw new IllegalArgumentException("Invalid category: " + category);
        if (date == null || date.isBlank())
            throw new IllegalArgumentException("Date cannot be empty.");

        Expense expense = new Expense(
            UUID.randomUUID().toString(),
            name.trim(),
            Math.round(amount * 100.0) / 100.0,
            category,
            date
        );

        fileUtil.saveExpense(expense);
        return expense;
    }

    // ── deleteExpense ────────────────────────────────────────────

    /**
     * Removes an expense by its unique id.
     *
     * @param id UUID of the expense to remove.
     * @return true if removed, false if not found.
     */
    public boolean deleteExpense(String id) {
        List<Expense> expenses = fileUtil.readExpenses();
        int before = expenses.size();
        expenses.removeIf(e -> e.getId().equals(id));

        if (expenses.size() == before) return false;

        fileUtil.updateExpenseFile(expenses);
        return true;
    }

    // ── getAllExpenses ───────────────────────────────────────────

    /**
     * Returns all stored expenses, sorted by date descending.
     *
     * @return Unmodifiable list of all expenses.
     */
    public List<Expense> getAllExpenses() {
        return fileUtil.readExpenses().stream()
            .sorted(Comparator.comparing(Expense::getDate).reversed())
            .collect(Collectors.toUnmodifiableList());
    }

    // ── getMonthlyExpense ────────────────────────────────────────

    /**
     * Returns the total expenses for the current calendar month.
     *
     * @return Total amount as double.
     */
    public double getMonthlyExpense() {
        LocalDate now  = LocalDate.now();
        int currentYear  = now.getYear();
        int currentMonth = now.getMonthValue();

        return fileUtil.readExpenses().stream()
            .filter(e -> {
                LocalDate d = LocalDate.parse(e.getDate(),
                    DateTimeFormatter.ISO_LOCAL_DATE);
                return d.getYear() == currentYear
                    && d.getMonthValue() == currentMonth;
            })
            .mapToDouble(Expense::getAmount)
            .sum();
    }

    // ── getCategoryWiseExpense ───────────────────────────────────

    /**
     * Returns a map of category → total amount spent.
     *
     * @return Map<String, Double> with entries for each category that has expenses.
     */
    public Map<String, Double> getCategoryWiseExpense() {
        Map<String, Double> result = new LinkedHashMap<>();

        fileUtil.readExpenses().forEach(e -> {
            result.merge(e.getCategory(), e.getAmount(), Double::sum);
        });

        // Sort by value descending
        return result.entrySet().stream()
            .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                Map.Entry::getValue,
                (a, b) -> a,
                LinkedHashMap::new
            ));
    }

    // ── getTotalExpense ──────────────────────────────────────────

    /**
     * Returns the grand total of all expenses.
     *
     * @return Total as double.
     */
    public double getTotalExpense() {
        return fileUtil.readExpenses().stream()
            .mapToDouble(Expense::getAmount)
            .sum();
    }

    // ── getTopCategory ───────────────────────────────────────────

    /**
     * Returns the category with the highest total spend, or null if no expenses.
     *
     * @return Category name string, or null.
     */
    public String getTopCategory() {
        return getCategoryWiseExpense().entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey)
            .orElse(null);
    }

    // ── printSummary ─────────────────────────────────────────────

    /**
     * Prints a formatted summary to stdout (for CLI / debugging).
     */
    public void printSummary() {
        System.out.printf("%-25s ₹%.2f%n", "Total Expenses:", getTotalExpense());
        System.out.printf("%-25s ₹%.2f%n", "This Month Expenses:", getMonthlyExpense());
        System.out.printf("%-25s %s%n",    "Top Category:", getTopCategory());
        System.out.println();
        System.out.println("Category Breakdown:");
        getCategoryWiseExpense().forEach((cat, amt) ->
            System.out.printf("  %-15s ₹%.2f%n", cat + ":", amt)
        );
    }
}
