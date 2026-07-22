/**
 * goals.js — Savings Goal Tracker Module
 *
 * Users can create savings goals with a name, target amount, and current savings.
 * Shows: Goal Name | Target | Saved | % Complete | Progress bar.
 * Persists in localStorage under 'expense_tracker_goals'.
 */

const GoalManager = (() => {
  const STORAGE_KEY = 'expense_tracker_goals';

  // ── Storage helpers ──────────────────────────────────────────
  function getGoals() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch {
      return [];
    }
  }

  function saveGoals(goals) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(goals));
    } catch (e) {
      console.error('[GoalManager] Save failed:', e);
    }
  }

  function generateId() {
    return 'goal-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 6);
  }

  // ── Render goal cards ────────────────────────────────────────
  function render() {
    const container = document.getElementById('goals-list');
    const emptyEl   = document.getElementById('goals-empty');
    if (!container) return;

    const goals = getGoals();
    container.innerHTML = '';

    if (goals.length === 0) {
      if (emptyEl) emptyEl.style.display = 'flex';
      return;
    }
    if (emptyEl) emptyEl.style.display = 'none';

    goals.forEach(goal => {
      const pct     = goal.target > 0 ? Math.min((goal.saved / goal.target) * 100, 100) : 0;
      const done    = pct >= 100;
      const barColor = done ? '#22c55e' : (pct >= 70 ? '#4f8dfd' : '#a78bfa');

      const card = document.createElement('div');
      card.className = `goal-card ${done ? 'goal-done' : ''}`;
      card.setAttribute('data-id', goal.id);
      card.innerHTML = `
        <div class="goal-header">
          <div class="goal-title-wrap">
            <span class="goal-icon">${done ? '✅' : '🎯'}</span>
            <span class="goal-name">${escapeHtml(goal.name)}</span>
            ${done ? '<span class="goal-badge-done">Achieved!</span>' : ''}
          </div>
          <button class="goal-delete-btn" data-id="${goal.id}" aria-label="Delete goal ${escapeHtml(goal.name)}" title="Delete goal">
            <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24"
              fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
              <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
            </svg>
          </button>
        </div>
        <div class="goal-stats">
          <div class="goal-stat">
            <span class="goal-stat-label">Target</span>
            <span class="goal-stat-value">₹${goal.target.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
          </div>
          <div class="goal-stat">
            <span class="goal-stat-label">Saved</span>
            <span class="goal-stat-value goal-saved-val">₹${goal.saved.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
          </div>
          <div class="goal-stat">
            <span class="goal-stat-label">Remaining</span>
            <span class="goal-stat-value">${done ? '₹0.00' : '₹' + Math.max(0, goal.target - goal.saved).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
          </div>
        </div>
        <div class="goal-progress-wrap">
          <div class="goal-bar-track">
            <div class="goal-bar-fill" style="width:${pct.toFixed(1)}%; background:${barColor};"></div>
          </div>
          <span class="goal-pct" style="color:${barColor}">${pct.toFixed(0)}%</span>
        </div>
        <div class="goal-update-row">
          <label class="goal-update-label">Update savings:</label>
          <div class="goal-update-input-wrap">
            <span class="rupee-prefix">₹</span>
            <input
              type="number"
              class="goal-saved-input"
              data-id="${goal.id}"
              value="${goal.saved}"
              min="0"
              step="100"
              aria-label="Update saved amount for ${escapeHtml(goal.name)}"
            />
          </div>
          <button class="btn btn-goal-update" data-id="${goal.id}">Update</button>
        </div>
      `;
      container.appendChild(card);
    });

    // Wire up delete buttons
    container.querySelectorAll('.goal-delete-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.dataset.id;
        const goals = getGoals().filter(g => g.id !== id);
        saveGoals(goals);
        render();
        if (typeof BadgeManager !== 'undefined') BadgeManager.check();
        showToast('🗑️ Goal removed.', 'error');
      });
    });

    // Wire up update buttons
    container.querySelectorAll('.btn-goal-update').forEach(btn => {
      btn.addEventListener('click', () => {
        const id    = btn.dataset.id;
        const input = container.querySelector(`.goal-saved-input[data-id="${id}"]`);
        const val   = parseFloat(input.value);
        if (isNaN(val) || val < 0) {
          showToast('Please enter a valid savings amount.', 'error');
          return;
        }
        const goals = getGoals();
        const goal  = goals.find(g => g.id === id);
        if (goal) {
          goal.saved = parseFloat(val.toFixed(2));
          saveGoals(goals);
          render();
          if (typeof BadgeManager !== 'undefined') BadgeManager.check();
          showToast('💰 Savings updated!', 'success');
        }
      });
    });
  }

  // ── Add goal from form ───────────────────────────────────────
  function addGoal(name, target, saved) {
    if (!name || !name.trim()) return { ok: false, msg: 'Goal name is required.' };
    if (isNaN(target) || target <= 0) return { ok: false, msg: 'Enter a valid target amount.' };
    if (isNaN(saved)  || saved  <  0) return { ok: false, msg: 'Saved amount cannot be negative.' };

    const goal = {
      id:     generateId(),
      name:   name.trim(),
      target: parseFloat(target.toFixed(2)),
      saved:  parseFloat(saved.toFixed(2)),
    };

    const goals = getGoals();
    goals.push(goal);
    saveGoals(goals);
    return { ok: true };
  }

  // ── Init form events ─────────────────────────────────────────
  function initForm() {
    const form = document.getElementById('goal-form');
    if (!form) return;

    form.addEventListener('submit', e => {
      e.preventDefault();
      const name   = document.getElementById('goal-name').value;
      const target = parseFloat(document.getElementById('goal-target').value);
      const saved  = parseFloat(document.getElementById('goal-saved').value || '0');

      const result = addGoal(name, target, saved);
      if (!result.ok) {
        showToast(result.msg, 'error');
        return;
      }
      form.reset();
      render();
      if (typeof BadgeManager !== 'undefined') BadgeManager.check();
      showToast('🎯 Goal added!', 'success');
    });
  }

  // ── Escape HTML (reuse pattern from script.js) ───────────────
  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  // ── Public init ──────────────────────────────────────────────
  function init() {
    initForm();
    render();
  }

  return { init, render, getGoals };
})();
