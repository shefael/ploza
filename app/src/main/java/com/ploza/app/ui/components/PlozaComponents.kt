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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.Currency
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.ui.theme.PlozaDimens
import com.ploza.app.ui.theme.PlozaTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PlozaCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PlozaTheme.colors.cardSurface,
    borderColor: Color = PlozaTheme.colors.borderDefault,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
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

@Composable
fun PlozaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlozaDimens.PrimaryActionHeight),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PlozaTheme.colors.accentPrimary,
            contentColor = PlozaTheme.colors.onAccentPrimary,
            disabledContainerColor = PlozaTheme.colors.subtleSurface,
            disabledContentColor = PlozaTheme.colors.textSecondary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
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
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlozaDimens.MinTouchTarget),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PlozaTheme.colors.borderDefault),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tintColor)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = PlozaTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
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
    val colors = PlozaTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.borderDefault, RoundedCornerShape(999.dp))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(Currency.FC, Currency.USD).forEach { currency ->
            val active = currency == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) colors.chipActiveBg else Color.Transparent)
                    .then(
                        if (active) Modifier.border(1.dp, colors.accentPrimary, RoundedCornerShape(999.dp)) else Modifier
                    )
                    .clickable { onSelect(currency) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currency.code,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) colors.chipActiveFg else colors.textSecondary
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
    val colors = PlozaTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.borderDefault, RoundedCornerShape(999.dp))
            .padding(3.dp)
    ) {
        items.forEach { item ->
            val active = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) colors.accentPrimary else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(item),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = if (active) colors.onAccentPrimary else colors.textSecondary,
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
    val (bg, fg) = when (tone) {
        StatusTone.NEUTRAL -> c.subtleSurface to c.textSecondary
        StatusTone.ACCENT -> c.chipActiveBg to c.chipActiveFg
        StatusTone.SUCCESS -> c.successContainer to c.success
        StatusTone.WARNING -> c.warningContainer to c.warning
        StatusTone.ERROR -> c.errorContainer to c.error
        StatusTone.INFO -> c.infoContainer to c.info
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OfflineModeChip(label: String) {
    StatusChip(
        text = label,
        tone = StatusTone.NEUTRAL,
        icon = PlozaIconCatalog.CloudOff
    )
}

@Composable
fun PlozaProgressBar(fraction: Float, isOverflow: Boolean = false) {
    val c = PlozaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(c.borderDefault)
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
                        color = if (active) c.accentPrimary else c.borderDefault,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectKey(key) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vector,
                    contentDescription = key,
                    tint = if (active) c.accentPrimary else c.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Pavé numérique ergonomique à une main (touches >= 60 dp, police claire),
 * enrichi en V2 d'une barre d'opérateurs de calculatrice optionnelle (+, −, ×, =).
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
    val colors = PlozaTheme.colors
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(if (showComma) "," else "", "0", "DEL")
    )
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
                            .background(if (isEq) colors.chipActiveBg else colors.cardSurface)
                            .border(
                                1.dp,
                                if (isEq) colors.accentPrimary else colors.borderDefault,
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
                            color = if (isEq) colors.accentPrimary else colors.textPrimary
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.subtleSurface)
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
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                                    color = colors.textPrimary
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
 * Section 8 & CA-08 : Bannière publicitaire discrète hors des flux de saisie,
 * masquée sans aucun décalage en mode avion ou sans consentement.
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
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.borderDefault, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusChip(text = "Ad", tone = StatusTone.NEUTRAL)
        Spacer(Modifier.width(10.dp))
        Text(
            text = "PLŌZA Partner · Education financière locale",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = PlozaIconCatalog.Info,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp)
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
                "PLŌZA reste 100 % gratuit et hors-ligne grâce au soutien publicitaire non intrusif hors des écrans de saisie."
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
                Icon(icon, null, tint = PlozaTheme.colors.accentPrimary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PlozaTheme.colors.textPrimary)
                Spacer(Modifier.height(2.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = PlozaTheme.colors.textSecondary)
            }
        }
        if (ctaText != null && onCta != null) {
            Spacer(Modifier.height(14.dp))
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
            .clip(RoundedCornerShape(10.dp))
            .background(PlozaTheme.colors.errorContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
