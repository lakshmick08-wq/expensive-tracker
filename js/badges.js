/**
 * badges.js — Achievement Badges Module
 *
 * Automatically evaluates badge conditions based on user activity.
 * Unlocked badges are persisted in localStorage.
 * Shows a toast when a new badge is unlocked.
 */

const BadgeManager = (() => {
  const STORAGE_KEY = 'expense_tracker_badges';

  // ── Badge definitions ────────────────────────────────────────
  const BADGE_DEFS = [
    {
      id:          'first_expense',
      emoji:       '⭐',
      name:        'First Step',
      description: 'Added your very first expense.',
      condition(expenses) {
        return expenses.length >= 1;
      },
    },
    {
      id:          'budget_master',
      emoji:       '🏅',
      name:        'Budget Master',
      description: 'All categories stayed within budget this month.',
      condition(expenses) {
        if (typeof BudgetManager === 'undefined') return false;
        const budgets  = BudgetManager.getBudgets();
        const spending = BudgetManager.getMonthlySpending();
        const cats     = Object.keys(budgets).filter(c => parseFloat(budgets[c]) > 0);
        if (cats.length === 0) return false;
        return cats.every(c => (spending[c] || 0) <= parseFloat(budgets[c]));
      },
    },
    {
      id:          'saver_10k',
      emoji:       '💰',
      name:        'Super Saver',
      description: 'Total savings across all goals reached ₹10,000.',
      condition() {
        if (typeof GoalManager === 'undefined') return false;
        const goals = GoalManager.getGoals();
        return goals.reduce((s, g) => s + g.saved, 0) >= 10000;
      },
    },
    {
      id:          'streak_5',
      emoji:       '🔥',
      name:        'Expense Streak',
      description: 'Logged expenses on 5 consecutive days.',
      condition(expenses) {
        if (expenses.length < 5) return false;
        // Get unique dates, sorted ascending
        const dates = [...new Set(expenses.map(e => e.date))].sort();
        let streak = 1;
        for (let i = 1; i < dates.length; i++) {
          const prev = new Date(dates[i - 1]);
          const curr = new Date(dates[i]);
          const diff = (curr - prev) / (1000 * 60 * 60 * 24);
          if (diff === 1) {
            streak++;
            if (streak >= 5) return true;
          } else {
            streak = 1;
          }
        }
        return false;
      },
    },
    {
      id:          'no_shopping_7',
      emoji:       '🎯',
      name:        'Shopping Detox',
      description: 'No Shopping expenses in the last 7 days.',
      condition(expenses) {
        const cutoff = new Date();
        cutoff.setDate(cutoff.getDate() - 7);
        const cutoffStr = cutoff.toISOString().split('T')[0];
        return !expenses.some(e => e.category === 'Shopping' && e.date >= cutoffStr);
      },
    },
    {
      id:          'frugal_month',
      emoji:       '🌿',
      name:        'Frugal Month',
      description: 'Total monthly spend under ₹5,000.',
      condition(expenses) {
        const now = new Date();
        const y = now.getFullYear();
        const m = now.getMonth() + 1;
        const total = expenses
          .filter(e => {
            const [ey, em] = e.date.split('-').map(Number);
            return ey === y && em === m;
          })
          .reduce((s, e) => s + e.amount, 0);
        return total > 0 && total < 5000;
      },
    },
    {
      id:          'century_club',
      emoji:       '💯',
      name:        'Century Club',
      description: 'Tracked 100 or more expenses total.',
      condition(expenses) {
        return expenses.length >= 100;
      },
    },
    {
      id:          'diversified',
      emoji:       '🌈',
      name:        'Diversified',
      description: 'Spent across all 7 categories.',
      condition(expenses) {
        const cats = new Set(expenses.map(e => e.category));
        return cats.size >= 7;
      },
    },
  ];

  // ── Storage helpers ──────────────────────────────────────────
  function getUnlocked() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch {
      return [];
    }
  }

  function saveUnlocked(ids) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(ids));
    } catch (e) {
      console.error('[BadgeManager] Save failed:', e);
    }
  }

  // ── Check all badge conditions ───────────────────────────────
  function check() {
    const expenses = StorageService.getAll();
    const unlocked = getUnlocked();
    const newlyUnlocked = [];

    BADGE_DEFS.forEach(def => {
      if (unlocked.includes(def.id)) return; // already unlocked
      try {
        if (def.condition(expenses)) {
          unlocked.push(def.id);
          newlyUnlocked.push(def);
        }
      } catch {
        // silently skip if condition throws
      }
    });

    if (newlyUnlocked.length > 0) {
      saveUnlocked(unlocked);
      newlyUnlocked.forEach(b => {
        showToast(`${b.emoji} Badge unlocked: ${b.name}!`, 'success');
      });
    }

    render();
  }

  // ── Render badge grid ────────────────────────────────────────
  function render() {
    const container = document.getElementById('badges-grid');
    if (!container) return;

    const unlocked = getUnlocked();
    container.innerHTML = '';

    BADGE_DEFS.forEach(def => {
      const isUnlocked = unlocked.includes(def.id);
      const card = document.createElement('div');
      card.className = `badge-card ${isUnlocked ? 'badge-unlocked' : 'badge-locked'}`;
      card.innerHTML = `
        <div class="badge-emoji">${def.emoji}</div>
        <div class="badge-info">
          <span class="badge-name">${def.name}</span>
          <span class="badge-desc">${def.description}</span>
        </div>
        ${isUnlocked ? '<span class="badge-check">✓</span>' : '<span class="badge-lock">🔒</span>'}
      `;
      container.appendChild(card);
    });
  }

  return { check, render };
})();
