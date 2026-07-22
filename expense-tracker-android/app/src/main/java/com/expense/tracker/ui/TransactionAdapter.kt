package com.expense.tracker.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.expense.tracker.R
import com.expense.tracker.model.Transaction

/**
 * TransactionAdapter — RecyclerView adapter for displaying SMS-imported transactions.
 */
class TransactionAdapter(
    private val items: List<Transaction>
) : RecyclerView.Adapter<TransactionAdapter.ViewHolder>() {

    // Category → emoji map
    private val CATEGORY_EMOJI = mapOf(
        "Food"          to "🍕",
        "Travel"        to "🚕",
        "Shopping"      to "🛒",
        "Bills"         to "💡",
        "Entertainment" to "🎬",
        "Health"        to "🏥",
        "Education"     to "🎓",
        "Others"        to "📦"
    )

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName:     TextView = view.findViewById(R.id.tv_name)
        val tvAmount:   TextView = view.findViewById(R.id.tv_amount)
        val tvCategory: TextView = view.findViewById(R.id.tv_category)
        val tvDate:     TextView = view.findViewById(R.id.tv_date)
        val tvSource:   TextView = view.findViewById(R.id.tv_source)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val tx = items[position]
        val emoji = CATEGORY_EMOJI[tx.category] ?: "📦"

        holder.tvName.text     = tx.name
        holder.tvAmount.text   = "₹${String.format("%.2f", tx.amount)}"
        holder.tvCategory.text = "$emoji ${tx.category}"
        holder.tvDate.text     = tx.date
        holder.tvSource.text   = if (tx.source == "SMS") "📱 SMS" else "✏️ Manual"
        holder.tvSource.setTextColor(
            if (tx.source == "SMS") 0xFF4CAF50.toInt() else 0xFF2196F3.toInt()
        )
    }

    override fun getItemCount() = items.size
}
