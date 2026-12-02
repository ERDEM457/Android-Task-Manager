package com.example.ui.util

import android.os.PowerManager
import com.example.model.ProcessState
import com.example.model.StandbyBucket
import java.util.Locale

object Formatters {

    fun formatPercent(value: Float): String {
        return String.format(Locale.getDefault(), "%.1f%%", value.coerceIn(0f, 100f))
    }

    fun formatMemoryKb(kb: Int): String {
        val mb = kb / 1024f
        return if (mb >= 1024f) {
            String.format(Locale.getDefault(), "%.2f GB", mb / 1024f)
        } else {
            String.format(Locale.getDefault(), "%.1f MB", mb)
        }
    }

    fun formatBytesToGb(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.getDefault(), "%.1f GB", gb)
    }

    fun formatBytesSmart(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.getDefault(), "%.0f MB", mb)
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "0 sn"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours} sa ${minutes} dk"
            minutes > 0L -> "${minutes} dk ${seconds} sn"
            else -> "${seconds} sn"
        }
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long): String {
        if (timestampMs <= 0L) return "—"
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        val seconds = diff / 1000L
        val minutes = seconds / 60L
        val hours = minutes / 60L
        return when {
            seconds < 15L -> "Az önce"
            seconds < 60L -> "${seconds} sn önce"
            minutes < 60L -> "${minutes} dk önce"
            hours < 24L -> "${hours} sa önce"
            else -> "${hours / 24L} gün önce"
        }
    }

    fun processStateLabel(state: ProcessState): String = when (state) {
        ProcessState.FOREGROUND -> "Ön Plan"
        ProcessState.FOREGROUND_SERVICE -> "Arka Plan Servisi"
        ProcessState.BACKGROUND -> "Arka Plan"
        ProcessState.CACHED -> "Önbellek"
        ProcessState.STANDBY -> "Beklemede"
    }

    fun standbyBucketLabel(bucket: StandbyBucket): String = when (bucket) {
        StandbyBucket.ACTIVE -> "Aktif"
        StandbyBucket.WORKING_SET -> "Çalışma Kümesi"
        StandbyBucket.FREQUENT -> "Sık Kullanılan"
        StandbyBucket.RARE -> "Nadir"
        StandbyBucket.RESTRICTED -> "Kısıtlı"
        StandbyBucket.UNKNOWN -> "Belirsiz"
    }

    fun thermalStatusLabel(code: Int): String = when (code) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Hafif Sıcak"
        PowerManager.THERMAL_STATUS_MODERATE -> "Orta Sıcak"
        PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek Sıcaklık"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Acil Durum"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kapanma Sınırı"
        else -> "Bilinmiyor"
    }
}
