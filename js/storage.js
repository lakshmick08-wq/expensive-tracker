/**
 * storage.js — Hybrid Storage Layer
 *
 * StorageService   → Original synchronous LocalStorage (backward-compatible)
 * BackendStorage   → Async bridge that syncs with the Spring Boot REST API
 *
 * When the backend is reachable:
 *   - All reads/writes go to MySQL via the REST API
 *   - LocalStorage acts as a cache/offline fallback
 *
 * When the backend is unreachable:
 *   - LocalStorage is used automatically (offline mode)
 *   - Existing features continue working without any changes
 */

// ── Original synchronous LocalStorage layer ───────────────────────
// PRESERVED for backward compatibility with budget.js, insights.js,
// badges.js, goals.js, smsParser.js etc.
const StorageService = (() => {
  const STORAGE_KEY = 'expense_tracker_data';

  function getAll() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch (e) {
      console.error('[StorageService] Failed to read expenses:', e);
      return [];
    }
  }

  function save(expenses) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(expenses));
    } catch (e) {
      console.error('[StorageService] Failed to save expenses:', e);
    }
  }

  function add(expense) {
    const expenses = getAll();
    expenses.push(expense);
    save(expenses);
    return expenses;
  }

  function remove(id) {
    const expenses = getAll().filter(e => e.id !== id);
    save(expenses);
    return expenses;
  }

  function clear() {
    localStorage.removeItem(STORAGE_KEY);
  }

  /** Sync remote API data into LocalStorage (called after successful API fetch). */
  function syncFromApi(apiTransactions) {
    // Normalise API response shape to match local shape
    const normalised = apiTransactions.map(t => ({
      id:       String(t.id),
      name:     t.name,
      amount:   t.amount,
      category: t.category,
      date:     t.date,
      source:   t.source || 'MANUAL',
    }));
    save(normalised);
  }

  return { getAll, save, add, remove, clear, syncFromApi };
})();


// ── Async backend-aware storage bridge ───────────────────────────
/**
 * BackendStorage — Used by script.js for form submissions and deletes.
 * Falls back to StorageService (LocalStorage) when API is unreachable.
 */
const BackendStorage = (() => {

  /**
   * Load all transactions.
   * Tries API first; falls back to LocalStorage on failure.
   * @returns {Promise<Array>}
   */
  async function loadAll() {
    if (typeof ApiService === 'undefined') return StorageService.getAll();
    try {
      const data = await ApiService.getAllTransactions();
      StorageService.syncFromApi(data);   // keep local cache fresh
      return StorageService.getAll();      // return normalised local copy
    } catch {
      console.warn('[BackendStorage] API unavailable — using LocalStorage fallback');
      return StorageService.getAll();
    }
  }

  /**
   * Add a new transaction.
   * On success: syncs the new ID back to LocalStorage.
   * On failure: falls back to LocalStorage-only.
   * @param {Object} formData — { name, amount, category, date }
   * @returns {Promise<Object>} Saved expense object
   */
  async function addExpense(formData) {
    if (typeof ApiService !== 'undefined' && ApiService.isOnline()) {
      try {
        const saved = await ApiService.addTransaction({
          name:     formData.name.trim(),
          amount:   parseFloat(parseFloat(formData.amount).toFixed(2)),
          category: formData.category,
          date:     formData.date,
          source:   'MANUAL',
        });
        // Sync local cache
        await loadAll();
        return saved;
      } catch (err) {
        console.warn('[BackendStorage] API add failed, falling back:', err.message);
      }
    }
    // LocalStorage fallback
    const expense = {
      id:       'local-' + Date.now().toString(36),
      name:     formData.name.trim(),
      amount:   parseFloat(parseFloat(formData.amount).toFixed(2)),
      category: formData.category,
      date:     formData.date,
      source:   'MANUAL',
    };
    StorageService.add(expense);
    return expense;
  }

  /**
   * Delete a transaction by ID.
   * Handles both numeric (API) and string (LocalStorage) IDs.
   * @param {string|number} id
   */
  async function removeExpense(id) {
    const numericId = parseInt(id, 10);
    if (typeof ApiService !== 'undefined' && ApiService.isOnline() && !isNaN(numericId)) {
      try {
        await ApiService.deleteTransaction(numericId);
        await loadAll();
        return;
      } catch (err) {
        console.warn('[BackendStorage] API delete failed, falling back:', err.message);
      }
    }
    StorageService.remove(String(id));
  }

  return { loadAll, addExpense, removeExpense };
})();
