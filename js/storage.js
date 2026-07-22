/**
 * storage.js — LocalStorage Abstraction Layer
 *
 * Manages all read/write operations for expenses in localStorage.
 * Mirrors the responsibilities of FileUtil.java and part of ExpenseService.java.
 *
 * Functions:
 *   StorageService.getAll()         → returns all expenses array
 *   StorageService.save(expenses)   → overwrites entire store
 *   StorageService.add(expense)     → appends a new expense
 *   StorageService.remove(id)       → deletes by id
 *   StorageService.clear()          → wipes all data
 */

const StorageService = (() => {
  const STORAGE_KEY = 'expense_tracker_data';

  /**
   * Reads and parses the expense list from localStorage.
   * @returns {Array} Array of expense objects (empty if none).
   */
  function getAll() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch (e) {
      console.error('[StorageService] Failed to read expenses:', e);
      return [];
    }
  }

  /**
   * Overwrites the entire expenses array in localStorage.
   * @param {Array} expenses - Full array of expense objects.
   */
  function save(expenses) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(expenses));
    } catch (e) {
      console.error('[StorageService] Failed to save expenses:', e);
    }
  }

  /**
   * Adds a single expense to the stored list.
   * @param {Object} expense - Expense object to add.
   * @returns {Array} Updated expenses array.
   */
  function add(expense) {
    const expenses = getAll();
    expenses.push(expense);
    save(expenses);
    return expenses;
  }

  /**
   * Removes an expense by its unique id.
   * @param {string} id - UUID of the expense to remove.
   * @returns {Array} Updated expenses array.
   */
  function remove(id) {
    const expenses = getAll().filter(e => e.id !== id);
    save(expenses);
    return expenses;
  }

  /**
   * Clears all stored expenses.
   */
  function clear() {
    localStorage.removeItem(STORAGE_KEY);
  }

  // Public API
  return { getAll, save, add, remove, clear };
})();
