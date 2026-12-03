package com.ivor.ivormusic.util

import android.media.MediaFormat

/**
 * Media helpers whose platform versions arrived after Koda's minSdk (26).
 * Each takes the platform call where it exists and an equivalent made of
 * older calls below it, so the call sites stay one line.
 */

/**
 * `MediaFormat.getInteger(name, default)` is API 29; the one-argument form
 * throws when the key is absent, which is why the check comes first.
 */
fun MediaFormat.intOrDefault(name: String, default: Int): Int =
    if (containsKey(name)) getInteger(name) else default
