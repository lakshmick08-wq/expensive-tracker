/**
 * chart.js — Chart.js Pie Chart Manager
 *
 * Manages the category-wise expense pie chart using Chart.js.
 * Mirrors getCategoryWiseExpense() in ExpenseService.java.
 *
 * Functions:
 *   ChartManager.init()           → initialises the chart on first render
 *   ChartManager.update(expenses) → rebuilds chart data from current expenses
 *   ChartManager.destroy()        → tears down the chart instance
 */

const ChartManager = (() => {
  /** @type {Chart|null} */
  let chartInstance = null;

  const CANVAS_ID = 'expense-chart';
  const EMPTY_ID  = 'chart-empty';

  /** Category color palette (matches light theme) */
  const CATEGORY_COLORS = {
    Food:       '#4f8dfd',
    Travel:     '#f59e0b',
    Shopping:   '#a78bfa',
    Bills:      '#ef4444',
    Health:     '#22c55e',
    Education:  '#06b6d4',
    Others:     '#9ca3af',
  };

  /**
   * Aggregates expenses into category totals.
   * @param {Array} expenses
   * @returns {{ labels: string[], data: number[], colors: string[] }}
   */
  function buildChartData(expenses) {
    const totals = {};

    expenses.forEach(({ category, amount }) => {
      totals[category] = (totals[category] || 0) + parseFloat(amount);
    });

    const labels = Object.keys(totals);
    const data   = labels.map(l => parseFloat(totals[l].toFixed(2)));
    const colors = labels.map(l => CATEGORY_COLORS[l] || '#9ca3af');

    return { labels, data, colors };
  }

  /**
   * Initialises or reinitialises the Chart.js pie chart.
   * @param {Array} expenses
   */
  function init(expenses) {
    const canvas  = document.getElementById(CANVAS_ID);
    const emptyEl = document.getElementById(EMPTY_ID);
    if (!canvas) return;

    if (expenses.length === 0) {
      emptyEl && emptyEl.classList.remove('hidden');
      canvas.style.display = 'none';
      return;
    }

    emptyEl && emptyEl.classList.add('hidden');
    canvas.style.display = '';

    const { labels, data, colors } = buildChartData(expenses);

    if (chartInstance) {
      chartInstance.destroy();
    }

    chartInstance = new Chart(canvas, {
      type: 'pie',
      data: {
        labels,
        datasets: [{
          data,
          backgroundColor: colors,
          borderColor:      '#ffffff',
          borderWidth:      2,
          hoverOffset:      8,
        }],
      },
      options: {
        responsive: true,
        maintainAspectRatio: true,
        animation: { duration: 400, easing: 'easeInOutQuart' },
        plugins: {
          legend: {
            position: 'right',
            labels: {
              font:      { family: 'Poppins', size: 12 },
              color:     '#333333',
              padding:   14,
              boxWidth:  14,
              boxHeight: 14,
              usePointStyle: true,
            },
          },
          tooltip: {
            callbacks: {
              label(ctx) {
                const total = ctx.dataset.data.reduce((a, b) => a + b, 0);
                const pct   = ((ctx.parsed / total) * 100).toFixed(1);
                return ` ₹${ctx.parsed.toFixed(2)} (${pct}%)`;
              },
            },
            bodyFont:  { family: 'Poppins' },
            titleFont: { family: 'Poppins', weight: '600' },
          },
        },
      },
    });
  }

  /**
   * Rebuilds the chart from fresh expense data.
   * @param {Array} expenses
   */
  function update(expenses) {
    init(expenses);
  }

  /**
   * Destroys the current chart instance.
   */
  function destroy() {
    if (chartInstance) {
      chartInstance.destroy();
      chartInstance = null;
    }
  }

  return { init, update, destroy };
})();
