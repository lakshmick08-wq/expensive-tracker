/**
 * api.js — REST API Bridge for Spring Boot Backend
 *
 * Provides a unified interface for all backend calls.
 * Falls back gracefully to LocalStorage when the server is unreachable.
 *
 * Usage:
 *   const txns = await ApiService.getAllTransactions();
 *
 * Configure server URL:
 *   ApiService.setServerUrl('http://localhost:8080');
 */

const ApiService = (() => {

  // ── Configuration ────────────────────────────────────────────
  const CONFIG_KEY = 'expense_api_base_url';
  const DEFAULT_URL = 'http://localhost:8080';

  let _baseUrl = localStorage.getItem(CONFIG_KEY) || DEFAULT_URL;
  let _isOnline = false;   // set by health check
  let _statusCallback = null; // called whenever connection status changes

  function getBaseUrl() { return _baseUrl; }
  function isOnline()   { return _isOnline; }

  function setServerUrl(url) {
    _baseUrl = url.endsWith('/') ? url.slice(0, -1) : url;
    localStorage.setItem(CONFIG_KEY, _baseUrl);
  }

  function onStatusChange(callback) {
    _statusCallback = callback;
  }

  function _setOnline(status) {
    if (_isOnline !== status) {
      _isOnline = status;
      if (_statusCallback) _statusCallback(status);
    }
  }

  // ── Base fetch with error handling ────────────────────────────

  async function apiFetch(path, options = {}) {
    try {
      const url = `${_baseUrl}${path}`;
      const response = await fetch(url, {
        headers: { 'Content-Type': 'application/json', ...options.headers },
        ...options,
      });
      _setOnline(true);
      return response;
    } catch (err) {
      _setOnline(false);
      console.warn(`[ApiService] Network error for ${path}:`, err.message);
      throw err;
    }
  }

  // ── Health check ──────────────────────────────────────────────

  async function checkHealth() {
    try {
      const res = await apiFetch('/api/health');
      _setOnline(res.ok);
      return res.ok;
    } catch {
      _setOnline(false);
      return false;
    }
  }

  // ── Transactions ──────────────────────────────────────────────

  async function getAllTransactions() {
    const res = await apiFetch('/api/transactions');
    if (!res.ok) throw new Error(`GET /api/transactions failed: ${res.status}`);
    return await res.json();   // Array of TransactionResponse
  }

  async function getMonthlyTransactions(year, month) {
    const res = await apiFetch(`/api/transactions/monthly?year=${year}&month=${month}`);
    if (!res.ok) throw new Error(`GET /api/transactions/monthly failed: ${res.status}`);
    return await res.json();
  }

  async function addTransaction(txData) {
    const res = await apiFetch('/api/transactions', {
      method: 'POST',
      body: JSON.stringify(txData),
    });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.error || `POST /api/transactions failed: ${res.status}`);
    }
    return await res.json();  // TransactionResponse
  }

  async function deleteTransaction(id) {
    const res = await apiFetch(`/api/transactions/${id}`, { method: 'DELETE' });
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.error || `DELETE failed: ${res.status}`);
    }
    return await res.json();
  }

  // ── Summary ───────────────────────────────────────────────────

  async function getSummary() {
    const res = await apiFetch('/api/summary');
    if (!res.ok) throw new Error(`GET /api/summary failed: ${res.status}`);
    return await res.json();  // SummaryResponse
  }

  // ── SMS ───────────────────────────────────────────────────────

  async function parseSms(smsText) {
    const res = await apiFetch('/api/sms/parse', {
      method: 'POST',
      body: JSON.stringify({ smsText }),
    });
    if (res.status === 409) throw new Error('DUPLICATE');
    if (!res.ok) {
      const err = await res.json().catch(() => ({}));
      throw new Error(err.error || 'SMS parsing failed');
    }
    return await res.json();  // TransactionResponse
  }

  async function validateSms(smsText) {
    const res = await apiFetch('/api/sms/validate', {
      method: 'POST',
      body: JSON.stringify({ smsText }),
    });
    if (!res.ok) return { valid: false };
    return await res.json();
  }

  // Public API
  return {
    getBaseUrl, isOnline, setServerUrl, onStatusChange,
    checkHealth,
    getAllTransactions, getMonthlyTransactions, addTransaction, deleteTransaction,
    getSummary,
    parseSms, validateSms,
  };

})();
