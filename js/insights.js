/**
 * insights.js — Expense Insights Module
 *
 * Generates rule-based financial recommendations by analyzing:
 *   - Category % of total monthly spend
 *   - Month-over-month category comparison
 *   - Budget utilization (if BudgetManager is available)
 *   - Zero-spend categories (under control)
 *   - Potential savings suggestions
 *
 * Each insight is rendered as a small card with an icon and message.
 */

const InsightsManager = (() => {
  const CATEGORIES = ['Food', 'Travel', 'Shopping', 'Bills', 'Health', 'Education', 'Others'];

  const CATEGORY_EMOJI = {
    Food: '🍔', Travel: '✈️', Shopping: '🛍️',
    Bills: '💡', Health: '🏥', Education: '📚', Others: '📦',
  };

  // ── Get spending for a given year/month ──────────────────────
  function getSpendingForMonth(year, month) {
    const spending = {};
    CATEGORIES.forEach(c => (spending[c] = 0));
    StorageService.getAll()
      .filter(e => {
        const [ey, em] = e.date.split('-').map(Number);
        return ey === year && em === month;
      })
      .forEach(({ category, amount }) => {
        if (spending[category] !== undefined) spending[category] += amount;
      });
    return spending;
  }

  // ── Format currency inline ───────────────────────────────────
  function fmt(n) {
    return '₹' + parseFloat(n).toLocaleString('en-IN', { minimumFractionDigits: 0, maximumFractionDigits: 0 });
  }

  // ── Build insight list ───────────────────────────────────────
  function buildInsights() {
    const insights = [];
    const now      = new Date();
    const curY     = now.getFullYear();
    const curM     = now.getMonth() + 1;
    const prevM    = curM === 1 ? 12 : curM - 1;
    const prevY    = curM === 1 ? curY - 1 : curY;

    const current  = getSpendingForMonth(curY, curM);
    const previous = getSpendingForMonth(prevY, prevM);
    const total    = Object.values(current).reduce((s, v) => s + v, 0);

    if (total === 0) {
      insights.push({
        icon: 'ℹ️',
        type: 'info',
        text: 'No expenses recorded this month yet. Start adding expenses to see insights.',
      });
      return insights;
    }

    // ── Rule 1: Category % of total ──────────────────────────
    CATEGORIES.forEach(cat => {
      const amt = current[cat];
      if (amt <= 0) return;
      const pct = (amt / total) * 100;
      if (pct >= 40) {
        insights.push({
          icon: '⚠️',
          type: 'warning',
          text: `${CATEGORY_EMOJI[cat]} ${cat} expenses consumed ${pct.toFixed(0)}% of your total spending this month (${fmt(amt)}).`,
        });
      } else if (pct >= 25) {
        insights.push({
          icon: '📊',
          type: 'info',
          text: `${CATEGORY_EMOJI[cat]} ${cat} accounts for ${pct.toFixed(0)}% of your monthly expenses (${fmt(amt)}).`,
        });
      }
    });

    // ── Rule 2: Month-over-month changes ─────────────────────
    const prevTotal = Object.values(previous).reduce((s, v) => s + v, 0);
    CATEGORIES.forEach(cat => {
      const cur  = current[cat];
      const prev = previous[cat];
      if (prev === 0 || cur === 0) return;
      const change = ((cur - prev) / prev) * 100;
      if (change >= 30) {
        insights.push({
          icon: '📈',
          type: 'warning',
          text: `${CATEGORY_EMOJI[cat]} ${cat} expenses increased by ${change.toFixed(0)}% compared to last month (${fmt(prev)} → ${fmt(cur)}).`,
        });
      } else if (change <= -25) {
        insights.push({
          icon: '📉',
          type: 'success',
          text: `${CATEGORY_EMOJI[cat]} ${cat} expenses dropped by ${Math.abs(change).toFixed(0)}% vs. last month. Great progress!`,
        });
      }
    });

    // ── Rule 3: Overall spending vs last month ────────────────
    if (prevTotal > 0 && total > 0) {
      const overallChange = ((total - prevTotal) / prevTotal) * 100;
      if (overallChange >= 20) {
        insights.push({
          icon: '🔺',
          type: 'warning',
          text: `Your total spending this month (${fmt(total)}) is ${overallChange.toFixed(0)}% higher than last month (${fmt(prevTotal)}).`,
        });
      } else if (overallChange <= -15) {
        insights.push({
          icon: '🌿',
          type: 'success',
          text: `You spent ${Math.abs(overallChange).toFixed(0)}% less this month than last month. Keep it up!`,
        });
      }
    }

    // ── Rule 4: Savings suggestions ──────────────────────────
    if (current['Food'] > 0) {
      const foodPct = (current['Food'] / total) * 100;
      if (foodPct > 30) {
        const saving = Math.round(current['Food'] * 0.2);
        insights.push({
          icon: '💡',
          type: 'tip',
          text: `Reducing food delivery by 20% could save you approximately ${fmt(saving)} this month.`,
        });
      }
    }
    if (current['Shopping'] > 0 && (current['Shopping'] / total) * 100 > 25) {
      insights.push({
        icon: '💡',
        type: 'tip',
        text: `Shopping is ${((current['Shopping'] / total) * 100).toFixed(0)}% of your spend. Consider a 48-hour wishlist rule before purchases.`,
      });
    }

    // ── Rule 5: Under control categories ─────────────────────
    const controlled = CATEGORIES.filter(c => {
      const prevAmt = previous[c];
      const curAmt  = current[c];
      return prevAmt > 0 && curAmt > 0 && curAmt <= prevAmt;
    });
    if (controlled.length > 0) {
      insights.push({
        icon: '✅',
        type: 'success',
        text: `${controlled.map(c => CATEGORY_EMOJI[c] + ' ' + c).join(', ')} ${controlled.length === 1 ? 'expense is' : 'expenses are'} within last month's levels. Well done!`,
      });
    }

    // ── Rule 6: Budget utilization (if budgets set) ───────────
    if (typeof BudgetManager !== 'undefined') {
      const budgets  = BudgetManager.getBudgets();
      const overCats = [];
      const nearCats = [];
      CATEGORIES.forEach(cat => {
        const b = parseFloat(budgets[cat] || 0);
        if (b <= 0) return;
        const s   = current[cat];
        const pct = (s / b) * 100;
        if (pct >= 100) overCats.push(cat);
        else if (pct >= 85) nearCats.push(cat);
      });
      if (overCats.length > 0) {
        insights.push({
          icon: '🚨',
          type: 'danger',
          text: `You have exceeded your budget in: ${overCats.map(c => CATEGORY_EMOJI[c] + ' ' + c).join(', ')}.`,
        });
      }
      if (nearCats.length > 0) {
        insights.push({
          icon: '⚡',
          type: 'warning',
          text: `You are close to your budget limit in: ${nearCats.map(c => CATEGORY_EMOJI[c] + ' ' + c).join(', ')}.`,
        });
      }
    }

    // ── Rule 7: Zero spend categories ────────────────────────
    const zeroCats = CATEGORIES.filter(c => current[c] === 0 && previous[c] > 0);
    if (zeroCats.length > 0) {
      insights.push({
        icon: '🎉',
        type: 'success',
        text: `No spending in ${zeroCats.map(c => CATEGORY_EMOJI[c] + ' ' + c).join(', ')} this month — ${zeroCats.length === 1 ? 'that category is' : 'those categories are'} under control!`,
      });
    }

    return insights;
  }

  // ── Render ───────────────────────────────────────────────────
  function render() {
    const container = document.getElementById('insights-list');
    if (!container) return;

    const insights = buildInsights();
    container.innerHTML = '';

    insights.forEach(ins => {
      const card = document.createElement('div');
      card.className = `insight-card insight-${ins.type}`;
      card.innerHTML = `
        <span class="insight-icon">${ins.icon}</span>
        <p class="insight-text">${ins.text}</p>
      `;
      container.appendChild(card);
    });
  }

  return { render };
})();
