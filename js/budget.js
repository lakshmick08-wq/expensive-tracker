/**
 * budget.js — Budget Planner Module
 *
 * Allows users to set a monthly budget for each expense category.
 * Displays a table: Category | Budget | Spent | Remaining + progress bar.
 * Persists data in localStorage under 'expense_tracker_budgets'.
 */

const BudgetManager = (() => {
  const STORAGE_KEY = 'expense_tracker_budgets';

  const CATEGORIES = ['Food', 'Travel', 'Shopping', 'Bills', 'Health', 'Education', 'Others'];

  const CATEGORY_EMOJI = {
    Food: '🍔', Travel: '✈️', Shopping: '🛍️',
    Bills: '💡', Health: '🏥', Education: '📚', Others: '📦',
  };

  // ── Storage helpers ──────────────────────────────────────────
  function getBudgets() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : {};
    } catch {
      return {};
    }
  }

  function saveBudgets(budgets) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(budgets));
    } catch (e) {
      console.error('[BudgetManager] Save failed:', e);
    }
  }

  // ── Compute current-month category spending ──────────────────
  function getMonthlySpending() {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth() + 1;
    const spending = {};
    CATEGORIES.forEach(c => (spending[c] = 0));

    StorageService.getAll()
      .filter(e => {
        const [ey, em] = e.date.split('-').map(Number);
        return ey === y && em === m;
      })
      .forEach(({ category, amount }) => {
        if (spending[category] !== undefined) spending[category] += amount;
      });

    return spending;
  }

  // ── Progress bar color ───────────────────────────────────────
  function progressColor(pct) {
    if (pct >= 100) return '#ef4444';   // red — over budget
    if (pct >= 85)  return '#f59e0b';   // amber — warning
    return '#22c55e';                   // green — healthy
  }

  // ── Render ───────────────────────────────────────────────────
  function render() {
    const container = document.getElementById('budget-table-body');
    if (!container) return;

    const budgets  = getBudgets();
    const spending = getMonthlySpending();

    container.innerHTML = '';

    CATEGORIES.forEach(cat => {
      const budget    = parseFloat(budgets[cat] || 0);
      const spent     = parseFloat((spending[cat] || 0).toFixed(2));
      const remaining = budget > 0 ? budget - spent : null;
      const pct       = budget > 0 ? Math.min((spent / budget) * 100, 100) : 0;
      const color     = progressColor(pct);

      const row = document.createElement('tr');
      row.className = 'budget-row';
      row.innerHTML = `
        <td class="budget-cat">
          <span class="cat-emoji">${CATEGORY_EMOJI[cat]}</span>
          ${cat}
        </td>
        <td class="budget-set">
          <div class="budget-input-wrap">
            <span class="rupee-prefix">₹</span>
            <input
              type="number"
              class="budget-input"
              data-category="${cat}"
              value="${budget > 0 ? budget : ''}"
              placeholder="Set budget"
              min="0"
              step="100"
              aria-label="Budget for ${cat}"
            />
          </div>
        </td>
        <td class="budget-spent">₹${spent.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</td>
        <td class="budget-remaining ${remaining !== null && remaining < 0 ? 'over-budget' : ''}">
          ${remaining === null
            ? '<span class="text-muted">—</span>'
            : (remaining < 0
                ? `<span class="over-text">-₹${Math.abs(remaining).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>`
                : `₹${remaining.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`
              )
          }
        </td>
        <td class="budget-bar-cell">
          <div class="budget-bar-wrap">
            <div class="budget-bar-track">
              <div
                class="budget-bar-fill"
                style="width:${pct.toFixed(1)}%; background:${color};"
                title="${pct.toFixed(1)}% used"
              ></div>
            </div>
            <span class="budget-pct" style="color:${color}">${budget > 0 ? pct.toFixed(0) + '%' : '—'}</span>
          </div>
        </td>
      `;
      container.appendChild(row);
    });

    // Wire up budget inputs (save on blur / Enter)
    container.querySelectorAll('.budget-input').forEach(input => {
      const save = () => {
        const cat = input.dataset.category;
        const val = parseFloat(input.value);
        const budgets = getBudgets();
        if (!isNaN(val) && val >= 0) {
          budgets[cat] = parseFloat(val.toFixed(2));
        } else {
          delete budgets[cat];
        }
        saveBudgets(budgets);
        render(); // re-render to update progress
        // Also trigger insights refresh
        if (typeof InsightsManager !== 'undefined') InsightsManager.render();
      };

      input.addEventListener('blur', save);
      input.addEventListener('keydown', e => { if (e.key === 'Enter') { e.preventDefault(); save(); } });
    });
  }

  return { render, getBudgets, getMonthlySpending };
})();
