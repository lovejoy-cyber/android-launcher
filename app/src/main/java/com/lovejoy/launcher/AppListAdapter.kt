package com.lovejoy.launcher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView

class AppListAdapter(
    private val onLaunch: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {

    private var fullList: List<AppInfo> = emptyList()
    private var shownList: List<AppInfo> = emptyList()

    fun submitList(apps: List<AppInfo>) {
        fullList = apps
        shownList = apps
        notifyDataSetChanged()
    }

    /** Simple contains-match, case-insensitive - a terminal search, not a fuzzy-scored one. */
    fun filter(query: String) {
        shownList = if (query.isBlank()) {
            fullList
        } else {
            fullList.filter { it.label.contains(query, ignoreCase = true) }
        }
        notifyDataSetChanged()
    }

    fun currentResultCount() = shownList.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_row, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = shownList[position]
        holder.icon.setImageDrawable(app.icon)
        holder.label.text = app.label

        holder.itemView.setOnClickListener { onLaunch(app) }
        holder.itemView.setOnLongClickListener { view ->
            showContextMenu(view, app)
            true
        }
    }

    override fun getItemCount(): Int = shownList.size

    private fun showContextMenu(anchor: android.view.View, app: AppInfo) {
        val context = anchor.context
        AlertDialog.Builder(context, androidx.appcompat.R.style.Theme_AppCompat_Dialog_Alert)
            .setTitle(app.label)
            .setItems(arrayOf("Permission audit", "App info", "Uninstall")) { _, which ->
                when (which) {
                    0 -> showPermissionAudit(context, app)
                    1 -> {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${app.packageName}")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    }
                    2 -> {
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:${app.packageName}")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    }
                }
            }
            .show()
    }

    /** Real audit read from PackageManager - what this app actually holds, not a guess. */
    private fun showPermissionAudit(context: android.content.Context, app: AppInfo) {
        val granted = AppRepository.auditDangerousPermissions(context, app.packageName)
        val message = if (granted.isEmpty()) {
            "No sensitive permissions currently granted."
        } else {
            "Granted sensitive permissions:\n\n" + granted.joinToString("\n") { "⚠ $it" }
        }
        AlertDialog.Builder(context, androidx.appcompat.R.style.Theme_AppCompat_Dialog_Alert)
            .setTitle("${app.label} — permission audit")
            .setMessage(message)
            .setPositiveButton("Close", null)
            .show()
    }

    class AppViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.appIcon)
        val label: TextView = view.findViewById(R.id.appLabel)
    }
}
