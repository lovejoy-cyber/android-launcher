package com.lovejoy.launcher

import android.os.Environment
import android.os.StatFs

data class StorageTelemetry(
    val usedBytes: Long,
    val totalBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes.toFloat() else 0f
}

object StorageTelemetryReader {
    fun read(): StorageTelemetry {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.blockCountLong * stat.blockSizeLong
        val available = stat.availableBlocksLong * stat.blockSizeLong
        return StorageTelemetry(usedBytes = total - available, totalBytes = total)
    }
}
