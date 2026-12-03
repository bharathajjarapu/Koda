package com.ivor.ivormusic.data

import android.content.Context
import android.os.Build
import com.ivor.ivormusic.BuildConfig
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Builds the fixed-format device/app block that heads every bug report.
 *
 * **Allowlist, not denylist.** Only the fields below ever reach a report;
 * there is no code path that dumps profile contents, history or playlist
 * names. If a new field seems useful, add it here explicitly - never by
 * widening what gets read.
 *
 * Constructed fresh at report time with its own [ThemePreferences] instance,
 * so every value is a live read rather than a stale flow from some ViewModel.
 */
object DiagnosticsCollector {

    fun collect(context: Context): String {
        val appContext = context.applicationContext
        val prefs = ThemePreferences(appContext)
        val abis = Build.SUPPORTED_ABIS?.takeIf { it.isNotEmpty() }?.joinToString(", ")
        val uptimeMinutes = try {
            TimeUnit.MILLISECONDS.toMinutes(android.os.SystemClock.elapsedRealtime())
        } catch (_: Throwable) {
            -1L
        }

        return buildString {
            appendLine("[Device]")
            appendLine("Model: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            if (abis != null) appendLine("ABIs: $abis")
            appendLine("Uptime: ${if (uptimeMinutes >= 0) "$uptimeMinutes min" else "unknown"}")
            appendLine()
            appendLine("[App]")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Build type: ${if (BuildConfig.DEBUG) "debug" else "release"}")
            appendLine()
            appendLine("[Settings]")
            appendLine("Player style: ${prefs.playerStyle.value.name.lowercase(Locale.US)}")
        }
    }
}
