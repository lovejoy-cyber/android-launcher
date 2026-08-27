package com.lovejoy.launcher

import android.os.Build
import java.io.File

enum class IntegrityStatus { NOMINAL, FLAGGED }

/**
 * Standard root/tamper heuristics, the same category of check used by
 * banking and payment apps. This is NOT a definitive security verdict -
 * a well-hidden root can evade all of these - it's a lightweight first
 * signal, and is labeled as a heuristic everywhere it's shown.
 */
object IntegrityCheck {

    private val suPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/bin/failsafe/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/su.bin",
        "/vendor/bin/su",
        "/data/adb/magisk"
    )

    fun check(): IntegrityStatus {
        val suPresent = suPaths.any { File(it).exists() }
        val testKeys = Build.TAGS?.contains("test-keys") == true
        return if (suPresent || testKeys) IntegrityStatus.FLAGGED else IntegrityStatus.NOMINAL
    }
}
