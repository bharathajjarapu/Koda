package com.ivor.ivormusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.delay

/** Attempts after the first before the frame gives up and shows its failed state. */
private const val THUMBNAIL_RETRIES = 2

/** Backoff before each retry. Short enough that a card recovers while still on screen. */
private val THUMBNAIL_RETRY_DELAYS_MS = longArrayOf(600L, 1800L)

/**
 * Held off briefly so a thumbnail already in Coil's memory cache - the common
 * case when scrolling back through a feed - resolves without ever flashing a
 * spinner. A list flickering an indicator per row on every fling reads as
 * broken, not as loading.
 */
private const val THUMBNAIL_SPINNER_DELAY_MS = 180L

/**
 * Retry transient image failures while the image is on screen, then show its
 * failed state once the retry budget is exhausted.
 */
@Composable
fun VideoThumbnail(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    /**
     * False for frames too small to hold an indicator, where the plate colour
     * is the whole loading state.
     */
    showProgress: Boolean = true,
    indicatorSize: Dp = 36.dp,
    /**
     * Drawn when there is no URL at all, as opposed to one that failed. Null
     * leaves the bare plate, which is right for a video frame and wrong for an
     * avatar - a circle with a person in it reads as "no picture", an empty
     * circle reads as "still loading" forever.
     */
    emptyIcon: ImageVector? = null,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val context = LocalContext.current
    val imageModel = model?.takeUnless { it is String && it.isBlank() }

    var attempt by remember(imageModel) { mutableIntStateOf(0) }
    var state by remember(imageModel) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    val isError = state is AsyncImagePainter.State.Error
    val hasNothingToLoad = imageModel == null
    val isSettled = hasNothingToLoad ||
        state is AsyncImagePainter.State.Success ||
        (isError && attempt >= THUMBNAIL_RETRIES)

    LaunchedEffect(isError, attempt, imageModel) {
        if (!isError || attempt >= THUMBNAIL_RETRIES) return@LaunchedEffect
        delay(THUMBNAIL_RETRY_DELAYS_MS[attempt.coerceAtMost(THUMBNAIL_RETRY_DELAYS_MS.lastIndex)])
        attempt++
    }

    // See THUMBNAIL_SPINNER_DELAY_MS.
    var showSpinner by remember(imageModel) { mutableStateOf(false) }
    LaunchedEffect(isSettled, imageModel) {
        if (isSettled) {
            showSpinner = false
        } else {
            delay(THUMBNAIL_SPINNER_DELAY_MS)
            showSpinner = true
        }
    }

    Box(
        modifier = modifier.background(placeholderColor),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = remember(imageModel, attempt) {
                    ImageRequest.Builder(context)
                        .data(imageModel)
                        .crossfade(200)
                        .build()
                },
                contentDescription = contentDescription,
                modifier = Modifier.matchParentSize(),
                contentScale = contentScale,
                onState = { state = it }
            )
        }

        if (emptyIcon != null && imageModel == null) {
            Icon(
                imageVector = emptyIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(indicatorSize)
            )
        }

        if (showProgress) {
            AnimatedVisibility(
                visible = showSpinner && !isError,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LoadingIndicator(modifier = Modifier.size(indicatorSize))
            }
            // Distinguished from "still loading" on purpose: a frame that will
            // never fill should stop pretending it is about to.
            AnimatedVisibility(
                visible = isError && attempt >= THUMBNAIL_RETRIES,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(indicatorSize)
                )
            }
        }
    }
}
