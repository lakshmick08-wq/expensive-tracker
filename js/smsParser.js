/**
 * smsParser.js — Smart SMS Transaction Parser
 *
 * Simulates how apps like Walnut/CRED automatically detect expenses from
 * bank SMS messages. Designed to be extensible for future Android SMS,
 * CSV import, or email parsing integrations.
 *
 * Public API (via SMSParser global):
 *   SMSParser.init()           → Wire up UI events
 *   SMSParser.parseSMS(text)   → Parse raw SMS text → transaction object
 */

const SMSParser = (() => {

  // ─────────────────────────────────────────────────────────────
  // MERCHANT → CATEGORY RULES
  // Easy to extend: add merchant keywords and map to categories.
  // ─────────────────────────────────────────────────────────────
  const MERCHANT_CATEGORY_MAP = {
    // Food
    'zomato':        'Food',
    'swiggy':        'Food',
    'dominos':       'Food',
    "domino's":      'Food',
    'pizza hut':     'Food',
    'mcdonalds':     'Food',
    "mcdonald's":    'Food',
    'kfc':           'Food',
    'burger king':   'Food',
    'starbucks':     'Food',
    'subway':        'Food',
    'blinkit':       'Food',
    'instamart':     'Food',
    'dunzo':         'Food',
    'reliance fresh':'Food',
    'bigbasket':     'Food',
    'grofers':       'Food',
    // Travel
    'uber':          'Travel',
    'ola':           'Travel',
    'rapido':        'Travel',
    'redbus':        'Travel',
    'irctc':         'Travel',
    'makemytrip':    'Travel',
    'goibibo':       'Travel',
    'indigo':        'Travel',
    'air india':     'Travel',
    'spicejet':      'Travel',
    'yulu':          'Travel',
    // Shopping
    'amazon':        'Shopping',
    'flipkart':      'Shopping',
    'myntra':        'Shopping',
    'ajio':          'Shopping',
    'meesho':        'Shopping',
    'nykaa':         'Shopping',
    'tata cliq':     'Shopping',
    'snapdeal':      'Shopping',
    'jiomart':       'Shopping',
    // Bills
    'bescom':        'Bills',
    'airtel':        'Bills',
    'jio':           'Bills',
    'vodafone':      'Bills',
    'vi':            'Bills',
    'bsnl':          'Bills',
    'bbmp':          'Bills',
    'bwssb':         'Bills',
    'electricity':   'Bills',
    'gas':           'Bills',
    // Entertainment
    'netflix':       'Entertainment',
    'amazon prime':  'Entertainment',
    'hotstar':       'Entertainment',
    'disney':        'Entertainment',
    'bookmyshow':    'Entertainment',
    'pvr':           'Entertainment',
    'inox':          'Entertainment',
    'spotify':       'Entertainment',
    'youtube':       'Entertainment',
    'zee5':          'Entertainment',
    // Health
    'apollo':        'Health',
    'medplus':       'Health',
    'netmeds':       'Health',
    '1mg':           'Health',
    'pharmeasy':     'Health',
    'practo':        'Health',
    'cult.fit':      'Health',
    'gym':           'Health',
    // Education
    'udemy':         'Education',
    'coursera':      'Education',
    'byjus':         'Education',
    "byju's":        'Education',
    'unacademy':     'Education',
    'vedantu':       'Education',
    'duolingo':      'Education',
  };

  // Category icons for display
  const CATEGORY_ICON = {
    Food:          '🍕',
    Travel:        '🚕',
    Shopping:      '🛒',
    Bills:         '💡',
    Entertainment: '🎬',
    Health:        '🏥',
    Education:     '🎓',
    Others:        '📦',
  };

  // LocalStorage key for recent imports
  const RECENT_KEY = 'sms_recent_imports';
  const MAX_RECENT = 5;

  // ─────────────────────────────────────────────────────────────
  // EXTRACT AMOUNT
  // Handles: INR 350, Rs.1200, Rs 1200, INR350.00
  // ─────────────────────────────────────────────────────────────
  function extractAmount(sms) {
    const patterns = [
      /(?:INR|Rs\.?)\s*([\d,]+(?:\.\d{1,2})?)/i,
      /[\u20B9]([\d,]+(?:\.\d{1,2})?)/,
      /([\d,]+(?:\.\d{1,2})?)\s*(?:INR|Rs\.?)/i,
      /(?:debited\s+by|spent\s+at|txn\s+of)\s+(?:INR|Rs\.?|[\u20B9])?\s*([\d,]+(?:\.\d{1,2})?)/i,
    ];
    for (const p of patterns) {
      const m = sms.match(p);
      if (m) {
        const amt = parseFloat(m[1].replace(/,/g, ''));
        if (!isNaN(amt) && amt > 0) return amt;
      }
    }
    return null;
  }

  // ─────────────────────────────────────────────────────────────
  // EXTRACT DATE — returns ISO YYYY-MM-DD
  // Handles: 22-Jul-2026, 22/07/2026, 22-07-2026
  // ─────────────────────────────────────────────────────────────
  function extractDate(sms) {
    const monthMap = {
      jan:'01',feb:'02',mar:'03',apr:'04',may:'05',jun:'06',
      jul:'07',aug:'08',sep:'09',oct:'10',nov:'11',dec:'12',
    };
    // 22-Jul-2026 or 22-Jul-26
    const m1 = sms.match(/(\d{1,2})[-\/\s]([A-Za-z]{3})[-\/\s](\d{2,4})/);
    if (m1) {
      const day   = m1[1].padStart(2,'0');
      const month = monthMap[m1[2].toLowerCase()];
      const year  = m1[3].length === 2 ? '20' + m1[3] : m1[3];
      if (month) return `${year}-${month}-${day}`;
    }
    // 22/07/2026 or 22-07-2026
    const m2 = sms.match(/(\d{2})[-\/](\d{2})[-\/](\d{4})/);
    if (m2) return `${m2[3]}-${m2[2]}-${m2[1]}`;
    // Fallback: today
    return new Date().toISOString().split('T')[0];
  }

  // ─────────────────────────────────────────────────────────────
  // DETECT MERCHANT
  // 1. Check known merchant list (most reliable)
  // 2. Regex extraction as fallback
  // ─────────────────────────────────────────────────────────────
  function detectMerchant(sms) {
    const lower = sms.toLowerCase();
    for (const merchant of Object.keys(MERCHANT_CATEGORY_MAP)) {
      if (lower.includes(merchant)) {
        return merchant.split(' ')
          .map(w => w.charAt(0).toUpperCase() + w.slice(1)).join(' ');
      }
    }
    // Regex fallback: "at MERCHANT UPI/POS" pattern
    const patterns = [
      /(?:at|to|@)\s+([A-Z][A-Z0-9\s&'\-\.]{1,25})(?:\s+UPI|\s+POS|\.|,|$)/i,
      /(?:spent\s+at|debited\s+at|paid\s+to)\s+([A-Z][A-Z0-9\s&'\-\.]{1,25})(?:\s+UPI|\.|,|$)/i,
    ];
    const skip = ['UPI','NEFT','IMPS','RTGS','POS','ATM','VPA'];
    for (const p of patterns) {
      const m = sms.match(p);
      if (m) {
        const raw = m[1].trim().toUpperCase();
        if (!skip.includes(raw)) return raw;
      }
    }
    return 'Unknown Merchant';
  }

  // ─────────────────────────────────────────────────────────────
  // DETECT CATEGORY from merchant name
  // ─────────────────────────────────────────────────────────────
  function detectCategory(merchant) {
    const lower = merchant.toLowerCase();
    for (const [key, cat] of Object.entries(MERCHANT_CATEGORY_MAP)) {
      if (lower.includes(key)) return cat;
    }
    return 'Others';
  }

  // ─────────────────────────────────────────────────────────────
  // DETECT TRANSACTION TYPE
  // ─────────────────────────────────────────────────────────────
  function detectTransactionType(sms) {
    if (/credited|credit|received|deposited/i.test(sms)) return 'Credit';
    return 'Debit';
  }

  // ─────────────────────────────────────────────────────────────
  // DETECT BANK NAME
  // ─────────────────────────────────────────────────────────────
  function detectBank(sms) {
    const banks = {
      'HDFC':   /hdfc/i,
      'ICICI':  /icici/i,
      'SBI':    /sbi|state bank/i,
      'Axis':   /axis bank/i,
      'Kotak':  /kotak/i,
      'Yes':    /yes bank/i,
      'IDFC':   /idfc/i,
      'PNB':    /punjab national|pnb/i,
      'Canara': /canara/i,
    };
    for (const [name, regex] of Object.entries(banks)) {
      if (regex.test(sms)) return name;
    }
    return null;
  }

  // ─────────────────────────────────────────────────────────────
  // MAIN PARSE — returns transaction object or null
  // ─────────────────────────────────────────────────────────────
  function parseSMS(text) {
    if (!text || text.trim().length < 10) return null;
    const amount = extractAmount(text);
    if (!amount) return null;
    const merchant = detectMerchant(text);
    const category = detectCategory(merchant);
    const date     = extractDate(text);
    const type     = detectTransactionType(text);
    const bank     = detectBank(text);
    return { amount, merchant, category, date, type, bank };
  }

  // ─────────────────────────────────────────────────────────────
  // DUPLICATE CHECK — amount + merchant (normalised) + date
  // ─────────────────────────────────────────────────────────────
  function duplicateCheck(transaction) {
    const all = StorageService.getAll();
    const mLower = transaction.merchant.toLowerCase();
    return all.some(e =>
      e.date === transaction.date &&
      Math.abs(e.amount - transaction.amount) < 0.01 &&
      e.name.toLowerCase() === mLower
    );
  }

  // ─────────────────────────────────────────────────────────────
  // ADD TRANSACTION — persists and refreshes the dashboard
  // ─────────────────────────────────────────────────────────────
  function addTransaction(transaction) {
    const expense = {
      id:       'sms-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2,5),
      name:     transaction.merchant,
      amount:   parseFloat(transaction.amount.toFixed(2)),
      category: transaction.category,
      date:     transaction.date,
    };
    StorageService.add(expense);
    saveRecentImport(transaction);
    if (typeof renderAll === 'function') renderAll();
    return expense;
  }

  // ─────────────────────────────────────────────────────────────
  // RECENT IMPORTS
  // ─────────────────────────────────────────────────────────────
  function saveRecentImport(t) {
    let list = getRecentImports();
    list.unshift({ merchant: t.merchant, amount: t.amount, category: t.category, date: t.date, ts: Date.now() });
    list = list.slice(0, MAX_RECENT);
    localStorage.setItem(RECENT_KEY, JSON.stringify(list));
  }

  function getRecentImports() {
    try { return JSON.parse(localStorage.getItem(RECENT_KEY) || '[]'); }
    catch { return []; }
  }

  // ─────────────────────────────────────────────────────────────
  // SMART INSIGHTS after import
  // ─────────────────────────────────────────────────────────────
  function generateImportInsights(transaction) {
    const insights = [];
    const now  = new Date();
    const curY = now.getFullYear(), curM = now.getMonth() + 1;

    const thisMonth = StorageService.getAll().filter(e => {
      const [ey, em] = e.date.split('-').map(Number);
      return ey === curY && em === curM;
    });

    const monthTotal = thisMonth.reduce((s,e) => s + e.amount, 0);
    const catTotal   = thisMonth.filter(e => e.category === transaction.category)
                                .reduce((s,e) => s + e.amount, 0);
    const icon = CATEGORY_ICON[transaction.category] || '📦';
    const fmt  = n => '₹' + parseFloat(n).toLocaleString('en-IN', { maximumFractionDigits: 0 });

    const today = now.toISOString().split('T')[0];
    const todayAmt = thisMonth.filter(e => e.date === today && e.category === transaction.category)
                              .reduce((s,e) => s + e.amount, 0);
    if (todayAmt > 0)
      insights.push(`${icon} You spent ${fmt(todayAmt)} on ${transaction.category} today.`);

    if (monthTotal > 0) {
      const pct = ((catTotal / monthTotal) * 100).toFixed(0);
      if (pct >= 50)
        insights.push(`⚠️ ${transaction.category} spending has reached ${pct}% of your monthly expenses.`);
    }

    if (typeof BudgetManager !== 'undefined') {
      const budget = parseFloat(BudgetManager.getBudgets()[transaction.category] || 0);
      if (budget > 0) {
        const pct = ((catTotal / budget) * 100).toFixed(0);
        if (pct >= 100)
          insights.push(`🚨 You've exceeded your ${transaction.category} budget (${fmt(budget)})!`);
        else if (pct >= 75)
          insights.push(`⚡ You've used ${pct}% of your ${transaction.category} budget (${fmt(budget)}).`);
      }
    }

    const oneWeekAgo = new Date(now - 7*24*60*60*1000).toISOString().split('T')[0];
    const weekAmt = thisMonth.filter(e => e.date >= oneWeekAgo && e.category === transaction.category)
                             .reduce((s,e) => s + e.amount, 0);
    if (transaction.category === 'Shopping' && weekAmt > 1000)
      insights.push(`🛒 Shopping expenses increased this week (${fmt(weekAmt)} so far).`);
    if (transaction.category === 'Travel' && weekAmt > 500)
      insights.push(`🚕 Travel spending this week: ${fmt(weekAmt)}.`);

    return insights;
  }

  // ─────────────────────────────────────────────────────────────
  // RENDER RECENT IMPORTS
  // ─────────────────────────────────────────────────────────────
  function renderRecentImports() {
    const c = document.getElementById('sms-recent-list');
    if (!c) return;
    const recents = getRecentImports();
    if (!recents.length) {
      c.innerHTML = '<p class="sms-no-recent">No imports yet. Paste an SMS to get started.</p>';
      return;
    }
    c.innerHTML = recents.map(r => {
      const icon = CATEGORY_ICON[r.category] || '📦';
      const amt  = '₹' + parseFloat(r.amount).toLocaleString('en-IN', { minimumFractionDigits: 2 });
      return `
        <div class="sms-recent-item">
          <span class="sms-recent-icon">${icon}</span>
          <div class="sms-recent-info">
            <span class="sms-recent-name">${esc(r.merchant)}</span>
            <span class="sms-recent-cat">${r.category}</span>
          </div>
          <span class="sms-recent-amount">${amt}</span>
        </div>`;
    }).join('');
  }

  // ─────────────────────────────────────────────────────────────
  // CONFIRMATION MODAL
  // ─────────────────────────────────────────────────────────────
  function showConfirmModal(transaction, onConfirm, onCancel) {
    const old = document.getElementById('sms-confirm-modal');
    if (old) old.remove();

    const icon    = CATEGORY_ICON[transaction.category] || '📦';
    const dateStr = fmtDate(transaction.date);

    const modal = document.createElement('div');
    modal.id = 'sms-confirm-modal';
    modal.className = 'sms-modal-overlay';
    modal.setAttribute('role','dialog');
    modal.setAttribute('aria-modal','true');
    modal.setAttribute('aria-labelledby','sms-modal-title');

    modal.innerHTML = `
      <div class="sms-modal-card">
        <div class="sms-modal-header">
          <span class="sms-modal-badge">${icon}</span>
          <h3 id="sms-modal-title" class="sms-modal-title">Transaction Detected</h3>
        </div>
        <div class="sms-modal-body">
          <div class="sms-modal-row"><span class="sms-modal-label">Merchant</span><span class="sms-modal-value">${esc(transaction.merchant)}</span></div>
          <div class="sms-modal-row"><span class="sms-modal-label">Amount</span><span class="sms-modal-value sms-amt-hl">&#8377;${parseFloat(transaction.amount).toLocaleString('en-IN',{minimumFractionDigits:2})}</span></div>
          <div class="sms-modal-row"><span class="sms-modal-label">Category</span><span class="sms-modal-value">${icon} ${transaction.category}</span></div>
          <div class="sms-modal-row"><span class="sms-modal-label">Date</span><span class="sms-modal-value">${dateStr}</span></div>
          <div class="sms-modal-row"><span class="sms-modal-label">Type</span><span class="sms-modal-value">${transaction.type}${transaction.bank ? ' &middot; ' + transaction.bank : ''}</span></div>
        </div>
        <div class="sms-modal-actions">
          <button id="sms-btn-cancel" class="btn btn-ghost">Cancel</button>
          <button id="sms-btn-confirm" class="btn btn-primary">&#10003; Confirm &amp; Add</button>
        </div>
      </div>`;

    document.body.appendChild(modal);
    requestAnimationFrame(() => modal.classList.add('sms-modal-visible'));

    const close = () => {
      modal.classList.remove('sms-modal-visible');
      setTimeout(() => modal.remove(), 260);
    };

    document.getElementById('sms-btn-confirm').addEventListener('click', () => { close(); onConfirm(); });
    document.getElementById('sms-btn-cancel').addEventListener('click',  () => { close(); if (onCancel) onCancel(); });
    modal.addEventListener('click', e => { if (e.target === modal) { close(); if (onCancel) onCancel(); } });
  }

  // ─────────────────────────────────────────────────────────────
  // SHOW INSIGHTS CARD
  // ─────────────────────────────────────────────────────────────
  function showInsightsCard(insights) {
    const c = document.getElementById('sms-insights-container');
    if (!c || !insights.length) return;
    c.innerHTML = `
      <div class="sms-insights-card">
        <div class="sms-insights-title">💡 Smart Insights</div>
        <ul class="sms-insights-list">
          ${insights.map(i => `<li class="sms-insight-item">${i}</li>`).join('')}
        </ul>
      </div>`;
    c.style.display = 'block';
  }

  // ─────────────────────────────────────────────────────────────
  // STATUS MESSAGE
  // ─────────────────────────────────────────────────────────────
  function setStatus(msg, type = 'info') {
    const el = document.getElementById('sms-status');
    if (!el) return;
    el.textContent = msg;
    el.className = `sms-status sms-status--${type}`;
    el.style.display = msg ? 'block' : 'none';
  }

  // ─────────────────────────────────────────────────────────────
  // HELPERS
  // ─────────────────────────────────────────────────────────────
  function esc(s) {
    return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
  }
  function fmtDate(iso) {
    const [y,m,d] = iso.split('-');
    const months = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];
    return `${d} ${months[parseInt(m,10)-1]} ${y}`;
  }

  // ─────────────────────────────────────────────────────────────
  // INIT — wire up UI events
  // ─────────────────────────────────────────────────────────────
  function init() {
    renderRecentImports();

    const parseBtn = document.getElementById('sms-parse-btn');
    const clearBtn = document.getElementById('sms-clear-btn');
    const textarea = document.getElementById('sms-textarea');
    if (!parseBtn || !textarea) return;

    parseBtn.addEventListener('click', () => {
      const text = textarea.value.trim();
      if (!text) { setStatus('Please paste an SMS message first.', 'warning'); return; }
      setStatus('Parsing SMS\u2026', 'info');
      const result = parseSMS(text);
      if (!result) {
        setStatus('\u26A0\uFE0F Could not detect a transaction. Please paste a bank debit/credit SMS.', 'warning');
        return;
      }
      if (duplicateCheck(result)) {
        setStatus('\u26A0\uFE0F This transaction already exists. Duplicate not added.', 'warning');
        return;
      }
      setStatus('', 'info');
      showConfirmModal(result,
        () => {
          addTransaction(result);
          const insights = generateImportInsights(result);
          showInsightsCard(insights);
          renderRecentImports();
          textarea.value = '';
          if (typeof showToast === 'function')
            showToast(`\u2705 ${result.merchant} \u00B7 \u20B9${result.amount.toLocaleString('en-IN')} added!`, 'success');
        },
        () => setStatus('Import cancelled.', 'info')
      );
    });

    clearBtn && clearBtn.addEventListener('click', () => {
      textarea.value = '';
      setStatus('', 'info');
      const ic = document.getElementById('sms-insights-container');
      if (ic) ic.style.display = 'none';
    });
  }

  // ─── Public API ───────────────────────────────────────────────
  return { init, parseSMS, detectMerchant, detectCategory, extractAmount, extractDate, duplicateCheck, addTransaction, CATEGORY_ICON };

})();

// Auto-init
document.addEventListener('DOMContentLoaded', () => SMSParser.init());
if (document.readyState !== 'loading') SMSParser.init();
