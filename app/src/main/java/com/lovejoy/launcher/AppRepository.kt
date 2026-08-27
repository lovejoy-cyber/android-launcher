package com.lovejoy.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager

/**
 * Queries the system for every app that can be launched from a home screen,
 * i.e. anything exposing an ACTION_MAIN / CATEGORY_LAUNCHER activity.
 */
object AppRepository {

    fun loadAllApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)

        return resolveInfos
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val label = resolveInfo.loadLabel(pm)?.toString() ?: return@mapNotNull null
                val icon = try {
                    resolveInfo.loadIcon(pm)
                } catch (e: Exception) {
                    null
                } ?: return@mapNotNull null

                AppInfo(
                    label = label,
                    packageName = activityInfo.packageName,
                    activityName = activityInfo.name,
                    icon = icon
                )
            }
            .distinctBy { it.packageName + it.activityName }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(context: Context, app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = android.content.ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // App may have been uninstalled between drawer load and tap; fail silently
            // rather than crashing the home screen.
        }
    }

    /** Human-readable labels for the sensitive permission groups worth flagging. */
    private val dangerousPermissionLabels = mapOf(
        android.Manifest.permission.CAMERA to "Camera",
        android.Manifest.permission.RECORD_AUDIO to "Microphone",
        android.Manifest.permission.ACCESS_FINE_LOCATION to "Precise location",
        android.Manifest.permission.ACCESS_COARSE_LOCATION to "Approximate location",
        android.Manifest.permission.READ_CONTACTS to "Contacts",
        android.Manifest.permission.READ_SMS to "SMS",
        android.Manifest.permission.READ_CALL_LOG to "Call log",
        android.Manifest.permission.READ_EXTERNAL_STORAGE to "Storage",
        android.Manifest.permission.BODY_SENSORS to "Body sensors"
    )

    /**
     * Real per-app permission audit: which sensitive permissions this app both
     * requested AND was actually granted, read straight from PackageManager -
     * the same source the OS itself uses, not an estimate.
     */
    fun auditDangerousPermissions(context: Context, packageName: String): List<String> {
        return try {
            val info = context.packageManager.getPackageInfo(
                packageName,
                PackageManager.GET_PERMISSIONS
            )
            val requested = info.requestedPermissions ?: return emptyList()
            val flags = info.requestedPermissionsFlags ?: return emptyList()

            requested.indices
                .filter { i ->
                    (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0 &&
                        dangerousPermissionLabels.containsKey(requested[i])
                }
                .mapNotNull { i -> dangerousPermissionLabels[requested[i]] }
                .distinct()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun openAppInfo(context: Context, app: AppInfo) {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:${app.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }
}
