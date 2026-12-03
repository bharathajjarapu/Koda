package com.ivor.ivormusic.data

import androidx.annotation.StringRes
import com.ivor.ivormusic.R
import kotlinx.serialization.Serializable

/** A release's kind. Its persisted enum names are frozen. */
@Serializable
enum class MusicReleaseType(@StringRes val labelRes: Int) {
    ALBUM(R.string.label_album),
    EP(R.string.label_ep),
    SINGLE(R.string.label_single)
}
