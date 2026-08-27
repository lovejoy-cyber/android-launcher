package com.lovejoy.launcher

import android.graphics.drawable.Drawable

/**
 * Lightweight holder for a single launchable app entry shown in the drawer / dock.
 */
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable
)
