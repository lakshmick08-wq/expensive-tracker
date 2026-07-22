/**
 * script.js — Main Application Controller
 *
 * Orchestrates the Expense Tracker UI:
 *   - Form submission & validation
 *   - Rendering the expense table
 *   - Computing and displaying summary statistics
 *   - Delegating storage to StorageService (storage.js)
 *   - Delegating chart rendering to ChartManager (chart.js)
 *
 * Mirrors the responsibilities of ExpenseService.java
 */

// ─────────────────────────────────────────────────────────────
// CATEGORY EMOJIS
// ─────────────────────────────────────────────────────────────
const CATEGORY_EMOJI = {
  Food: '🍔', Travel: '✈️', Shopping: '🛍️',
  Bills: '💡', Health: '🏥', Education: '📚', Others: '📦',
};

// ─────────────────────────────────────────────────────────────
// UTILITY: generate UUID
// ─────────────────────────────────────────────────────────────
function generateId() {
  return 'exp-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 7);
}

// ─────────────────────────────────────────────────────────────
// UTILITY: format currency
// ─────────────────────────────────────────────────────────────
function formatCurrency(amount) {
  return '₹' + parseFloat(amount).toLocaleString('en-IN', {
    minimumFractionDigits: 2, maximumFractionDigits: 2,
  });
}

// ─────────────────────────────────────────────────────────────
// UTILITY: format date display
// ─────────────────────────────────────────────────────────────
function formatDate(isoDate) {
  const [y, m, d] = isoDate.split('-');
  const months = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];
  return `${d} ${months[parseInt(m, 10) - 1]} ${y}`;
}

// ─────────────────────────────────────────────────────────────
// UTILITY: Toast notification
// ─────────────────────────────────────────────────────────────
function showToast(message, type = 'success') {
  let container = document.querySelector('.toast-container');
  if (!container) {
    container = document.createElement('div');
    container.className = 'toast-container';
    document.body.appendChild(container);
  }

  const toast = document.createElement('div');
  toast.className = `toast ${type}`;
  toast.textContent = message;
  container.appendChild(toast);

  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateY(8px)';
    toast.style.transition = '0.25s ease';
    setTimeout(() => toast.remove(), 300);
  }, 2800);
}

// ─────────────────────────────────────────────────────────────
// STATE
// ─────────────────────────────────────────────────────────────
let currentSort   = { key: 'date', dir: 'desc' };
let currentSearch  = '';
let currentFilter  = ''; // category filter
let searchDebounce = null;

// ─────────────────────────────────────────────────────────────
// FORM VALIDATION
// ─────────────────────────────────────────────────────────────
function clearErrors() {
  ['name', 'amount', 'category', 'date'].forEach(field => {
    document.getElementById(`error-${field}`).textContent = '';
    const input = document.getElementById(`expense-${field}`);
    input && input.classList.remove('has-error');
  });
}

function setError(field, message) {
  document.getElementById(`error-${field}`).textContent = message;
  const input = document.getElementById(`expense-${field}`);
  input && input.classList.add('has-error');
}

function validateForm(data) {
  let valid = true;

  if (!data.name.trim()) {
    setError('name', 'Expense name is required.');
    valid = false;
  } else if (data.name.trim().length < 2) {
    setError('name', 'Name must be at least 2 characters.');
    valid = false;
  }

  if (!data.amount || isNaN(data.amount) || parseFloat(data.amount) <= 0) {
    setError('amount', 'Enter a valid amount greater than 0.');
    valid = false;
  }

  if (!data.category) {
    setError('category', 'Please select a category.');
    valid = false;
  }

  if (!data.date) {
    setError('date', 'Please pick a date.');
    valid = false;
  }

  return valid;
}

// ─────────────────────────────────────────────────────────────
// EXPENSE SERVICE — mirrors ExpenseService.java
// ─────────────────────────────────────────────────────────────
const ExpenseService = (() => {

  /** addExpense: validates and persists a new expense */
  function addExpense(formData) {
    if (!validateForm(formData)) return false;

    const expense = {
      id:       generateId(),
      name:     formData.name.trim(),
      amount:   parseFloat(parseFloat(formData.amount).toFixed(2)),
      category: formData.category,
      date:     formData.date,
    };

    StorageService.add(expense);
    return true;
  }

  /** deleteExpense: removes by id */
  function deleteExpense(id) {
    return StorageService.remove(id);
  }

  /** getAllExpenses: returns sorted list */
  function getAllExpenses(sortKey = 'date', sortDir = 'desc') {
    const expenses = StorageService.getAll();
    return sortExpenses(expenses, sortKey, sortDir);
  }

  /** getMonthlyExpense: total for the current calendar month */
  function getMonthlyExpense() {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth() + 1; // 1-indexed

    return StorageService.getAll()
      .filter(e => {
        const [ey, em] = e.date.split('-').map(Number);
        return ey === y && em === m;
      })
      .reduce((sum, e) => sum + e.amount, 0);
  }

  /** getCategoryWiseExpense: { category: total } */
  function getCategoryWiseExpense() {
    const result = {};
    StorageService.getAll().forEach(({ category, amount }) => {
      result[category] = (result[category] || 0) + amount;
    });
    return result;
  }

  /** Highest spending category label */
  function getTopCategory() {
    const cats = getCategoryWiseExpense();
    if (!Object.keys(cats).length) return null;
    return Object.entries(cats).sort((a, b) => b[1] - a[1])[0][0];
  }

  /** Sort helper */
  function sortExpenses(expenses, key, dir) {
    return [...expenses].sort((a, b) => {
      let valA = key === 'amount' ? a.amount : a.date;
      let valB = key === 'amount' ? b.amount : b.date;
      if (valA < valB) return dir === 'asc' ? -1 : 1;
      if (valA > valB) return dir === 'asc' ?  1 : -1;
      return 0;
    });
  }

  return { addExpense, deleteExpense, getAllExpenses, getMonthlyExpense, getCategoryWiseExpense, getTopCategory };
})();

// ─────────────────────────────────────────────────────────────
// RENDER — Table
// ─────────────────────────────────────────────────────────────
function renderTable() {
  const tbody    = document.getElementById('expense-tbody');
  const emptyEl  = document.getElementById('empty-state');
  const tableEl  = document.getElementById('expense-table');
  const countEl  = document.getElementById('table-result-count');
  let   expenses = ExpenseService.getAllExpenses(currentSort.key, currentSort.dir);

  // Apply search filter
  if (currentSearch) {
    const q = currentSearch.toLowerCase();
    expenses = expenses.filter(e => e.name.toLowerCase().includes(q));
  }

  // Apply category filter
  if (currentFilter) {
    expenses = expenses.filter(e => e.category === currentFilter);
  }

  tbody.innerHTML = '';

  // Update result count badge
  if (countEl) {
    const total = StorageService.getAll().length;
    if (currentSearch || currentFilter) {
      countEl.textContent = `${expenses.length} of ${total}`;
      countEl.style.display = 'inline-block';
    } else {
      countEl.textContent = total > 0 ? total : '';
      countEl.style.display = total > 0 ? 'inline-block' : 'none';
    }
  }

  if (expenses.length === 0) {
    emptyEl.classList.add('visible');
    tableEl.style.display = 'none';
    return;
  }

  emptyEl.classList.remove('visible');
  tableEl.style.display = '';

  expenses.forEach(expense => {
    const tr = document.createElement('tr');
    tr.setAttribute('data-id', expense.id);
    tr.innerHTML = `
      <td>${escapeHtml(expense.name)}</td>
      <td class="amount-cell">${formatCurrency(expense.amount)}</td>
      <td>
        <span class="category-badge">
          ${CATEGORY_EMOJI[expense.category] || ''} ${escapeHtml(expense.category)}
        </span>
      </td>
      <td>${formatDate(expense.date)}</td>
      <td>
        <button
          class="btn btn-delete"
          data-id="${expense.id}"
          aria-label="Delete expense ${escapeHtml(expense.name)}"
          title="Delete"
        >
          <svg xmlns="http://www.w3.org/2000/svg" width="13" height="13" viewBox="0 0 24 24"
            fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
            <polyline points="3 6 5 6 21 6"/>
            <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/>
            <path d="M10 11v6M14 11v6"/>
            <path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/>
          </svg>
          Delete
        </button>
      </td>
    `;
    tbody.appendChild(tr);
  });
}

// ─────────────────────────────────────────────────────────────
// RENDER — Summary
// ─────────────────────────────────────────────────────────────
function renderSummary() {
  const all   = StorageService.getAll();
  const total = all.reduce((s, e) => s + e.amount, 0);
  const month = ExpenseService.getMonthlyExpense();
  const top   = ExpenseService.getTopCategory();

  document.getElementById('total-expenses').textContent = formatCurrency(total);
  document.getElementById('month-expenses').textContent = formatCurrency(month);
  document.getElementById('top-category').textContent   =
    top ? `${CATEGORY_EMOJI[top] || ''} ${top}` : '—';
}

// ─────────────────────────────────────────────────────────────
// RENDER ALL — table + summary + chart + new modules
// ─────────────────────────────────────────────────────────────
function renderAll() {
  renderTable();
  renderSummary();
  ChartManager.update(StorageService.getAll());
  if (typeof BudgetManager   !== 'undefined') BudgetManager.render();
  if (typeof InsightsManager !== 'undefined') InsightsManager.render();
  if (typeof BadgeManager    !== 'undefined') BadgeManager.check();
}

// ─────────────────────────────────────────────────────────────
// ESCAPE HTML
// ─────────────────────────────────────────────────────────────
function escapeHtml(str) {
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

// ─────────────────────────────────────────────────────────────
// FORM SUBMIT
// ─────────────────────────────────────────────────────────────
document.getElementById('expense-form').addEventListener('submit', function (e) {
  e.preventDefault();
  clearErrors();

  const formData = {
    name:     document.getElementById('expense-name').value,
    amount:   document.getElementById('expense-amount').value,
    category: document.getElementById('expense-category').value,
    date:     document.getElementById('expense-date').value,
  };

  const added = ExpenseService.addExpense(formData);

  if (added) {
    this.reset();
    renderAll();
    showToast('✅ Expense added successfully!', 'success');
  }
});

// ─────────────────────────────────────────────────────────────
// CLEAR FORM
// ─────────────────────────────────────────────────────────────
document.getElementById('btn-clear-form').addEventListener('click', () => {
  document.getElementById('expense-form').reset();
  clearErrors();
});

// ─────────────────────────────────────────────────────────────
// DELETE (event delegation on tbody)
// ─────────────────────────────────────────────────────────────
document.getElementById('expense-tbody').addEventListener('click', (e) => {
  const btn = e.target.closest('.btn-delete');
  if (!btn) return;

  const id = btn.getAttribute('data-id');
  if (!id) return;

  ExpenseService.deleteExpense(id);
  renderAll();
  showToast('🗑️ Expense deleted.', 'error');
});

// ─────────────────────────────────────────────────────────────
// SORT — dropdown
// ─────────────────────────────────────────────────────────────
document.getElementById('sort-select').addEventListener('change', (e) => {
  const [key, dir] = e.target.value.split('-');
  currentSort = { key, dir };
  renderTable();
  updateSortButtons();
});

// ─────────────────────────────────────────────────────────────
// SORT — column header buttons
// ─────────────────────────────────────────────────────────────
document.querySelectorAll('.sort-btn').forEach(btn => {
  btn.addEventListener('click', () => {
    const key = btn.getAttribute('data-sort');
    if (currentSort.key === key) {
      currentSort.dir = currentSort.dir === 'asc' ? 'desc' : 'asc';
    } else {
      currentSort = { key, dir: 'desc' };
    }
    syncDropdownSort();
    renderTable();
    updateSortButtons();
  });
});

function updateSortButtons() {
  document.querySelectorAll('.sort-btn').forEach(btn => {
    btn.classList.remove('asc', 'desc');
    if (btn.getAttribute('data-sort') === currentSort.key) {
      btn.classList.add(currentSort.dir);
    }
  });
}

function syncDropdownSort() {
  const select = document.getElementById('sort-select');
  const value  = `${currentSort.key}-${currentSort.dir}`;
  if (select) select.value = value;
}

// ─────────────────────────────────────────────────────────────
// CLEAR VALIDATION ON INPUT
// ─────────────────────────────────────────────────────────────
['expense-name', 'expense-amount', 'expense-category', 'expense-date'].forEach(id => {
  const el = document.getElementById(id);
  if (!el) return;
  el.addEventListener('input', () => {
    const field = id.replace('expense-', '');
    document.getElementById(`error-${field}`).textContent = '';
    el.classList.remove('has-error');
  });
});

// ─────────────────────────────────────────────────────────────
// FOOTER YEAR
// ─────────────────────────────────────────────────────────────
document.getElementById('footer-year').textContent = new Date().getFullYear();

// ─────────────────────────────────────────────────────────────
// SET DEFAULT DATE to today
// ─────────────────────────────────────────────────────────────
(function setDefaultDate() {
  const today = new Date().toISOString().split('T')[0];
  document.getElementById('expense-date').value = today;
})();

// ─────────────────────────────────────────────────────────────
// SEARCH — live filter by expense name
// ─────────────────────────────────────────────────────────────
(function initSearch() {
  const input = document.getElementById('search-input');
  if (!input) return;
  input.addEventListener('input', () => {
    clearTimeout(searchDebounce);
    searchDebounce = setTimeout(() => {
      currentSearch = input.value.trim();
      renderTable();
    }, 200);
  });
})();

// ─────────────────────────────────────────────────────────────
// CATEGORY FILTER
// ─────────────────────────────────────────────────────────────
(function initCategoryFilter() {
  const sel = document.getElementById('filter-category');
  if (!sel) return;
  sel.addEventListener('change', () => {
    currentFilter = sel.value;
    renderTable();
  });
})();

// ─────────────────────────────────────────────────────────────
// INIT on DOMContentLoaded
// ─────────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
  renderAll();
  if (typeof GoalManager    !== 'undefined') GoalManager.init();
  if (typeof ExportManager  !== 'undefined') ExportManager.init();
  if (typeof BadgeManager   !== 'undefined') BadgeManager.render();
  initConnectionBanner();
});

// Also run immediately if already loaded
if (document.readyState !== 'loading') {
  renderAll();
  if (typeof GoalManager    !== 'undefined') GoalManager.init();
  if (typeof ExportManager  !== 'undefined') ExportManager.init();
  if (typeof BadgeManager   !== 'undefined') BadgeManager.render();
}

// ─────────────────────────────────────────────────────────────
// CONNECTION BANNER — Spring Boot backend status indicator
// ─────────────────────────────────────────────────────────────
function initConnectionBanner() {
  if (typeof ApiService === 'undefined') return;

  const banner    = document.getElementById('connection-banner');
  const iconEl    = document.getElementById('connection-icon');
  const textEl    = document.getElementById('connection-text');
  const serverBtn = document.getElementById('btn-change-server');

  if (!banner) return;

  // Update banner when connection status changes
  ApiService.onStatusChange(online => {
    banner.className = `connection-banner connection-banner--${online ? 'online' : 'offline'}`;
    iconEl.textContent  = online ? '🟢' : '🟡';
    textEl.textContent  = online
      ? `Connected to backend — ${ApiService.getBaseUrl()}`
      : `Offline mode — LocalStorage only (server: ${ApiService.getBaseUrl()})`;

    // Refresh data from API when connection restores
    if (online) {
      BackendStorage.loadAll().then(() => renderAll()).catch(() => {});
    }
  });

  // Initial health check
  ApiService.checkHealth().then(online => {
    if (online) {
      // Load data from backend on startup
      BackendStorage.loadAll().then(() => renderAll()).catch(() => {});
    }
  });

  // Server URL change button
  serverBtn && serverBtn.addEventListener('click', () => {
    const current = ApiService.getBaseUrl();
    const newUrl = prompt('Enter Spring Boot server URL:', current);
    if (newUrl && newUrl.trim()) {
      ApiService.setServerUrl(newUrl.trim());
      showToast('🔄 Server URL updated. Reconnecting…', 'success');
      ApiService.checkHealth();
    }
  });

  // Poll server health every 30 seconds
  setInterval(() => ApiService.checkHealth(), 30_000);
}

// ─────────────────────────────────────────────────────────────
// OVERRIDE form submit to use BackendStorage when available
// ─────────────────────────────────────────────────────────────
(function patchFormSubmit() {
  const form = document.getElementById('expense-form');
  if (!form) return;

  // Replace the original submit handler
  form.addEventListener('submit', async function patchedSubmit(e) {
    if (typeof BackendStorage === 'undefined' || typeof ApiService === 'undefined') return;
    e.preventDefault();
    e.stopImmediatePropagation();
    clearErrors();

    const formData = {
      name:     document.getElementById('expense-name').value,
      amount:   document.getElementById('expense-amount').value,
      category: document.getElementById('expense-category').value,
      date:     document.getElementById('expense-date').value,
    };

    // Basic client-side validation (mirrors existing validateForm)
    let valid = true;
    if (!formData.name.trim()) { setError('name', 'Expense name is required.'); valid = false; }
    if (!formData.amount || parseFloat(formData.amount) <= 0) { setError('amount', 'Enter a valid amount.'); valid = false; }
    if (!formData.category) { setError('category', 'Please select a category.'); valid = false; }
    if (!formData.date) { setError('date', 'Please pick a date.'); valid = false; }
    if (!valid) return;

    try {
      await BackendStorage.addExpense(formData);
      form.reset();
      document.getElementById('expense-date').value = new Date().toISOString().split('T')[0];
      renderAll();
      const mode = ApiService.isOnline() ? '(saved to server)' : '(saved locally)';
      showToast(`✅ Expense added ${mode}`, 'success');
    } catch (err) {
      showToast('❌ Failed to add expense: ' + err.message, 'error');
    }
  }, true); // capture phase: runs before original handler
})();
