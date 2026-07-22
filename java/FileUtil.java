package java;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * FileUtil.java
 *
 * Handles reading and writing expense data to a CSV flat file.
 * Mirrors the role of LocalStorage in the JavaScript frontend (storage.js).
 *
 * File format (CSV):
 *   id,name,amount,category,date
 *
 * Usage:
 *   FileUtil fileUtil = new FileUtil("data/expenses.csv");
 *   ExpenseService service = new ExpenseService(fileUtil);
 */
public class FileUtil {

    /** Path to the data file */
    private final Path dataFilePath;

    /** CSV header row */
    private static final String CSV_HEADER = "id,name,amount,category,date";

    // ── Constructor ─────────────────────────────────────────────

    /**
     * @param filePath Relative or absolute path to the CSV data file.
     */
    public FileUtil(String filePath) {
        this.dataFilePath = Paths.get(filePath);
        ensureFileExists();
    }

    // ── saveExpense ──────────────────────────────────────────────

    /**
     * Appends a single expense as a new CSV row.
     *
     * @param expense Expense object to persist.
     */
    public void saveExpense(Expense expense) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                dataFilePath, StandardOpenOption.APPEND, StandardOpenOption.CREATE)) {
            writer.write(expense.toCSV());
            writer.newLine();
        } catch (IOException e) {
            System.err.println("[FileUtil] Failed to save expense: " + e.getMessage());
            throw new RuntimeException("Failed to save expense.", e);
        }
    }

    // ── readExpenses ─────────────────────────────────────────────

    /**
     * Reads all expenses from the CSV file.
     * Skips the header row and any malformed lines.
     *
     * @return Mutable list of Expense objects.
     */
    public List<Expense> readExpenses() {
        try {
            if (!Files.exists(dataFilePath)) return new ArrayList<>();

            return Files.lines(dataFilePath)
                .filter(line -> !line.isBlank() && !line.startsWith("id,"))
                .map(Expense::fromCSV)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));

        } catch (IOException e) {
            System.err.println("[FileUtil] Failed to read expenses: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    // ── updateExpenseFile ────────────────────────────────────────

    /**
     * Overwrites the entire data file with the provided expense list.
     * Used after deletions or bulk updates.
     *
     * @param expenses Updated list of all expenses.
     */
    public void updateExpenseFile(List<Expense> expenses) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                dataFilePath, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.CREATE)) {

            writer.write(CSV_HEADER);
            writer.newLine();

            for (Expense e : expenses) {
                writer.write(e.toCSV());
                writer.newLine();
            }

        } catch (IOException e) {
            System.err.println("[FileUtil] Failed to update expense file: " + e.getMessage());
            throw new RuntimeException("Failed to update expense file.", e);
        }
    }

    // ── clearAll ─────────────────────────────────────────────────

    /**
     * Deletes all expense data (resets the file to header only).
     */
    public void clearAll() {
        updateExpenseFile(Collections.emptyList());
    }

    // ── Helpers ──────────────────────────────────────────────────

    /**
     * Ensures the data file and its parent directories exist.
     * Writes the CSV header if the file is new.
     */
    private void ensureFileExists() {
        try {
            Path parent = dataFilePath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            if (!Files.exists(dataFilePath)) {
                Files.createFile(dataFilePath);
                try (BufferedWriter writer = Files.newBufferedWriter(dataFilePath)) {
                    writer.write(CSV_HEADER);
                    writer.newLine();
                }
                System.out.println("[FileUtil] Created new data file: " + dataFilePath.toAbsolutePath());
            }
        } catch (IOException e) {
            System.err.println("[FileUtil] Failed to initialise data file: " + e.getMessage());
            throw new RuntimeException("Cannot initialise data file.", e);
        }
    }

    /** Returns the absolute path of the data file (useful for debugging). */
    public String getDataFilePath() {
        return dataFilePath.toAbsolutePath().toString();
    }

    // ── main (quick smoke test) ──────────────────────────────────

    /**
     * Simple smoke test — run directly to verify FileUtil works.
     * Usage: javac java/FileUtil.java java/Expense.java && java java.FileUtil
     */
    public static void main(String[] args) {
        FileUtil fu = new FileUtil("data/expenses.csv");
        ExpenseService svc = new ExpenseService(fu);

        // Add sample expenses
        svc.addExpense("Lunch",       120.00, "Food",      "2025-06-01");
        svc.addExpense("Metro card",  250.00, "Travel",    "2025-06-02");
        svc.addExpense("Books",       800.00, "Education", "2025-06-10");
        svc.addExpense("Electricity", 1500.00,"Bills",     "2025-06-15");

        System.out.println("All Expenses:");
        svc.getAllExpenses().forEach(System.out::println);

        System.out.println();
        svc.printSummary();
    }
}
