package com.ivor.ivormusic.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings

/**
 * Lyric files beside a song (.lrc, .ttml, .txt) are not media, so from Android 11
 * the audio permission does not show them; only All files access does. Koda Local only
 * offers it from Settings > Lyrics; embedded lyrics need none of it.
 */
object LyricFileAccess {
    fun missing(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()

    fun request(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        // Some OEM builds lack the per-app page; the list of apps is the fallback.
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
        }.recoverCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}
