package com.ivor.ivormusic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ivor.ivormusic.R
import com.ivor.ivormusic.data.AccountSwitcher
import com.ivor.ivormusic.data.IncognitoMode
import com.ivor.ivormusic.data.KodaAvatar
import com.ivor.ivormusic.data.KodaAvatarColors
import com.ivor.ivormusic.data.KodaProfileCard
import com.ivor.ivormusic.data.KodaProfileStore
import com.ivor.ivormusic.data.Profile
import com.ivor.ivormusic.ui.player.EditorialPolygonShape

@Composable
internal fun LocalProfilesSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val switcher = remember(context) { AccountSwitcher(context) }
    val cardStore = remember(context) { KodaProfileStore(context) }
    val profiles by switcher.profiles.collectAsState()
    val activeId by switcher.activeProfileId.collectAsState()
    val cards by cardStore.cards.collectAsState()
    val incognito by IncognitoMode.enabled(context).collectAsState()

    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Profile?>(null) }
    var removing by remember { mutableStateOf<Profile?>(null) }

    SettingsDetailScaffold(title = stringResource(R.string.profiles_title), onBack = onBack) {
        item {
            SettingsCard {
                profiles.forEach { profile ->
                    val active = profile.id == activeId
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(
                                    selected = active,
                                    role = Role.RadioButton,
                                    onClick = { switcher.switchTo(profile.id) }
                                )
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatar(
                                profile = profile,
                                card = cards[profile.id] ?: KodaProfileCard(),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (active) {
                                Icon(
                                    imageVector = if (incognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Check,
                                    contentDescription = if (incognito) stringResource(R.string.incognito_active) else null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { renaming = profile }) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.kp_edit))
                        }
                        if (!active && profiles.size > 1) {
                            IconButton(onClick = { removing = profile }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_remove_profile, profile.name)
                                )
                            }
                        }
                    }
                }
                SettingsRow(
                    icon = Icons.Rounded.Add,
                    title = stringResource(R.string.add_device_profile),
                    subtitle = stringResource(R.string.local_add_device_profile_subtitle),
                    onClick = { adding = true }
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.ac_section_privacy)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = stringResource(R.string.incognito_title),
                        subtitle = stringResource(R.string.incognito_subtitle),
                        enabled = incognito,
                        onToggle = { IncognitoMode.setEnabled(context, it) }
                    )
                }
            }
        }
    }

    if (adding) {
        ProfileNameDialog(
            profile = null,
            onConfirm = {
                switcher.addLocalProfileAndSwitch(it)
                adding = false
            },
            onDismiss = { adding = false }
        )
    }
    renaming?.let { profile ->
        ProfileNameDialog(
            profile = profile,
            onConfirm = {
                switcher.rename(profile.id, it)
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }
    removing?.let { profile ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.remove_profile_confirm_title, profile.name)) },
            text = { Text(stringResource(R.string.local_remove_profile_body)) },
            confirmButton = {
                TextButton(onClick = {
                    if (switcher.activeProfileId.value != profile.id) switcher.remove(profile.id)
                    removing = null
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun ProfileNameDialog(
    profile: Profile?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(profile?.id) { mutableStateOf(profile?.name.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (profile == null) R.string.new_profile_dialog_title else R.string.kp_edit))
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.name_label)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) {
                Text(stringResource(if (profile == null) R.string.action_create else R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ProfileAvatar(
    profile: Profile,
    card: KodaProfileCard,
    modifier: Modifier = Modifier
) {
    val photo = card.photoPath
    val chosen = card.avatar
    when {
        photo != null -> AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(java.io.File(photo))
                // The path is reused for every new photo; the version is what
                // tells the image cache it changed.
                .memoryCacheKey("$photo#${card.photoVersion}")
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(rememberAvatarShape(chosen?.shape ?: 0))
        )
        chosen != null -> KodaAvatarView(chosen, modifier)
        else -> KodaAvatarView(KodaAvatar.forSeed(profile.id), modifier)
    }
}

/** The outline an avatar is cut to, by its stored index. Wraps, so an unknown index still draws. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberAvatarShape(index: Int): Shape = remember(index) {
    when (Math.floorMod(index, KodaAvatar.SHAPES)) {
        0 -> CircleShape
        1 -> EditorialPolygonShape(MaterialShapes.Cookie9Sided)
        2 -> EditorialPolygonShape(MaterialShapes.Flower)
        3 -> EditorialPolygonShape(MaterialShapes.Cookie6Sided)
        4 -> EditorialPolygonShape(MaterialShapes.Clover4Leaf)
        5 -> EditorialPolygonShape(MaterialShapes.Cookie12Sided)
        6 -> EditorialPolygonShape(MaterialShapes.SoftBurst)
        7 -> EditorialPolygonShape(MaterialShapes.Cookie4Sided)
        else -> EditorialPolygonShape(MaterialShapes.Sunny)
    }
}

/**
 * One of Koda's drawn avatars: a coloured shape with a face on it.
 *
 * Everything is drawn as a fraction of the avatar's own size, so the same
 * avatar is right at 28dp in a row and at 140dp on the profile screen. The
 * face sits in the middle half of the shape, clear of every outline's edge,
 * which is what lets the nine shapes share one face.
 *
 * Its colours are the avatar's own (see `KodaAvatarColors`), not the theme's.
 */
@Composable
private fun KodaAvatarView(avatar: KodaAvatar, modifier: Modifier = Modifier) {
    val colors = KodaAvatarColors[Math.floorMod(avatar.color, KodaAvatarColors.size)]
    val fill = Color(colors.fill)
    val ink = Color(colors.ink)
    val blush = Color(colors.blush)
    val shape = rememberAvatarShape(avatar.shape)
    // The fill is the avatar's own and ignores the theme, so on a page of
    // nearly the same lightness it has no edge: a butter face on the White
    // palette's page, a night face on Black's. Only then does it get a hairline
    // in the theme's outline, which is what gives it a shape again.
    val page = MaterialTheme.colorScheme.background
    val needsEdge = remember(fill, page) { contrastRatio(fill, page) < AVATAR_EDGE_CONTRAST }
    val edge = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .drawBehind {
                drawRect(fill)
                if (avatar.blush) drawBlush(blush)
                drawExtraBehind(avatar.extra, ink, blush)
                drawEyes(avatar.eyes, ink, fill)
                drawMouth(avatar.mouth, ink, blush)
                drawExtraFront(avatar.extra, ink, blush)
            }
            .then(if (needsEdge) Modifier.border(1.5.dp, edge, shape) else Modifier)
    )
}

/** WCAG contrast ratio between two colours, 1 (identical) to 21. */
private fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (kotlin.math.max(la, lb) + 0.05f) / (kotlin.math.min(la, lb) + 0.05f)
}

/** Below this an avatar's fill and the page behind it read as one surface. */
private const val AVATAR_EDGE_CONTRAST = 1.5f

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)
private fun DrawScope.unit(value: Float) = size.minDimension * value
private fun DrawScope.line(width: Float = 0.035f) =
    Stroke(width = unit(width), cap = StrokeCap.Round)

private const val EYE_Y = 0.45f
private const val EYE_LEFT = 0.37f
private const val EYE_RIGHT = 0.63f
private const val MOUTH_Y = 0.60f

private fun DrawScope.drawBlush(blush: Color) {
    drawCircle(blush.copy(alpha = 0.45f), radius = unit(0.065f), center = at(0.28f, 0.57f))
    drawCircle(blush.copy(alpha = 0.45f), radius = unit(0.065f), center = at(0.72f, 0.57f))
}

private fun DrawScope.drawEyes(kind: Int, ink: Color, fill: Color) {
    fun dot(x: Float, radius: Float = 0.042f) = drawCircle(ink, radius = unit(radius), center = at(x, EYE_Y))
    // An arc opening downward: a closed, smiling eye.
    fun smile(x: Float) = drawArc(
        color = ink,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = at(x - 0.055f, EYE_Y - 0.035f),
        size = Size(unit(0.11f), unit(0.09f)),
        style = line()
    )
    when (Math.floorMod(kind, KodaAvatar.EYES)) {
        0 -> { dot(EYE_LEFT); dot(EYE_RIGHT) }
        1 -> { smile(EYE_LEFT); smile(EYE_RIGHT) }
        2 -> { dot(EYE_LEFT); smile(EYE_RIGHT) }
        3 -> listOf(EYE_LEFT, EYE_RIGHT).forEach { x ->
            // Big and shiny: a highlight cut out of the pupil in the fill colour.
            drawCircle(ink, radius = unit(0.062f), center = at(x, EYE_Y))
            drawCircle(fill, radius = unit(0.022f), center = at(x + 0.02f, EYE_Y - 0.022f))
        }
        4 -> listOf(EYE_LEFT, EYE_RIGHT).forEach { x ->
            // Sleepy: a short flat line.
            drawLine(ink, at(x - 0.045f, EYE_Y), at(x + 0.045f, EYE_Y), strokeWidth = unit(0.035f), cap = StrokeCap.Round)
        }
        else -> listOf(EYE_LEFT, EYE_RIGHT).forEach { x ->
            // Tall ovals.
            drawOval(ink, topLeft = at(x - 0.032f, EYE_Y - 0.06f), size = Size(unit(0.064f), unit(0.12f)))
        }
    }
}

private fun DrawScope.drawMouth(kind: Int, ink: Color, blush: Color) {
    when (Math.floorMod(kind, KodaAvatar.MOUTHS)) {
        0 -> drawArc(
            ink, startAngle = 20f, sweepAngle = 140f, useCenter = false,
            topLeft = at(0.42f, MOUTH_Y - 0.06f), size = Size(unit(0.16f), unit(0.11f)), style = line()
        )
        1 -> drawArc(
            // Open and happy: a filled half.
            ink, startAngle = 0f, sweepAngle = 180f, useCenter = true,
            topLeft = at(0.41f, MOUTH_Y - 0.075f), size = Size(unit(0.18f), unit(0.15f))
        )
        2 -> {
            // The cat's ":3": two small bowls meeting in the middle.
            drawArc(
                ink, startAngle = 0f, sweepAngle = 180f, useCenter = false,
                topLeft = at(0.42f, MOUTH_Y - 0.035f), size = Size(unit(0.08f), unit(0.07f)), style = line()
            )
            drawArc(
                ink, startAngle = 0f, sweepAngle = 180f, useCenter = false,
                topLeft = at(0.50f, MOUTH_Y - 0.035f), size = Size(unit(0.08f), unit(0.07f)), style = line()
            )
        }
        3 -> drawLine(
            ink, at(0.45f, MOUTH_Y + 0.01f), at(0.55f, MOUTH_Y + 0.01f),
            strokeWidth = unit(0.035f), cap = StrokeCap.Round
        )
        4 -> drawCircle(ink, radius = unit(0.035f), center = at(0.5f, MOUTH_Y + 0.01f), style = line(0.03f))
        else -> {
            // A grin with the tongue out.
            drawArc(
                ink, startAngle = 20f, sweepAngle = 140f, useCenter = false,
                topLeft = at(0.42f, MOUTH_Y - 0.06f), size = Size(unit(0.16f), unit(0.11f)), style = line()
            )
            drawCircle(blush, radius = unit(0.032f), center = at(0.53f, MOUTH_Y + 0.055f))
        }
    }
}

/** Extras that sit behind the face. */
private fun DrawScope.drawExtraBehind(kind: Int, ink: Color, blush: Color) {
    when (Math.floorMod(kind, KodaAvatar.EXTRAS)) {
        1 -> {
            // Headphones: a band over the top and a cup at each ear.
            drawArc(
                ink, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                topLeft = at(0.22f, 0.20f), size = Size(unit(0.56f), unit(0.52f)), style = line(0.045f)
            )
            drawRoundRect(
                blush, topLeft = at(0.16f, 0.40f), size = Size(unit(0.10f), unit(0.17f)),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit(0.04f))
            )
            drawRoundRect(
                blush, topLeft = at(0.74f, 0.40f), size = Size(unit(0.10f), unit(0.17f)),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit(0.04f))
            )
        }
        3 -> {
            // A sprout: a stem and two leaves.
            drawLine(ink, at(0.5f, 0.30f), at(0.5f, 0.20f), strokeWidth = unit(0.03f), cap = StrokeCap.Round)
            drawOval(blush, topLeft = at(0.41f, 0.155f), size = Size(unit(0.09f), unit(0.055f)))
            drawOval(blush, topLeft = at(0.50f, 0.155f), size = Size(unit(0.09f), unit(0.055f)))
        }
        4 -> {
            // A bow: two wings and a knot.
            val bow = Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.235f)
                lineTo(size.width * 0.38f, size.height * 0.175f)
                lineTo(size.width * 0.38f, size.height * 0.295f)
                close()
                moveTo(size.width * 0.5f, size.height * 0.235f)
                lineTo(size.width * 0.62f, size.height * 0.175f)
                lineTo(size.width * 0.62f, size.height * 0.295f)
                close()
            }
            drawPath(bow, blush)
            drawCircle(ink, radius = unit(0.025f), center = at(0.5f, 0.235f))
        }
        else -> Unit
    }
}

/** Extras that sit over the face. */
private fun DrawScope.drawExtraFront(kind: Int, ink: Color, blush: Color) {
    when (Math.floorMod(kind, KodaAvatar.EXTRAS)) {
        2 -> {
            // A sparkle: a four-point star up and to the side.
            val cx = size.width * 0.74f
            val cy = size.height * 0.27f
            val long = unit(0.075f)
            val short = unit(0.022f)
            val star = Path().apply {
                moveTo(cx, cy - long)
                lineTo(cx + short, cy - short)
                lineTo(cx + long, cy)
                lineTo(cx + short, cy + short)
                lineTo(cx, cy + long)
                lineTo(cx - short, cy + short)
                lineTo(cx - long, cy)
                lineTo(cx - short, cy - short)
                close()
            }
            drawPath(star, blush)
        }
        5 -> {
            // Round glasses.
            drawCircle(ink, radius = unit(0.085f), center = at(EYE_LEFT, EYE_Y), style = line(0.025f))
            drawCircle(ink, radius = unit(0.085f), center = at(EYE_RIGHT, EYE_Y), style = line(0.025f))
            drawLine(ink, at(EYE_LEFT + 0.085f, EYE_Y), at(EYE_RIGHT - 0.085f, EYE_Y), strokeWidth = unit(0.025f))
        }
        else -> Unit
    }
}
