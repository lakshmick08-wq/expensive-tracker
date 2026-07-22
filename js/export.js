/**
 * export.js — Export Reports Module
 *
 * Provides:
 *   - CSV export: RFC-4180 compliant download
 *   - PDF export: browser print dialog with print-optimised layout
 *
 * Filenames: Expense_Report_<Month>_<Year>.csv / .pdf
 */

const ExportManager = (() => {

  const MONTHS = [
    'January','February','March','April','May','June',
    'July','August','September','October','November','December',
  ];

  // ── Helpers ──────────────────────────────────────────────────
  function getFilename(ext) {
    const now = new Date();
    return `Expense_Report_${MONTHS[now.getMonth()]}_${now.getFullYear()}.${ext}`;
  }

  function formatDate(isoDate) {
    const [y, m, d] = isoDate.split('-');
    return `${d} ${MONTHS[parseInt(m, 10) - 1].slice(0, 3)} ${y}`;
  }

  function formatCurrencyPlain(n) {
    return parseFloat(n).toFixed(2);
  }

  // ── CSV Export ───────────────────────────────────────────────
  function exportCSV() {
    const expenses = StorageService.getAll();
    if (expenses.length === 0) {
      showToast('No expenses to export.', 'error');
      return;
    }

    // Header row
    const rows = [['Expense Name', 'Amount (INR)', 'Category', 'Date']];

    // Sort by date descending for report
    const sorted = [...expenses].sort((a, b) => b.date.localeCompare(a.date));
    sorted.forEach(e => {
      rows.push([
        csvEscape(e.name),
        formatCurrencyPlain(e.amount),
        csvEscape(e.category),
        formatDate(e.date),
      ]);
    });

    // Summary rows
    const total = sorted.reduce((s, e) => s + e.amount, 0);
    rows.push([]); // blank line
    rows.push(['TOTAL', formatCurrencyPlain(total), '', '']);

    // Category subtotals
    const catTotals = {};
    sorted.forEach(e => { catTotals[e.category] = (catTotals[e.category] || 0) + e.amount; });
    rows.push([]);
    rows.push(['Category Breakdown', '', '', '']);
    Object.entries(catTotals)
      .sort((a, b) => b[1] - a[1])
      .forEach(([cat, amt]) => {
        rows.push([cat, formatCurrencyPlain(amt), '', '']);
      });

    const csv = rows.map(r => r.join(',')).join('\r\n');
    const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8;' }); // BOM for Excel
    const url  = URL.createObjectURL(blob);
    const a    = document.createElement('a');
    a.href     = url;
    a.download = getFilename('csv');
    a.style.display = 'none';
    document.body.appendChild(a);
    a.click();
    setTimeout(() => { URL.revokeObjectURL(url); a.remove(); }, 1000);
    showToast('📥 CSV exported successfully!', 'success');
  }

  function csvEscape(val) {
    const str = String(val);
    if (str.includes(',') || str.includes('"') || str.includes('\n')) {
      return '"' + str.replace(/"/g, '""') + '"';
    }
    return str;
  }

  // ── PDF Export (browser print) ───────────────────────────────
  function exportPDF() {
    const expenses = StorageService.getAll();
    if (expenses.length === 0) {
      showToast('No expenses to export.', 'error');
      return;
    }

    const now      = new Date();
    const monthStr = `${MONTHS[now.getMonth()]} ${now.getFullYear()}`;
    const sorted   = [...expenses].sort((a, b) => b.date.localeCompare(a.date));
    const total    = sorted.reduce((s, e) => s + e.amount, 0);

    // Category breakdown
    const catTotals = {};
    sorted.forEach(e => { catTotals[e.category] = (catTotals[e.category] || 0) + e.amount; });
    const catRows = Object.entries(catTotals)
      .sort((a, b) => b[1] - a[1])
      .map(([cat, amt]) => `
        <tr>
          <td>${cat}</td>
          <td>₹${amt.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</td>
          <td>${((amt / total) * 100).toFixed(1)}%</td>
        </tr>`)
      .join('');

    const expRows = sorted.map(e => `
      <tr>
        <td>${escapeHtml(e.name)}</td>
        <td>₹${e.amount.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</td>
        <td>${e.category}</td>
        <td>${formatDate(e.date)}</td>
      </tr>`).join('');

    const printHtml = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8"/>
  <title>Expense_Report_${MONTHS[now.getMonth()]}_${now.getFullYear()}</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body { font-family: 'Segoe UI', Arial, sans-serif; font-size: 12px; color: #333; padding: 30px; }
    h1 { font-size: 20px; font-weight: 700; color: #4f8dfd; margin-bottom: 4px; }
    .subtitle { font-size: 11px; color: #6b7280; margin-bottom: 24px; }
    h2 { font-size: 13px; font-weight: 600; color: #333; margin: 20px 0 8px; border-bottom: 1px solid #dcdcdc; padding-bottom: 4px; }
    table { width: 100%; border-collapse: collapse; margin-bottom: 16px; }
    th { background: #f5f7fa; padding: 8px 10px; text-align: left; font-size: 10px; text-transform: uppercase; letter-spacing: 0.5px; color: #6b7280; border-bottom: 1px solid #dcdcdc; }
    td { padding: 7px 10px; border-bottom: 1px solid #f0f2f5; }
    tr:last-child td { border-bottom: none; }
    .total-row td { font-weight: 700; background: #f0f6ff; color: #333; }
    .summary-box { display: flex; gap: 16px; margin-bottom: 20px; }
    .summary-item { background: #f5f7fa; border: 1px solid #dcdcdc; border-radius: 8px; padding: 12px 16px; flex: 1; }
    .summary-item .label { font-size: 10px; color: #6b7280; text-transform: uppercase; }
    .summary-item .value { font-size: 16px; font-weight: 700; color: #333; margin-top: 2px; }
    @media print {
      body { padding: 15px; }
      @page { margin: 1cm; size: A4; }
    }
  </style>
</head>
<body>
  <h1>💳 Expense Report</h1>
  <p class="subtitle">Generated on ${now.toLocaleDateString('en-IN', { day: '2-digit', month: 'long', year: 'numeric' })} · ${monthStr}</p>

  <div class="summary-box">
    <div class="summary-item">
      <div class="label">Total Expenses</div>
      <div class="value">₹${total.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>
    </div>
    <div class="summary-item">
      <div class="label">No. of Transactions</div>
      <div class="value">${sorted.length}</div>
    </div>
    <div class="summary-item">
      <div class="label">Categories Used</div>
      <div class="value">${Object.keys(catTotals).length}</div>
    </div>
  </div>

  <h2>Category Breakdown</h2>
  <table>
    <thead><tr><th>Category</th><th>Amount</th><th>Share</th></tr></thead>
    <tbody>${catRows}</tbody>
    <tfoot><tr class="total-row"><td>Total</td><td>₹${total.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</td><td>100%</td></tr></tfoot>
  </table>

  <h2>All Expenses</h2>
  <table>
    <thead><tr><th>Expense Name</th><th>Amount</th><th>Category</th><th>Date</th></tr></thead>
    <tbody>${expRows}</tbody>
  </table>
</body>
</html>`;

    const win = window.open('', '_blank', 'width=800,height=900');
    if (!win) {
      showToast('Popup blocked. Please allow popups and try again.', 'error');
      return;
    }
    win.document.write(printHtml);
    win.document.close();
    win.focus();
    setTimeout(() => { win.print(); }, 500);
    showToast('🖨️ PDF print dialog opened!', 'success');
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  // ── Init button listeners ────────────────────────────────────
  function init() {
    const csvBtn = document.getElementById('btn-export-csv');
    const pdfBtn = document.getElementById('btn-export-pdf');
    if (csvBtn) csvBtn.addEventListener('click', exportCSV);
    if (pdfBtn) pdfBtn.addEventListener('click', exportPDF);
  }

  return { init };
})();
