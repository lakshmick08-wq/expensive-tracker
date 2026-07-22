package com.expense.tracker.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.expense.tracker.databinding.ActivityMainBinding
import com.expense.tracker.model.Transaction
import com.expense.tracker.network.ApiClient
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/**
 * MainActivity — Entry point of the Android companion app.
 *
 * Responsibilities:
 *   - Request READ_SMS and POST_NOTIFICATIONS permissions on first launch
 *   - Display recent SMS-imported transactions
 *   - Show connection status to Spring Boot backend
 *   - Allow changing the server URL
 *   - Provide manual refresh button
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val transactions = mutableListOf<Transaction>()
    private lateinit var adapter: TransactionAdapter

    // ── Permission launcher ───────────────────────────────────────

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val smsGranted = permissions[Manifest.permission.READ_SMS] == true
                      && permissions[Manifest.permission.RECEIVE_SMS] == true

        if (smsGranted) {
            binding.tvPermissionStatus.text = "✅ SMS Permission granted — auto-tracking active"
            binding.tvPermissionStatus.setBackgroundResource(android.R.color.holo_green_light)
            loadTransactions()
        } else {
            binding.tvPermissionStatus.text = "⚠️ SMS Permission denied — manual entry only"
            binding.tvPermissionStatus.setBackgroundResource(android.R.color.holo_orange_light)
        }
    }

    // ── Lifecycle ─────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupClickListeners()
        checkPermissionsAndConnect()
    }

    override fun onResume() {
        super.onResume()
        checkServerConnection()
    }

    // ── Setup ─────────────────────────────────────────────────────

    private fun setupRecyclerView() {
        adapter = TransactionAdapter(transactions)
        binding.rvTransactions.layoutManager = LinearLayoutManager(this)
        binding.rvTransactions.adapter = adapter
    }

    private fun setupClickListeners() {
        // Refresh button
        binding.btnRefresh.setOnClickListener { loadTransactions() }

        // Change server URL
        binding.btnServerUrl.setOnClickListener { showServerUrlDialog() }

        // Request permission again (if denied)
        binding.btnGrantPermission.setOnClickListener { requestSmsPermissions() }
    }

    // ── Permissions ───────────────────────────────────────────────

    private fun checkPermissionsAndConnect() {
        val smsGranted = hasSmsPermission()
        if (smsGranted) {
            binding.tvPermissionStatus.text = "✅ SMS Permission granted — auto-tracking active"
            binding.btnGrantPermission.visibility = View.GONE
        } else {
            showPermissionRationale()
        }
        checkServerConnection()
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
            && ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    }

    private fun showPermissionRationale() {
        AlertDialog.Builder(this)
            .setTitle("SMS Permission Required")
            .setMessage("This app reads your bank SMS messages to automatically record expenses.\n\n" +
                "• Only debit transaction SMS are processed\n" +
                "• OTPs and promotional messages are ignored\n" +
                "• SMS data is never shared or stored externally")
            .setPositiveButton("Grant Permission") { _, _ -> requestSmsPermissions() }
            .setNegativeButton("Skip — Use Manually") { _, _ ->
                binding.tvPermissionStatus.text = "ℹ️ Manual mode — SMS auto-tracking disabled"
                binding.btnGrantPermission.visibility = View.VISIBLE
            }
            .show()
    }

    private fun requestSmsPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        smsPermissionLauncher.launch(perms.toTypedArray())
    }

    // ── Server connection ─────────────────────────────────────────

    private fun checkServerConnection() {
        lifecycleScope.launch {
            try {
                val api      = ApiClient.getService(this@MainActivity)
                val response = api.health()
                if (response.isSuccessful) {
                    binding.tvServerStatus.text = "🟢 Connected to ${ApiClient.getServerUrl(this@MainActivity)}"
                    loadTransactions()
                } else {
                    binding.tvServerStatus.text = "🔴 Server error: ${response.code()}"
                }
            } catch (e: Exception) {
                binding.tvServerStatus.text = "🔴 Cannot reach server — check URL in settings"
            }
        }
    }

    // ── Load Transactions ─────────────────────────────────────────

    private fun loadTransactions() {
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val api      = ApiClient.getService(this@MainActivity)
                val response = api.getSmsImports()
                binding.progressBar.visibility = View.GONE
                if (response.isSuccessful) {
                    val list = response.body() ?: emptyList()
                    transactions.clear()
                    transactions.addAll(list)
                    adapter.notifyDataSetChanged()
                    binding.tvEmptyState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                } else {
                    showError("Failed to load transactions: ${response.code()}")
                }
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                showError("Network error: ${e.message}")
            }
        }
    }

    // ── Server URL dialog ─────────────────────────────────────────

    private fun showServerUrlDialog() {
        val currentUrl = ApiClient.getServerUrl(this)
        val input = android.widget.EditText(this).apply {
            setText(currentUrl)
            hint = "http://192.168.1.x:8080"
        }
        AlertDialog.Builder(this)
            .setTitle("Server URL")
            .setMessage("Enter the IP address of your PC running the Spring Boot backend.\n\nEmulator: http://10.0.2.2:8080\nReal device: http://<PC-IP>:8080")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newUrl = input.text.toString().trim()
                if (newUrl.isNotBlank()) {
                    ApiClient.saveServerUrl(this, newUrl)
                    Toast.makeText(this, "Server URL saved. Reconnecting…", Toast.LENGTH_SHORT).show()
                    checkServerConnection()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showError(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}
