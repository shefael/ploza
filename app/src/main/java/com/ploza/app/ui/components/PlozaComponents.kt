package com.ploza.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.R
import com.ploza.app.data.LocalMediaManager
import com.ploza.app.data.VoiceMemoPlayer
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.Currency
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.ui.theme.PlozaDimens
import com.ploza.app.ui.theme.PlozaTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Emblème officiel PLŌZA ("P.") calibré pour un contraste optimal sur fond clair
 * (#40332E sur #FFFFFF) comme sur fond gris sombre (#F3EFEA sur #252930).
 */
@Composable
fun PlozaLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    glyphPadding: Dp = 9.dp
) {
    val c = PlozaTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(c.logoContainerBg)
            .border(1.dp, c.borderDefault, shape)
            .padding(glyphPadding),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_ploza_logo),
            contentDescription = "PLŌZA",
            tint = c.logoGlyph,
            modifier = Modifier.fillMaxWidth().fillMaxHeight()
        )
    }
}

@Composable
fun PlozaCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PlozaTheme.colors.cardSurface,
    borderColor: Color = PlozaTheme.colors.borderDefault,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Seul bouton utilisant la couleur marron signature (ctaBackground) en mode clair.
 */
@Composable
fun PlozaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val c = PlozaTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlozaDimens.PrimaryActionHeight),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.ctaBackground,
            contentColor = c.onCta,
            disabledContainerColor = c.subtleSurface,
            disabledContentColor = c.textTertiary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlozaOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tintColor: Color = PlozaTheme.colors.textPrimary
) {
    val c = PlozaTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlozaDimens.MinTouchTarget),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.borderDefault),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.cardSurface,
            contentColor = tintColor,
            disabledContentColor = c.textTertiary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlozaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(PlozaDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = PlozaIconCatalog.Back,
                    contentDescription = title,
                    tint = PlozaTheme.colors.textPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
        } else {
            Spacer(Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = PlozaTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = PlozaTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun CurrencySwitch(
    selected: Currency,
    onSelect: (Currency) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val trackShape = RoundedCornerShape(12.dp)
    val itemShape = RoundedCornerShape(9.dp)
    Row(
        modifier = modifier
            .clip(trackShape)
            .background(c.subtleSurface)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(Currency.FC, Currency.USD).forEach { currency ->
            val active = currency == selected
            Box(
                modifier = Modifier
                    .clip(itemShape)
                    .background(if (active) c.segmentActiveBg else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, c.borderDefault, itemShape) else Modifier
                    )
                    .clickable { onSelect(currency) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currency.code,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (active) c.textPrimary else c.textSecondary
                )
            }
        }
    }
}

@Composable
fun <T> SegmentedPillRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val trackShape = RoundedCornerShape(12.dp)
    val itemShape = RoundedCornerShape(9.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(c.subtleSurface)
            .padding(3.dp)
    ) {
        items.forEach { item ->
            val active = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(if (active) c.segmentActiveBg else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, c.borderDefault, itemShape) else Modifier
                    )
                    .clickable { onSelect(item) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(item),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (active) c.textPrimary else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

enum class StatusTone { NEUTRAL, ACCENT, SUCCESS, WARNING, ERROR, INFO }

@Composable
fun StatusChip(
    text: String,
    tone: StatusTone = StatusTone.NEUTRAL,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val c = PlozaTheme.colors
    val (bg, fg, borderCol) = when (tone) {
        StatusTone.NEUTRAL -> Triple(c.subtleSurface, c.textSecondary, Color.Transparent)
        StatusTone.ACCENT -> Triple(c.chipActiveBg, c.chipActiveFg, c.borderStrong)
        StatusTone.SUCCESS -> Triple(c.successContainer, c.success, Color.Transparent)
        StatusTone.WARNING -> Triple(c.warningContainer, c.warning, Color.Transparent)
        StatusTone.ERROR -> Triple(c.errorContainer, c.error, Color.Transparent)
        StatusTone.INFO -> Triple(c.infoContainer, c.info, Color.Transparent)
    }
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(if (borderCol != Color.Transparent) Modifier.border(1.dp, borderCol, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlozaProgressBar(fraction: Float, isOverflow: Boolean = false) {
    val c = PlozaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(c.subtleSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(if (isOverflow) c.success else c.accentChart)
        )
    }
}

/**
 * Sélecteur d'icônes visuel pour les coffres et les catégories personnalisées.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerGrid(
    selectedKey: String,
    onSelectKey: (String) -> Unit
) {
    val c = PlozaTheme.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PlozaIconCatalog.selectableVaultAndCategoryIcons.forEach { (key, vector) ->
            val active = key == selectedKey
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) c.chipActiveBg else c.subtleSurface)
                    .border(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) c.textPrimary else c.borderDefault,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectKey(key) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vector,
                    contentDescription = key,
                    tint = if (active) c.textPrimary else c.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

/**
 * Pavé numérique ergonomique à une main (touches sobres, chiffres tabulaires),
 * avec barre d'opérateurs de calculatrice optionnelle (+, −, ×, =).
 */
@Composable
fun PlozaNumericKeypad(
    onDigit: (String) -> Unit,
    onComma: () -> Unit,
    onBackspace: () -> Unit,
    showComma: Boolean = true,
    showOperators: Boolean = false,
    onOperator: ((String) -> Unit)? = null,
    onEvaluate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(if (showComma) "," else "", "0", "DEL")
    )
    val keyShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showOperators && onOperator != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("+", "−", "×", "=").forEach { op ->
                    val isEq = op == "="
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isEq) c.chipActiveBg else c.cardSurface)
                            .border(
                                1.dp,
                                if (isEq) c.borderStrong else c.borderDefault,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (isEq) onEvaluate?.invoke() else onOperator(op)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = op,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                    }
                }
            }
        }
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(PlozaDimens.KeypadButtonHeight)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(PlozaDimens.KeypadButtonHeight)
                                .clip(keyShape)
                                .background(c.subtleSurface)
                                .then(
                                    if (c.isDark) Modifier.border(1.dp, c.borderDefault, keyShape) else Modifier
                                )
                                .clickable {
                                    when (key) {
                                        "DEL" -> onBackspace()
                                        "," -> onComma()
                                        else -> onDigit(key)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "DEL") {
                                Icon(
                                    imageVector = PlozaIconCatalog.Backspace,
                                    contentDescription = "Backspace",
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bannière partenaire discrète hors des flux de saisie, masquée sans décalage sans consentement.
 */
@Composable
fun NonIntrusiveAdSlot(
    isOfflineOrAirplane: Boolean,
    consentGranted: Boolean,
    modifier: Modifier = Modifier
) {
    if (isOfflineOrAirplane || !consentGranted) return
    val colors = PlozaTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.borderDefault, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusChip(text = "Ad", tone = StatusTone.NEUTRAL)
        Spacer(Modifier.width(10.dp))
        Text(
            text = "PLŌZA Partner · Éducation financière",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = PlozaIconCatalog.Info,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
fun NonIntrusiveInterstitialDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Espace partenaire PLŌZA") },
        text = {
            Text(
                "PLŌZA reste gratuit grâce à un soutien partenaire discret, toujours situé en dehors de vos écrans de saisie."
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Continuer") }
        }
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector = PlozaIconCatalog.EmptyBox,
    ctaText: String? = null,
    onCta: (() -> Unit)? = null
) {
    PlozaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(PlozaTheme.colors.subtleSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = PlozaTheme.colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PlozaTheme.colors.textPrimary)
                Spacer(Modifier.height(3.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = PlozaTheme.colors.textSecondary)
            }
        }
        if (ctaText != null && onCta != null) {
            Spacer(Modifier.height(16.dp))
            PlozaPrimaryButton(text = ctaText, onClick = onCta)
        }
    }
}

@Composable
fun InlineValidationBanner(message: String?) {
    if (message.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PlozaTheme.colors.errorContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = PlozaIconCatalog.Warning,
            contentDescription = null,
            tint = PlozaTheme.colors.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = PlozaTheme.colors.error,
            textAlign = TextAlign.Start
        )
    }
}

/**
 * V3 — Barre de pré-écoute et relecture de mémo vocal :
 * - Bouton Play / Pause avec état temps réel.
 * - Curseur de position (seek) + compteur tabulaire mm:ss / mm:ss.
 * - Suppression sécurisée avec dialogue de confirmation optionnel.
 */
@Composable
fun AudioMemoPlayerBar(
    audioPath: String,
    player: VoiceMemoPlayer,
    strings: PlozaStrings,
    onConfirmDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val initialDuration = remember(audioPath) { LocalMediaManager.readAudioDurationMs(audioPath) }
    var isPlayingThis by remember(audioPath) { mutableStateOf(player.playingPath == audioPath) }
    var currentMs by remember(audioPath) {
        mutableIntStateOf(if (player.activePath == audioPath) player.currentPositionMs else 0)
    }
    var totalMs by remember(audioPath, initialDuration) {
        mutableIntStateOf(
            if (player.activePath == audioPath && player.durationMs > 0) player.durationMs else initialDuration
        )
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(isPlayingThis, audioPath) {
        while (isPlayingThis && player.activePath == audioPath) {
            currentMs = player.currentPositionMs
            val d = player.durationMs
            if (d > 0) totalMs = d
            if (!player.isPlaying) {
                isPlayingThis = false
                break
            }
            delay(100L)
        }
    }

    val safeDuration = totalMs.coerceAtLeast(1)
    val fraction = (currentMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.subtleSurface)
            .border(1.dp, c.borderDefault, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(c.cardSurface)
                .border(1.dp, c.borderDefault, CircleShape)
                .clickable {
                    val nowPlaying = player.togglePlayPause(audioPath) {
                        isPlayingThis = false
                        currentMs = 0
                    }
                    isPlayingThis = nowPlaying
                    if (player.durationMs > 0) totalMs = player.durationMs
                    currentMs = player.currentPositionMs
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlayingThis) PlozaIconCatalog.Pause else PlozaIconCatalog.Play,
                contentDescription = strings.voiceMemoLabel,
                tint = c.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Slider(
                value = fraction,
                onValueChange = { newFrac ->
                    val targetMs = (newFrac * safeDuration).toInt()
                    currentMs = targetMs
                    if (player.activePath == audioPath) {
                        player.seekTo(targetMs)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = c.textPrimary,
                    activeTrackColor = c.textPrimary,
                    inactiveTrackColor = c.borderStrong
                ),
                modifier = Modifier.height(24.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatAudioSeconds(currentMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                Text(
                    text = formatAudioSeconds(totalMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
            }
        }

        if (onConfirmDelete != null) {
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = PlozaIconCatalog.Delete,
                    contentDescription = strings.delete,
                    tint = c.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showDeleteConfirm && onConfirmDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("${strings.delete} · ${strings.voiceMemoLabel}") },
            text = {
                Text(
                    text = "Voulez-vous supprimer définitivement cet enregistrement vocal ?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (player.activePath == audioPath) player.stop()
                    isPlayingThis = false
                    showDeleteConfirm = false
                    onConfirmDelete()
                }) {
                    Text(strings.delete, color = c.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

fun formatAudioSeconds(ms: Int): String {
    val totalSec = (ms.coerceAtLeast(0) + 499) / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

fun formatEpochDay(
    epochDay: Long,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    strings: PlozaStrings? = null
): String {
    if (epochDay == todayEpochDay) return strings?.todayWord ?: "Aujourd'hui"
    if (epochDay == todayEpochDay - 1L) return strings?.yesterdayWord ?: "Hier"
    if (epochDay == todayEpochDay + 1L) return strings?.tomorrowWord ?: "Demain"
    val locale = when (strings?.language) {
        AppLanguage.EN -> Locale.ENGLISH
        AppLanguage.SW -> Locale.forLanguageTag("sw")
        else -> Locale.FRENCH
    }
    return LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
}

private fun isCalcOp(ch: Char): Boolean = ch == '+' || ch == '−' || ch == '-' || ch == '×' || ch == '*'

fun appendOperatorKey(current: String, op: String): String {
    if (current.isEmpty() || current == "0") return current
    val last = current.last()
    if (isCalcOp(last)) return current.dropLast(1) + op
    if (last == ',') return current.dropLast(1) + op
    if (current.length >= 24) return current
    return current + op
}

fun appendNumericKey(current: String, key: String): String {
    val lastSegment = current.takeLastWhile { !isCalcOp(it) }
    val prefix = current.dropLast(lastSegment.length)
    if (key == ",") {
        if (lastSegment.contains(",")) return current
        return if (lastSegment.isEmpty()) "${prefix}0," else "$current,"
    }
    if (prefix.isEmpty() && lastSegment == "0") return key
    if (prefix.isNotEmpty() && lastSegment == "0") return prefix + key
    if (lastSegment.contains(",")) {
        val decimals = lastSegment.substringAfter(",")
        if (decimals.length >= 2) return current
    }
    if (lastSegment.length >= 12 || current.length >= 26) return current
    return current + key
}

fun formatRawNumericInput(raw: String): String {
    if (raw.isEmpty()) return "0"
    if (raw.any(::isCalcOp)) {
        val sb = StringBuilder()
        val seg = StringBuilder()
        fun flushSeg() {
            if (seg.isNotEmpty()) {
                sb.append(formatSingleSegment(seg.toString()))
                seg.clear()
            }
        }
        for (ch in raw) {
            if (isCalcOp(ch)) {
                flushSeg()
                val prettyOp = when (ch) {
                    '-' -> '−'
                    '*' -> '×'
                    else -> ch
                }
                sb.append(" $prettyOp ")
            } else {
                seg.append(ch)
            }
        }
        flushSeg()
        return sb.toString().trim()
    }
    return formatSingleSegment(raw)
}

private fun formatSingleSegment(raw: String): String {
    if (raw.isEmpty()) return "0"
    val hasComma = raw.contains(",")
    val intPart = raw.substringBefore(",").ifEmpty { "0" }
    val decPart = if (hasComma) raw.substringAfter(",") else ""
    val sb = StringBuilder()
    var count = 0
    for (i in intPart.length - 1 downTo 0) {
        if (count > 0 && count % 3 == 0) sb.append(' ')
        sb.append(intPart[i])
        count++
    }
    val grouped = sb.reverse().toString()
    return if (hasComma) "$grouped,$decPart" else grouped
}
