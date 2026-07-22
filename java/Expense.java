package java;

/**
 * Expense.java
 *
 * Represents a single expense entry in the system.
 * Mirrors the data model used in the frontend (script.js).
 */
public class Expense {

    /** Unique identifier for the expense (UUID string). */
    private String id;

    /** Descriptive name of the expense (e.g. "Grocery shopping"). */
    private String name;

    /** Amount spent, stored as double (e.g. 450.50). */
    private double amount;

    /**
     * Category of the expense.
     * Valid values: Food, Travel, Shopping, Bills, Health, Education, Others
     */
    private String category;

    /** Date of the expense in ISO-8601 format: YYYY-MM-DD */
    private String date;

    // ── Constructors ────────────────────────────────────────────

    public Expense() {}

    public Expense(String id, String name, double amount, String category, String date) {
        this.id       = id;
        this.name     = name;
        this.amount   = amount;
        this.category = category;
        this.date     = date;
    }

    // ── Getters ─────────────────────────────────────────────────

    public String getId()       { return id; }
    public String getName()     { return name; }
    public double getAmount()   { return amount; }
    public String getCategory() { return category; }
    public String getDate()     { return date; }

    // ── Setters ─────────────────────────────────────────────────

    public void setId(String id)           { this.id = id; }
    public void setName(String name)       { this.name = name; }
    public void setAmount(double amount)   { this.amount = amount; }
    public void setCategory(String cat)    { this.category = cat; }
    public void setDate(String date)       { this.date = date; }

    // ── toString ────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Expense{id='%s', name='%s', amount=%.2f, category='%s', date='%s'}",
            id, name, amount, category, date
        );
    }

    // ── toCSV: used by FileUtil for file persistence ─────────────

    /**
     * Serialises this expense to a CSV row.
     * Format: id,name,amount,category,date
     *
     * @return Comma-separated string representation.
     */
    public String toCSV() {
        // Escape commas in name to avoid CSV parsing issues
        String safeName = name.replace(",", ";");
        return String.format("%s,%s,%.2f,%s,%s", id, safeName, amount, category, date);
    }

    /**
     * Parses an Expense from a CSV row produced by toCSV().
     *
     * @param csv A single line in format: id,name,amount,category,date
     * @return Parsed Expense object, or null if malformed.
     */
    public static Expense fromCSV(String csv) {
        if (csv == null || csv.isBlank()) return null;
        String[] parts = csv.split(",", 5);
        if (parts.length != 5) return null;

        try {
            return new Expense(
                parts[0].trim(),
                parts[1].trim(),
                Double.parseDouble(parts[2].trim()),
                parts[3].trim(),
                parts[4].trim()
            );
        } catch (NumberFormatException e) {
            System.err.println("[Expense] Failed to parse CSV row: " + csv);
            return null;
        }
    }
}
