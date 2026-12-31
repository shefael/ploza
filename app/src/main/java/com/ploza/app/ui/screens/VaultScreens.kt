package com.ploza.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.data.PlozaAppState
import com.ploza.app.domain.Currency
import com.ploza.app.domain.DepositRhythm
import com.ploza.app.domain.DurationUnit
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaScheduleEngine
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ScheduleFrequency
import com.ploza.app.domain.ScheduleRule
import com.ploza.app.domain.ValidationResult
import com.ploza.app.domain.Vault
import com.ploza.app.domain.VaultMilestone
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.EmptyStateCard
import com.ploza.app.ui.components.IconPickerGrid
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.PlozaProgressBar
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.components.formatEpochDay
import com.ploza.app.ui.theme.PlozaTheme
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * F04 — Liste des coffres strictement séparée par devise.
 */
@Composable
fun VaultsListScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    onCreateVault: () -> Unit,
    onOpenVault: (String) -> Unit
) {
    val c = PlozaTheme.colors
    var activeCurrency by remember { mutableStateOf(Currency.FC) }
    var showArchived by remember { mutableStateOf(false) }
    val otherCurrency = if (activeCurrency == Currency.USD) Currency.FC else Currency.USD

    val activeVaults = state.vaults.filter {
        it.currency == activeCurrency && (showArchived || !it.isArchived)
    }
    val otherVaults = state.vaults.filter { it.currency == otherCurrency && !it.isArchived }
    val activeTotal = state.vaults
        .filter { it.currency == activeCurrency && !it.isArchived }
        .sumOf { PlozaLedgerEngine.computeVaultBalance(it.id, state.entries) }
    val otherTotal = otherVaults.sumOf { PlozaLedgerEngine.computeVaultBalance(it.id, state.entries) }
    val hasAnyArchived = state.vaults.any { it.currency == activeCurrency && it.isArchived }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.vaultsTitle, style = MaterialTheme.typography.headlineLarge, color = c.textPrimary)
            TextButton(onClick = onCreateVault) {
                Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.newVaultBtn, color = c.accentPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }

        SegmentedPillRow(
            items = listOf(Currency.FC, Currency.USD),
            selected = activeCurrency,
            label = { "${it.code} (${it.isoCode})" },
            onSelect = { activeCurrency = it }
        )

        PlozaCard(backgroundColor = c.subtleSurface) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${strings.reserved} ${activeCurrency.code}",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary
                )
                Text(
                    text = MoneyFormatter.format(activeTotal, activeCurrency),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
            }
        }

        if (activeVaults.isEmpty()) {
            EmptyStateCard(
                title = "0 ${strings.vaultsTitle.lowercase()} (${activeCurrency.code})",
                description = strings.manualCheckboxesNote,
                icon = PlozaIconCatalog.NavVaults,
                ctaText = "+ ${strings.createVaultTitle}",
                onCta = onCreateVault
            )
        } else {
            activeVaults.forEach { vault ->
                val balance = PlozaLedgerEngine.computeVaultBalance(vault.id, state.entries)
                val progress = PlozaLedgerEngine.computeVaultProgress(vault, balance, state.milestones, todayEpochDay)
                PlozaCard(onClick = { onOpenVault(vault.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                PlozaIconCatalog.resolve(vault.iconKey),
                                contentDescription = null,
                                tint = c.accentPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(vault.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        }
                        StatusChip(
                            text = if (vault.isArchived) "Archivé" else vault.currency.code,
                            tone = if (vault.isArchived) StatusTone.WARNING else StatusTone.NEUTRAL
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (vault.targetMinor != null) {
                        Text(
                            text = "${MoneyFormatter.formatBare(progress.currentMinor)} / ${MoneyFormatter.format(vault.targetMinor, vault.currency)} (${progress.percentage} %)",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        PlozaProgressBar(
                            fraction = (progress.percentage / 100f).coerceIn(0f, 1f),
                            isOverflow = progress.overflowMinor > 0L
                        )
                    } else {
                        Text(
                            text = MoneyFormatter.format(progress.currentMinor, vault.currency),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val unitLabel = formatScheduleCadenceLabel(vault.rhythm, vault.scheduleRule, strings)
                        val chip = when {
                            progress.isGoalReached && progress.overflowMinor > 0L ->
                                Triple("${strings.goalReachedTitle} (+${MoneyFormatter.formatBare(progress.overflowMinor)})", StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                            progress.isGoalReached ->
                                Triple(strings.goalReachedTitle, StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                            progress.missedCount > 0 ->
                                Triple("${progress.missedCount} manquée(s) → ${MoneyFormatter.format(progress.recalculatedPerRhythmMinor, vault.currency)} / $unitLabel", StatusTone.WARNING, PlozaIconCatalog.Warning)
                            vault.targetMinor == null ->
                                Triple("Réserve libre", StatusTone.NEUTRAL, null)
                            else ->
                                Triple("${MoneyFormatter.format(progress.plannedPerRhythmMinor, vault.currency)} / $unitLabel", StatusTone.ACCENT, null)
                        }
                        StatusChip(text = chip.first, tone = chip.second, icon = chip.third)
                        Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                    }
                }
            }
        }

        if (hasAnyArchived) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showArchived = !showArchived }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.showArchivedToggle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Switch(
                    checked = showArchived,
                    onCheckedChange = { showArchived = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                )
            }
        }

        PlozaCard(onClick = { activeCurrency = otherCurrency }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.vaultsTitle} ${otherCurrency.code} (${otherVaults.size}) · ${MoneyFormatter.format(otherTotal, otherCurrency)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

internal fun durationUnitLabel(unit: DurationUnit): String = when (unit) {
    DurationUnit.DAYS -> "Jours"
    DurationUnit.WEEKS -> "Semaines"
    DurationUnit.MONTHS -> "Mois"
    DurationUnit.YEARS -> "Ans"
}

internal fun dayOfWeekShortLabel(isoDow: Int): String = when (isoDow) {
    1 -> "Lun"
    2 -> "Mar"
    3 -> "Mer"
    4 -> "Jeu"
    5 -> "Ven"
    6 -> "Sam"
    7 -> "Dim"
    else -> "Lun"
}

internal fun formatScheduleCadenceLabel(
    fallbackRhythm: DepositRhythm,
    rule: ScheduleRule?,
    strings: PlozaStrings
): String {
    if (rule == null) return strings.rhythmUnit(fallbackRhythm)
    if (rule.occurrencesPerDay > 1) return "dépôt (${rule.occurrencesPerDay}x/j)"
    return when (rule.frequency) {
        ScheduleFrequency.DAILY -> strings.rhythmUnit(DepositRhythm.DAILY)
        ScheduleFrequency.WEEKLY_DAYS -> {
            if (rule.daysOfWeek.size > 1) {
                rule.daysOfWeek.joinToString("+") { dayOfWeekShortLabel(it) }
            } else strings.rhythmUnit(DepositRhythm.WEEKLY)
        }
        ScheduleFrequency.MONTHLY_DATE -> strings.rhythmUnit(DepositRhythm.MONTHLY)
        ScheduleFrequency.MONTHLY_WEEKDAYS -> {
            val days = rule.daysOfWeek.joinToString("+") { dayOfWeekShortLabel(it) }
            if (rule.monthlyWeekOrdinals.isEmpty()) "$days/mois" else "${rule.monthlyWeekOrdinals.size} $days/mois"
        }
    }
}

internal enum class DurationSelectionMode { DURATION, CALENDAR }
internal enum class VaultRhythmTab { DAILY, WEEKLY, MONTHLY }
internal enum class MonthlyScheduleMode { BY_DATE, BY_WEEKDAY }

internal fun maxDurationForUnit(unit: DurationUnit): Int = when (unit) {
    DurationUnit.DAYS -> PlozaScheduleEngine.MAX_HORIZON_DAYS.toInt()
    DurationUnit.WEEKS -> 522
    DurationUnit.MONTHS -> 120
    DurationUnit.YEARS -> PlozaScheduleEngine.MAX_HORIZON_YEARS.toInt()
}

internal fun epochDayToUtcMillis(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun utcMillisToEpochDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()

internal fun formatHumanDuration(startEpochDay: Long, endEpochDay: Long): String {
    if (endEpochDay <= startEpochDay) return "0 jour"
    val start = LocalDate.ofEpochDay(startEpochDay)
    val end = LocalDate.ofEpochDay(endEpochDay)
    val period = Period.between(start, end)
    val parts = buildList {
        if (period.years > 0) add(if (period.years == 1) "1 an" else "${period.years} ans")
        if (period.months > 0) add("${period.months} mois")
        if (period.days > 0) add(if (period.days == 1) "1 jour" else "${period.days} jours")
    }
    return if (parts.isEmpty()) "0 jour" else parts.joinToString(" et ")
}

@Composable
private fun StepperNumberField(
    valueText: String,
    onValueTextChange: (String) -> Unit,
    label: String,
    minValue: Int,
    maxValue: Int,
    suffixLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val currentInt = valueText.toIntOrNull()
    val canDec = (currentInt ?: minValue) > minValue
    val canInc = (currentInt ?: minValue) < maxValue

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canDec) c.subtleSurface else c.subtleSurface.copy(alpha = 0.5f))
                .border(1.dp, c.borderDefault, RoundedCornerShape(12.dp))
                .clickable(enabled = canDec) {
                    val next = ((currentInt ?: minValue) - 1).coerceIn(minValue, maxValue)
                    onValueTextChange(next.toString())
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canDec) c.textPrimary else c.textTertiary
            )
        }

        OutlinedTextField(
            value = valueText,
            onValueChange = { raw ->
                val digits = raw.filter(Char::isDigit).take(4)
                if (digits.isEmpty()) {
                    onValueTextChange("")
                } else {
                    val clamped = digits.toIntOrNull()?.coerceAtMost(maxValue) ?: maxValue
                    onValueTextChange(clamped.toString())
                }
            },
            label = { Text(label) },
            suffix = suffixLabel?.let { s -> { Text(s, color = c.textSecondary) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canInc) c.subtleSurface else c.subtleSurface.copy(alpha = 0.5f))
                .border(1.dp, c.borderDefault, RoundedCornerShape(12.dp))
                .clickable(enabled = canInc) {
                    val next = ((currentInt ?: (minValue - 1)) + 1).coerceIn(minValue, maxValue)
                    onValueTextChange(next.toString())
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canInc) c.textPrimary else c.textTertiary
            )
        }
    }
}

@Composable
private fun WeekdaySelectorRow(
    selectedDays: List<Int>,
    onToggleDay: (Int) -> Unit
) {
    val c = PlozaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        (1..7).forEach { dow ->
            val active = dow in selectedDays
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) c.chipActiveBg else c.subtleSurface)
                    .border(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) c.accentPrimary else c.borderDefault,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onToggleDay(dow) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayOfWeekShortLabel(dow),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (active) c.chipActiveFg else c.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlozaCalendarDatePickerDialog(
    initialEpochDay: Long,
    minEpochDay: Long,
    maxEpochDay: Long,
    confirmLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val safeInitial = initialEpochDay.coerceIn(minEpochDay, maxEpochDay)
    val minMillis = remember(minEpochDay) { epochDayToUtcMillis(minEpochDay) }
    val maxMillis = remember(maxEpochDay) { epochDayToUtcMillis(maxEpochDay) }
    val minYear = remember(minEpochDay) { LocalDate.ofEpochDay(minEpochDay).year }
    val maxYear = remember(maxEpochDay) { LocalDate.ofEpochDay(maxEpochDay).year }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = epochDayToUtcMillis(safeInitial),
        yearRange = minYear..maxYear,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis in minMillis..maxMillis
            }

            override fun isSelectableYear(year: Int): Boolean {
                return year in minYear..maxYear
            }
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedMillis = datePickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        onConfirm(utcMillisToEpochDay(selectedMillis).coerceIn(minEpochDay, maxEpochDay))
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel)
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@Composable
private fun PlozaDepositCalendarPreviewDialog(
    startEpochDay: Long,
    deadlineEpochDay: Long,
    eligibleEpochDays: List<Long>,
    occurrencesPerDay: Int,
    perDepositMinor: Long?,
    currency: Currency,
    strings: PlozaStrings,
    onDismiss: () -> Unit
) {
    val c = PlozaTheme.colors
    val eligibleSet = remember(eligibleEpochDays) { eligibleEpochDays.toSet() }
    val startYm = remember(startEpochDay) { YearMonth.from(LocalDate.ofEpochDay(startEpochDay)) }
    val endYm = remember(deadlineEpochDay) { YearMonth.from(LocalDate.ofEpochDay(deadlineEpochDay)) }
    var visibleYm by remember(startYm) { mutableStateOf(startYm) }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH) }

    val depositsInVisibleMonth = remember(visibleYm, eligibleEpochDays) {
        eligibleEpochDays.count { epoch ->
            val d = LocalDate.ofEpochDay(epoch)
            d.year == visibleYm.year && d.monthValue == visibleYm.monthValue
        } * occurrencesPerDay
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calendrier des dépôts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { if (visibleYm.isAfter(startYm)) visibleYm = visibleYm.minusMonths(1) },
                        enabled = visibleYm.isAfter(startYm)
                    ) { Text("‹ Préc.") }

                    Text(
                        text = visibleYm.format(monthFormatter).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )

                    TextButton(
                        onClick = { if (visibleYm.isBefore(endYm)) visibleYm = visibleYm.plusMonths(1) },
                        enabled = visibleYm.isBefore(endYm)
                    ) { Text("Suiv. ›") }
                }

                // En-tête jours de la semaine (Lun -> Dim)
                Row(modifier = Modifier.fillMaxWidth()) {
                    (1..7).forEach { dow ->
                        Text(
                            text = dayOfWeekShortLabel(dow).take(2),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val firstDayOffset = visibleYm.atDay(1).dayOfWeek.value - 1
                val daysInMonth = visibleYm.lengthOfMonth()
                val totalCells = firstDayOffset + daysInMonth
                val rows = (totalCells + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = r * 7 + col
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val epoch = visibleYm.atDay(dayNum).toEpochDay()
                                    val isDepositDay = epoch in eligibleSet
                                    val isTargetDay = epoch == deadlineEpochDay
                                    val isInRange = epoch in startEpochDay..deadlineEpochDay
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isDepositDay -> c.accentPrimary
                                                    isTargetDay -> c.subtleSurface
                                                    else -> c.cardSurface
                                                }
                                            )
                                            .then(
                                                if (isTargetDay && !isDepositDay) {
                                                    Modifier.border(1.5.dp, c.accentPrimary, CircleShape)
                                                } else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (isDepositDay || isTargetDay) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = when {
                                                isDepositDay -> c.onCta
                                                isInRange -> c.textPrimary
                                                else -> c.textTertiary
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = c.borderDefault)
                Text(
                    text = "$depositsInVisibleMonth dépôt(s) ce mois · ${eligibleEpochDays.size * occurrencesPerDay} au total",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                if (perDepositMinor != null) {
                    Text(
                        text = "Montant estimé : ${MoneyFormatter.format(perDepositMinor, currency)} / dépôt",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

/**
 * V3.2 — Création d'un coffre avec liberté totale sur le calendrier (date de début, durée libre
 * avec +/- ou saisie directe jusqu'à 10 ans, sélecteur de date calendrier Material 3, intervalle
 * personnalisable et aperçu calendaire des jours de dépôt).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultCreateScreen(
    strings: PlozaStrings,
    todayEpochDay: Long,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        currency: Currency,
        targetMinor: Long?,
        deadlineEpochDay: Long?,
        rhythm: DepositRhythm,
        iconKey: String,
        scheduleRule: ScheduleRule?,
        startEpochDay: Long
    ) -> ValidationResult
) {
    val c = PlozaTheme.colors
    val maxHorizonEpoch = remember(todayEpochDay) {
        LocalDate.ofEpochDay(todayEpochDay).plusYears(PlozaScheduleEngine.MAX_HORIZON_YEARS).toEpochDay()
    }

    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("savings") }
    var currency by remember { mutableStateOf(Currency.FC) }
    var withTarget by remember { mutableStateOf(true) }
    var targetText by remember { mutableStateOf("") }

    // Date de début (libre, par défaut aujourd'hui)
    var startEpochDay by remember { mutableLongStateOf(todayEpochDay) }
    val startDate = remember(startEpochDay) { LocalDate.ofEpochDay(startEpochDay) }

    // Mode durée libre vs calendrier direct (synchronisés)
    var durationMode by remember { mutableStateOf(DurationSelectionMode.DURATION) }
    var durationUnit by remember { mutableStateOf(DurationUnit.MONTHS) }
    var durationValueText by remember { mutableStateOf("5") }
    var customDeadlineEpochDay by remember {
        mutableLongStateOf(PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, 5, DurationUnit.MONTHS))
    }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showTargetDatePicker by remember { mutableStateOf(false) }
    var showCalendarPreview by remember { mutableStateOf(false) }

    // Règle de récurrence libre (Jour / Semaine / Mois + intervalle + jours précis)
    var rhythmTab by remember { mutableStateOf(VaultRhythmTab.WEEKLY) }
    var monthlyMode by remember { mutableStateOf(MonthlyScheduleMode.BY_DATE) }
    var intervalText by remember { mutableStateOf("1") }
    var occurrencesPerDay by remember { mutableIntStateOf(1) }
    val selectedDaysOfWeek = remember { mutableStateListOf(LocalDate.ofEpochDay(todayEpochDay).dayOfWeek.value) }
    var anchorDayOfMonthText by remember { mutableStateOf(LocalDate.ofEpochDay(todayEpochDay).dayOfMonth.toString()) }
    var showDayOfMonthGrid by remember { mutableStateOf(false) }
    val selectedMonthlyOrdinals = remember { mutableStateListOf<Int>() }

    var errorMsg by remember { mutableStateOf<String?>(null) }

    val targetMinor = if (withTarget) MoneyFormatter.parseToMinor(targetText) else null
    val parsedDuration = durationValueText.toIntOrNull()?.takeIf { it > 0 }
    val maxDeadlineForStart = remember(startEpochDay) {
        LocalDate.ofEpochDay(startEpochDay).plusYears(PlozaScheduleEngine.MAX_HORIZON_YEARS).toEpochDay()
    }

    val deadlineEpoch: Long? = if (!withTarget) {
        null
    } else when (durationMode) {
        DurationSelectionMode.DURATION -> parsedDuration?.let {
            PlozaScheduleEngine.computeDeadlineEpochDay(startEpochDay, it, durationUnit)
        }
        DurationSelectionMode.CALENDAR -> customDeadlineEpochDay.coerceIn(startEpochDay + 1L, maxDeadlineForStart)
    }

    val frequency = when (rhythmTab) {
        VaultRhythmTab.DAILY -> ScheduleFrequency.DAILY
        VaultRhythmTab.WEEKLY -> ScheduleFrequency.WEEKLY_DAYS
        VaultRhythmTab.MONTHLY -> when (monthlyMode) {
            MonthlyScheduleMode.BY_DATE -> ScheduleFrequency.MONTHLY_DATE
            MonthlyScheduleMode.BY_WEEKDAY -> ScheduleFrequency.MONTHLY_WEEKDAYS
        }
    }

    val mappedRhythm = when (rhythmTab) {
        VaultRhythmTab.DAILY -> DepositRhythm.DAILY
        VaultRhythmTab.WEEKLY -> DepositRhythm.WEEKLY
        VaultRhythmTab.MONTHLY -> DepositRhythm.MONTHLY
    }

    val parsedInterval = intervalText.toIntOrNull()?.coerceIn(1, 30) ?: 1

    val scheduleRule = remember(
        withTarget,
        frequency,
        parsedInterval,
        occurrencesPerDay,
        selectedDaysOfWeek.toList(),
        anchorDayOfMonthText,
        selectedMonthlyOrdinals.toList(),
        startEpochDay
    ) {
        if (!withTarget) null
        else PlozaScheduleEngine.normalizeRule(
            ScheduleRule(
                frequency = frequency,
                interval = parsedInterval,
                occurrencesPerDay = occurrencesPerDay,
                daysOfWeek = selectedDaysOfWeek.toList(),
                anchorDayOfMonth = anchorDayOfMonthText.toIntOrNull()?.coerceIn(1, 31) ?: startDate.dayOfMonth,
                monthlyWeekOrdinals = selectedMonthlyOrdinals.toList()
            ),
            startEpochDay
        )
    }

    val eligibleDays = remember(startEpochDay, deadlineEpoch, scheduleRule) {
        if (deadlineEpoch != null && scheduleRule != null) {
            PlozaScheduleEngine.generateEligibleEpochDays(startEpochDay, deadlineEpoch, scheduleRule)
        } else emptyList()
    }
    val totalOccurrences = remember(eligibleDays, scheduleRule) {
        if (scheduleRule != null && eligibleDays.isNotEmpty()) {
            (eligibleDays.size * scheduleRule.occurrencesPerDay).coerceAtLeast(1)
        } else null
    }
    val previewRhythm = remember(targetMinor, deadlineEpoch, startEpochDay, mappedRhythm, scheduleRule) {
        PlozaLedgerEngine.previewRequiredRhythmMinor(
            targetMinor = targetMinor,
            deadlineEpochDay = deadlineEpoch,
            startEpochDay = startEpochDay,
            rhythm = mappedRhythm,
            scheduleRule = scheduleRule
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.createVaultTitle,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlozaCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text(strings.vaultNameMandatory) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                IconPickerGrid(selectedKey = iconKey, onSelectKey = { iconKey = it })
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.vaultCurrencyLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    CurrencySwitch(selected = currency, onSelect = { currency = it })
                }
            }

            PlozaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(strings.vaultWithGoal, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(strings.vaultNoGoalHint, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    }
                    Switch(
                        checked = withTarget,
                        onCheckedChange = { withTarget = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }

                if (withTarget) {
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("${strings.targetAmountLabel} (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Durée & Calendrier (libre jusqu'à 10 ans)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))

                    // Date de début cliquable
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.subtleSurface)
                            .border(1.dp, c.borderDefault, RoundedCornerShape(12.dp))
                            .clickable { showStartDatePicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                PlozaIconCatalog.CalendarDay,
                                contentDescription = null,
                                tint = c.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Date de début", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                Text(
                                    text = formatEpochDay(startEpochDay, todayEpochDay, strings),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary
                                )
                            }
                        }
                        Text("Modifier", style = MaterialTheme.typography.labelLarge, color = c.accentPrimary)
                    }

                    Spacer(Modifier.height(10.dp))
                    SegmentedPillRow(
                        items = DurationSelectionMode.entries,
                        selected = durationMode,
                        label = { mode ->
                            when (mode) {
                                DurationSelectionMode.DURATION -> "Par durée"
                                DurationSelectionMode.CALENDAR -> "Sur le calendrier"
                            }
                        },
                        onSelect = { newMode ->
                            if (newMode == DurationSelectionMode.CALENDAR && deadlineEpoch != null) {
                                customDeadlineEpochDay = deadlineEpoch
                            }
                            durationMode = newMode
                        }
                    )

                    Spacer(Modifier.height(10.dp))
                    if (durationMode == DurationSelectionMode.DURATION) {
                        SegmentedPillRow(
                            items = DurationUnit.entries,
                            selected = durationUnit,
                            label = ::durationUnitLabel,
                            onSelect = { newUnit ->
                                durationUnit = newUnit
                                val cur = durationValueText.toIntOrNull()
                                val maxForUnit = maxDurationForUnit(newUnit)
                                if (cur == null || cur <= 0 || cur > maxForUnit) {
                                    durationValueText = when (newUnit) {
                                        DurationUnit.DAYS -> "30"
                                        DurationUnit.WEEKS -> "12"
                                        DurationUnit.MONTHS -> "5"
                                        DurationUnit.YEARS -> "1"
                                    }
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        StepperNumberField(
                            valueText = durationValueText,
                            onValueTextChange = { newVal ->
                                durationValueText = newVal
                                newVal.toIntOrNull()?.takeIf { it > 0 }?.let { n ->
                                    customDeadlineEpochDay = PlozaScheduleEngine.computeDeadlineEpochDay(
                                        startEpochDay,
                                        n,
                                        durationUnit
                                    )
                                }
                            },
                            label = "Nombre libre de ${durationUnitLabel(durationUnit).lowercase()}",
                            minValue = 1,
                            maxValue = maxDurationForUnit(durationUnit),
                            suffixLabel = durationUnitLabel(durationUnit).lowercase()
                        )
                    } else {
                        val effectiveTarget = deadlineEpoch ?: (startEpochDay + 30L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleSurface)
                                .border(1.dp, c.accentPrimary, RoundedCornerShape(12.dp))
                                .clickable { showTargetDatePicker = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    PlozaIconCatalog.NavPlanning,
                                    contentDescription = null,
                                    tint = c.accentPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Date cible choisie", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                    Text(
                                        text = formatEpochDay(effectiveTarget, todayEpochDay, strings),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = c.textPrimary
                                    )
                                    Text(
                                        text = "Durée : ${formatHumanDuration(startEpochDay, effectiveTarget)} (${effectiveTarget - startEpochDay} jours)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.textSecondary
                                    )
                                }
                            }
                            Text("Calendrier", style = MaterialTheme.typography.labelLarge, color = c.accentPrimary)
                        }
                    }

                    if (deadlineEpoch != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Fin : ${formatEpochDay(deadlineEpoch, todayEpochDay, strings)} · ${formatHumanDuration(startEpochDay, deadlineEpoch)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (durationMode == DurationSelectionMode.DURATION) {
                                TextButton(
                                    onClick = {
                                        customDeadlineEpochDay = deadlineEpoch
                                        durationMode = DurationSelectionMode.CALENDAR
                                        showTargetDatePicker = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        PlozaIconCatalog.NavPlanning,
                                        contentDescription = null,
                                        tint = c.accentPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Calendrier", color = c.accentPrimary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (withTarget) {
                PlozaCard {
                    Text(strings.depositRhythmLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedPillRow(
                        items = VaultRhythmTab.entries,
                        selected = rhythmTab,
                        label = { tab ->
                            when (tab) {
                                VaultRhythmTab.DAILY -> "Jour"
                                VaultRhythmTab.WEEKLY -> "Semaine"
                                VaultRhythmTab.MONTHLY -> "Mois"
                            }
                        },
                        onSelect = { tab ->
                            rhythmTab = tab
                            if (tab != VaultRhythmTab.DAILY && selectedDaysOfWeek.isEmpty()) {
                                selectedDaysOfWeek.add(startDate.dayOfWeek.value)
                            }
                        }
                    )

                    Spacer(Modifier.height(12.dp))
                    val intervalUnitWord = when (rhythmTab) {
                        VaultRhythmTab.DAILY -> if (parsedInterval == 1) "jour" else "jours"
                        VaultRhythmTab.WEEKLY -> if (parsedInterval == 1) "semaine" else "semaines"
                        VaultRhythmTab.MONTHLY -> "mois"
                    }
                    StepperNumberField(
                        valueText = intervalText,
                        onValueTextChange = { intervalText = it },
                        label = "Fréquence (tous les N $intervalUnitWord)",
                        minValue = 1,
                        maxValue = 30,
                        suffixLabel = intervalUnitWord
                    )

                    if (rhythmTab == VaultRhythmTab.WEEKLY) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Choisissez vos jours de la semaine",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        WeekdaySelectorRow(
                            selectedDays = selectedDaysOfWeek,
                            onToggleDay = { dow ->
                                if (dow in selectedDaysOfWeek) {
                                    if (selectedDaysOfWeek.size > 1) selectedDaysOfWeek.remove(dow)
                                } else {
                                    selectedDaysOfWeek.add(dow)
                                }
                            }
                        )
                    }

                    if (rhythmTab == VaultRhythmTab.MONTHLY) {
                        Spacer(Modifier.height(12.dp))
                        SegmentedPillRow(
                            items = MonthlyScheduleMode.entries,
                            selected = monthlyMode,
                            label = { mode ->
                                when (mode) {
                                    MonthlyScheduleMode.BY_DATE -> "Par date (1–31)"
                                    MonthlyScheduleMode.BY_WEEKDAY -> "Par jour (Lun–Dim)"
                                }
                            },
                            onSelect = { monthlyMode = it }
                        )

                        if (monthlyMode == MonthlyScheduleMode.BY_DATE) {
                            Spacer(Modifier.height(10.dp))
                            StepperNumberField(
                                valueText = anchorDayOfMonthText,
                                onValueTextChange = { anchorDayOfMonthText = it },
                                label = "Jour du mois (1 à 31 · ajusté auto fév/30)",
                                minValue = 1,
                                maxValue = 31
                            )
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = { showDayOfMonthGrid = !showDayOfMonthGrid },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = if (showDayOfMonthGrid) "Masquer la grille des jours" else "Choisir sur la grille (1–31)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.accentPrimary
                                )
                            }
                            if (showDayOfMonthGrid) {
                                Spacer(Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (1..31).forEach { dayNum ->
                                        val active = anchorDayOfMonthText.toIntOrNull() == dayNum
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (active) c.chipActiveBg else c.subtleSurface)
                                                .border(
                                                    1.dp,
                                                    if (active) c.accentPrimary else c.borderDefault,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { anchorDayOfMonthText = dayNum.toString() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (active) c.chipActiveFg else c.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Jours de la semaine dans le mois",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            WeekdaySelectorRow(
                                selectedDays = selectedDaysOfWeek,
                                onToggleDay = { dow ->
                                    if (dow in selectedDaysOfWeek) {
                                        if (selectedDaysOfWeek.size > 1) selectedDaysOfWeek.remove(dow)
                                    } else {
                                        selectedDaysOfWeek.add(dow)
                                    }
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Semaines du mois (vide = toutes)",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusChip(
                                    text = "Toutes",
                                    tone = if (selectedMonthlyOrdinals.isEmpty()) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    onClick = { selectedMonthlyOrdinals.clear() }
                                )
                                listOf(1, 2, 3, 4).forEach { ord ->
                                    val active = ord in selectedMonthlyOrdinals
                                    StatusChip(
                                        text = if (ord == 1) "1er" else "${ord}e",
                                        tone = if (active) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                        onClick = {
                                            if (active) selectedMonthlyOrdinals.remove(ord)
                                            else selectedMonthlyOrdinals.add(ord)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Dépôts par jour éligible",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4, 5).forEach { perDay ->
                            StatusChip(
                                text = "${perDay}x / jour",
                                tone = if (occurrencesPerDay == perDay) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { occurrencesPerDay = perDay }
                            )
                        }
                    }
                }

                if (deadlineEpoch != null && totalOccurrences != null) {
                    PlozaCard(backgroundColor = c.subtleSurface, borderColor = c.borderStrong) {
                        Text(
                            text = "${strings.requiredRhythmPreview} · $totalOccurrences dépôt(s) au total",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        if (previewRhythm != null) {
                            Text(
                                text = "${MoneyFormatter.format(previewRhythm, currency)} / ${formatScheduleCadenceLabel(mappedRhythm, scheduleRule, strings)}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = c.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        if (eligibleDays.isNotEmpty()) {
                            val firstDates = eligibleDays.take(3).joinToString(" · ") {
                                formatEpochDay(it, todayEpochDay, strings)
                            }
                            Text(
                                text = "Premiers dépôts : $firstDates${if (eligibleDays.size > 3) " …" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            PlozaOutlineButton(
                                text = "Voir le calendrier des dépôts",
                                icon = PlozaIconCatalog.NavPlanning,
                                onClick = { showCalendarPreview = true }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.manualCheckboxesNote,
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                    }
                }
            }

            InlineValidationBanner(errorMsg)

            PlozaPrimaryButton(
                text = strings.createVaultTitle,
                onClick = {
                    val res = onCreate(
                        name,
                        currency,
                        targetMinor,
                        deadlineEpoch,
                        mappedRhythm,
                        iconKey,
                        scheduleRule,
                        startEpochDay
                    )
                    if (res.isValid) onBack() else errorMsg = res.errorMessage
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showStartDatePicker) {
        PlozaCalendarDatePickerDialog(
            initialEpochDay = startEpochDay,
            minEpochDay = todayEpochDay,
            maxEpochDay = maxHorizonEpoch,
            confirmLabel = strings.confirm,
            cancelLabel = strings.cancel,
            onDismiss = { showStartDatePicker = false },
            onConfirm = { pickedStart ->
                startEpochDay = pickedStart
                val pickedDate = LocalDate.ofEpochDay(pickedStart)
                if (durationMode == DurationSelectionMode.CALENDAR && customDeadlineEpochDay <= pickedStart) {
                    customDeadlineEpochDay = PlozaScheduleEngine.computeDeadlineEpochDay(
                        pickedStart,
                        1,
                        DurationUnit.MONTHS
                    )
                }
                if (anchorDayOfMonthText.isBlank()) {
                    anchorDayOfMonthText = pickedDate.dayOfMonth.toString()
                }
                showStartDatePicker = false
            }
        )
    }

    if (showTargetDatePicker) {
        PlozaCalendarDatePickerDialog(
            initialEpochDay = deadlineEpoch ?: (startEpochDay + 30L),
            minEpochDay = startEpochDay + 1L,
            maxEpochDay = maxDeadlineForStart,
            confirmLabel = strings.confirm,
            cancelLabel = strings.cancel,
            onDismiss = { showTargetDatePicker = false },
            onConfirm = { pickedEnd ->
                customDeadlineEpochDay = pickedEnd
                durationMode = DurationSelectionMode.CALENDAR
                showTargetDatePicker = false
            }
        )
    }

    if (showCalendarPreview && deadlineEpoch != null && eligibleDays.isNotEmpty()) {
        PlozaDepositCalendarPreviewDialog(
            startEpochDay = startEpochDay,
            deadlineEpochDay = deadlineEpoch,
            eligibleEpochDays = eligibleDays,
            occurrencesPerDay = scheduleRule?.occurrencesPerDay ?: 1,
            perDepositMinor = previewRhythm,
            currency = currency,
            strings = strings,
            onDismiss = { showCalendarPreview = false }
        )
    }
}

/**
 * F04.3 à F04.8 + V3 : Vue complète d'un coffre propulsée par LazyColumn pour rester fluide
 * sur des coffres multi-annuels et un long historique d'écritures.
 */
@Composable
fun VaultDetailScreen(
    vault: Vault,
    allVaults: List<Vault>,
    entries: List<LedgerEntry>,
    milestones: List<VaultMilestone>,
    strings: PlozaStrings,
    todayEpochDay: Long,
    onBack: () -> Unit,
    onCheckMilestone: (VaultMilestone, Long) -> ValidationResult,
    onDeposit: (Long, Boolean, String) -> ValidationResult,
    onWithdraw: (Long, Boolean, String) -> ValidationResult,
    onTransferToVault: (Vault, Long, String) -> ValidationResult,
    onReverseEntry: (LedgerEntry) -> ValidationResult,
    onUpdateVault: (String, Long?, Long?, DepositRhythm, ScheduleRule?) -> ValidationResult,
    onSetArchived: (Boolean) -> Unit,
    onDeleteVault: (Boolean) -> ValidationResult = { ValidationResult.ok() }
) {
    val c = PlozaTheme.colors
    val vaultEntries = remember(entries, vault.id) { entries.filter { it.vaultId == vault.id } }
    val balance = remember(entries, vault.id) { PlozaLedgerEngine.computeVaultBalance(vault.id, entries) }
    val progress = remember(vault, balance, milestones, todayEpochDay) {
        PlozaLedgerEngine.computeVaultProgress(vault, balance, milestones, todayEpochDay)
    }
    val vaultMilestones = remember(milestones, vault.id) {
        milestones.filter { it.vaultId == vault.id }.sortedBy { it.sequenceIndex }
    }
    val peerVaults = remember(allVaults, vault.id, vault.currency) {
        allVaults.filter { it.currency == vault.currency && it.id != vault.id && !it.isArchived }
    }

    var checkingMilestone by remember { mutableStateOf<VaultMilestone?>(null) }
    var showAllMilestones by remember { mutableStateOf(false) }
    var showDepositDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showGuidedPurchaseDialog by remember { mutableStateOf(false) }
    var showDeleteVaultDialog by remember { mutableStateOf(false) }
    var deleteVaultErr by remember { mutableStateOf<String?>(null) }

    val cadenceUnit = formatScheduleCadenceLabel(vault.rhythm, vault.scheduleRule, strings)
    val displayedMilestones = remember(vaultMilestones, showAllMilestones) {
        if (showAllMilestones || vaultMilestones.size <= 24) vaultMilestones
        else {
            // Montre prioritairement les échéances non cochées + les dernières cochées
            val unchecked = vaultMilestones.filter { it.status != MilestoneStatus.CHECKED }.take(18)
            val recentChecked = vaultMilestones.filter { it.status == MilestoneStatus.CHECKED }.takeLast(6)
            (recentChecked + unchecked).sortedBy { it.sequenceIndex }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = vault.name,
            subtitle = "${vault.currency.code} (${vault.currency.isoCode})",
            onBack = onBack,
            trailing = {
                Row {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(PlozaIconCatalog.Edit, strings.edit, tint = c.textPrimary)
                    }
                    IconButton(onClick = { onSetArchived(!vault.isArchived) }) {
                        Icon(
                            if (vault.isArchived) PlozaIconCatalog.Unarchive else PlozaIconCatalog.Archive,
                            if (vault.isArchived) strings.unarchiveVaultBtn else strings.archiveVaultBtn,
                            tint = c.textPrimary
                        )
                    }
                    IconButton(onClick = { deleteVaultErr = null; showDeleteVaultDialog = true }) {
                        Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary_card") {
                PlozaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (vault.targetMinor != null) {
                                "${MoneyFormatter.formatBare(balance)} / ${MoneyFormatter.format(vault.targetMinor, vault.currency)}"
                            } else {
                                MoneyFormatter.format(balance, vault.currency)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.textPrimary
                        )
                        if (vault.targetMinor != null) {
                            StatusChip(
                                text = "${progress.percentage} %",
                                tone = if (progress.isGoalReached) StatusTone.SUCCESS else StatusTone.ACCENT
                            )
                        }
                    }
                    if (vault.targetMinor != null) {
                        Spacer(Modifier.height(10.dp))
                        PlozaProgressBar(
                            fraction = (progress.percentage / 100f).coerceIn(0f, 1f),
                            isOverflow = progress.overflowMinor > 0L
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Prévu : ${MoneyFormatter.format(progress.plannedPerRhythmMinor, vault.currency)} / $cadenceUnit · Réel : ${MoneyFormatter.format(progress.actualAveragePerRhythmMinor, vault.currency)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        progress.projectedCompletionEpochDay?.let {
                            Text(
                                text = "Projection : ${formatEpochDay(it, todayEpochDay, strings)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }

            if (progress.isGoalReached && !vault.isArchived) {
                item(key = "goal_reached_card") {
                    PlozaCard(backgroundColor = c.successContainer, borderColor = c.success) {
                        StatusChip(strings.goalReachedTitle, StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                        if (progress.overflowMinor > 0L) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "+${MoneyFormatter.format(progress.overflowMinor, vault.currency)} au-delà de la cible",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.success
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlozaPrimaryButton(
                                text = strings.declarePurchaseBtn,
                                onClick = { showGuidedPurchaseDialog = true },
                                modifier = Modifier.weight(1.3f)
                            )
                            PlozaOutlineButton(
                                text = strings.archiveVaultBtn,
                                onClick = { onSetArchived(true) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (progress.missedCount > 0 && progress.recalculatedPerRhythmMinor > 0L) {
                item(key = "missed_alert_card") {
                    PlozaCard(backgroundColor = c.warningContainer, borderColor = c.warning) {
                        StatusChip(
                            text = "${progress.missedCount} échéance(s) manquée(s)",
                            tone = StatusTone.WARNING,
                            icon = PlozaIconCatalog.Warning
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Nouveau rythme restant : ${MoneyFormatter.format(progress.recalculatedPerRhythmMinor, vault.currency)} / $cadenceUnit (${progress.remainingCount} restante(s)).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.warning
                        )
                    }
                }
            }

            item(key = "action_buttons") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlozaPrimaryButton(
                            text = strings.depositBtn,
                            onClick = { showDepositDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        PlozaOutlineButton(
                            text = strings.withdrawBtn,
                            onClick = { showWithdrawDialog = true },
                            enabled = balance > 0L,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (peerVaults.isNotEmpty() && balance > 0L) {
                        PlozaOutlineButton(
                            text = strings.transferVaultBtn,
                            icon = PlozaIconCatalog.SwapVaults,
                            onClick = { showTransferDialog = true }
                        )
                    }
                }
            }

            if (vaultMilestones.isNotEmpty()) {
                item(key = "milestones_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            val totalPlanned = vault.totalPlannedOccurrences ?: vaultMilestones.size
                            Text(
                                text = "${strings.milestonesTitle} (${progress.checkedCount}/$totalPlanned)",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(strings.manualCheckboxesNote, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        }
                        if (vaultMilestones.size > 24) {
                            TextButton(onClick = { showAllMilestones = !showAllMilestones }) {
                                Text(
                                    text = if (showAllMilestones) "Réduire" else "Tout voir (${vaultMilestones.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }

                items(displayedMilestones, key = { "ms_${it.id}" }) { ms ->
                    val effectiveMissed = ms.status == MilestoneStatus.MISSED ||
                        (ms.status == MilestoneStatus.UPCOMING && ms.dueEpochDay < todayEpochDay)
                    PlozaCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${ms.label} · ${MoneyFormatter.format(ms.actualAmountMinor ?: ms.plannedAmountMinor, vault.currency)}",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = formatEpochDay(ms.dueEpochDay, todayEpochDay, strings),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                            when {
                                ms.status == MilestoneStatus.CHECKED ->
                                    StatusChip(strings.checkedBadge, StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                                effectiveMissed ->
                                    TextButton(onClick = { checkingMilestone = ms }) {
                                        Text(strings.missedCatchUpBtn, color = c.warning)
                                    }
                                else ->
                                    TextButton(onClick = { checkingMilestone = ms }) {
                                        Text(strings.checkDepositBtn, color = c.accentPrimary)
                                    }
                            }
                        }
                    }
                }
            }

            item(key = "history_header") {
                Text(
                    text = "${strings.ledgerHistoryTitle} (${vaultEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
            }

            if (vaultEntries.isEmpty()) {
                item(key = "history_empty") {
                    PlozaCard {
                        Text("0 mouvement.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
            } else {
                items(vaultEntries, key = { "entry_${it.id}" }) { e ->
                    PlozaCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = MoneyFormatter.format(e.signedVaultDeltaMinor, e.currency, showSign = true),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (e.isReversed) c.textSecondary else c.textPrimary
                                )
                                Text(
                                    text = "${e.motif ?: e.type.name} · ${formatEpochDay(e.dateEpochDay, todayEpochDay, strings)}" +
                                        if (e.isReversed) " · Annulée" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                            if (!e.isReversed && e.type != EntryType.REVERSAL) {
                                IconButton(onClick = { onReverseEntry(e) }) {
                                    Icon(PlozaIconCatalog.Undo, strings.cancel, tint = c.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    checkingMilestone?.let { ms ->
        var amountStr by remember { mutableStateOf(MoneyFormatter.formatBare(ms.plannedAmountMinor).replace(" ", "")) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { checkingMilestone = null },
            title = { Text("${strings.checkDepositBtn} · ${ms.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("${strings.amount} (${vault.currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minor = MoneyFormatter.parseToMinor(amountStr) ?: 0L
                    val res = onCheckMilestone(ms, minor)
                    if (res.isValid) checkingMilestone = null else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { checkingMilestone = null }) { Text(strings.cancel) } }
        )
    }

    if (showDepositDialog) {
        var amountStr by remember { mutableStateOf("") }
        var fromFree by remember { mutableStateOf(false) }
        var motif by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showDepositDialog = false },
            title = { Text("${strings.depositBtn} · ${vault.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("${strings.amount} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${strings.originPrefix} : ${strings.freeBalance}", modifier = Modifier.weight(1f))
                        Switch(checked = fromFree, onCheckedChange = { fromFree = it })
                    }
                    OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text(strings.motifOptional) }, singleLine = true)
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onDeposit(MoneyFormatter.parseToMinor(amountStr) ?: 0L, fromFree, motif)
                    if (res.isValid) showDepositDialog = false else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showDepositDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showWithdrawDialog) {
        var amountStr by remember { mutableStateOf("") }
        var toFree by remember { mutableStateOf(true) }
        var motif by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showWithdrawDialog = false },
            title = { Text("${strings.withdrawBtn} · ${vault.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("${strings.amount} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("→ ${strings.freeBalance}", modifier = Modifier.weight(1f))
                        Switch(checked = toFree, onCheckedChange = { toFree = it })
                    }
                    OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text(strings.motifMandatory) }, singleLine = true)
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onWithdraw(MoneyFormatter.parseToMinor(amountStr) ?: 0L, toFree, motif)
                    if (res.isValid) showWithdrawDialog = false else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showWithdrawDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showGuidedPurchaseDialog) {
        val defaultPurchase = (vault.targetMinor ?: balance).coerceAtMost(balance)
        var amountStr by remember { mutableStateOf(MoneyFormatter.formatBare(defaultPurchase).replace(" ", "")) }
        var motif by remember { mutableStateOf(strings.purchaseRealizedMotif) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showGuidedPurchaseDialog = false },
            title = { Text(strings.declarePurchaseBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("${strings.amount} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = motif,
                        onValueChange = { motif = it },
                        label = { Text(strings.motifMandatory) },
                        singleLine = true
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onWithdraw(MoneyFormatter.parseToMinor(amountStr) ?: 0L, false, motif)
                    if (res.isValid) showGuidedPurchaseDialog = false else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showGuidedPurchaseDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showTransferDialog && peerVaults.isNotEmpty()) {
        var destVaultId by remember { mutableStateOf(peerVaults.first().id) }
        var amountStr by remember { mutableStateOf("") }
        var motif by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text(strings.transferVaultBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.destinationLabel} (${vault.currency.code})", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    peerVaults.forEach { pv ->
                        val active = pv.id == destVaultId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) c.chipActiveBg else c.subtleSurface)
                                .border(1.dp, if (active) c.accentPrimary else c.borderDefault, RoundedCornerShape(10.dp))
                                .clickable { destVaultId = pv.id }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(PlozaIconCatalog.resolve(pv.iconKey), null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(pv.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        }
                    }
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("${strings.amount} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text(strings.motifOptional) }, singleLine = true)
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val dest = peerVaults.firstOrNull { it.id == destVaultId } ?: return@TextButton
                    val res = onTransferToVault(dest, MoneyFormatter.parseToMinor(amountStr) ?: 0L, motif)
                    if (res.isValid) showTransferDialog = false else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showTransferDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showEditDialog) {
        val maxEditDeadline = remember(todayEpochDay) {
            LocalDate.ofEpochDay(todayEpochDay).plusYears(PlozaScheduleEngine.MAX_HORIZON_YEARS).toEpochDay()
        }
        var editName by remember { mutableStateOf(vault.name) }
        var editTarget by remember { mutableStateOf(vault.targetMinor?.let { MoneyFormatter.formatBare(it).replace(" ", "") } ?: "") }
        var editDurationMode by remember { mutableStateOf(DurationSelectionMode.CALENDAR) }
        var editUnit by remember { mutableStateOf(DurationUnit.MONTHS) }
        var editDurationVal by remember { mutableStateOf("5") }
        var editCustomDeadline by remember {
            mutableLongStateOf(
                (vault.deadlineEpochDay ?: PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, 5, DurationUnit.MONTHS))
                    .coerceIn(todayEpochDay + 1L, maxEditDeadline)
            )
        }
        var showEditCalendarPicker by remember { mutableStateOf(false) }
        var editRhythm by remember { mutableStateOf(vault.rhythm) }
        var editPerDay by remember { mutableIntStateOf(vault.scheduleRule?.occurrencesPerDay ?: 1) }
        var editErr by remember { mutableStateOf<String?>(null) }

        val effectiveEditDeadline: Long? = when (editDurationMode) {
            DurationSelectionMode.DURATION -> editDurationVal.toIntOrNull()?.takeIf { it > 0 }?.let {
                PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, it, editUnit)
            }
            DurationSelectionMode.CALENDAR -> editCustomDeadline
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editVaultTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text(strings.vaultNameMandatory) }, singleLine = true)
                    OutlinedTextField(
                        value = editTarget,
                        onValueChange = { editTarget = it },
                        label = { Text("${strings.targetAmountLabel} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    SegmentedPillRow(
                        items = DurationSelectionMode.entries,
                        selected = editDurationMode,
                        label = { m -> if (m == DurationSelectionMode.DURATION) "Par durée" else "Calendrier" },
                        onSelect = { editDurationMode = it }
                    )
                    if (editDurationMode == DurationSelectionMode.DURATION) {
                        SegmentedPillRow(
                            items = DurationUnit.entries,
                            selected = editUnit,
                            label = ::durationUnitLabel,
                            onSelect = { editUnit = it }
                        )
                        StepperNumberField(
                            valueText = editDurationVal,
                            onValueTextChange = { editDurationVal = it },
                            label = "Durée (${durationUnitLabel(editUnit).lowercase()})",
                            minValue = 1,
                            maxValue = maxDurationForUnit(editUnit)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleSurface)
                                .border(1.dp, c.accentPrimary, RoundedCornerShape(12.dp))
                                .clickable { showEditCalendarPicker = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Date cible", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                Text(
                                    text = formatEpochDay(editCustomDeadline, todayEpochDay, strings),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = formatHumanDuration(todayEpochDay, editCustomDeadline),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary
                                )
                            }
                            Text("Choisir", style = MaterialTheme.typography.labelLarge, color = c.accentPrimary)
                        }
                    }
                    SegmentedPillRow(
                        items = DepositRhythm.entries,
                        selected = editRhythm,
                        label = { strings.rhythmLabel(it) },
                        onSelect = { editRhythm = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3).forEach { pd ->
                            StatusChip(
                                text = "${pd}x/j",
                                tone = if (editPerDay == pd) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { editPerDay = pd }
                            )
                        }
                    }
                    InlineValidationBanner(editErr)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updatedRule = (vault.scheduleRule ?: PlozaScheduleEngine.defaultRuleForRhythm(editRhythm, todayEpochDay)).copy(
                        frequency = when (editRhythm) {
                            DepositRhythm.DAILY -> ScheduleFrequency.DAILY
                            DepositRhythm.WEEKLY -> vault.scheduleRule?.frequency?.takeIf { it == ScheduleFrequency.WEEKLY_DAYS } ?: ScheduleFrequency.WEEKLY_DAYS
                            DepositRhythm.MONTHLY -> vault.scheduleRule?.frequency?.takeIf { it == ScheduleFrequency.MONTHLY_WEEKDAYS } ?: ScheduleFrequency.MONTHLY_DATE
                        },
                        occurrencesPerDay = editPerDay
                    )
                    val res = onUpdateVault(editName, MoneyFormatter.parseToMinor(editTarget), effectiveEditDeadline, editRhythm, updatedRule)
                    if (res.isValid) showEditDialog = false else editErr = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) } }
        )

        if (showEditCalendarPicker) {
            PlozaCalendarDatePickerDialog(
                initialEpochDay = editCustomDeadline,
                minEpochDay = todayEpochDay + 1L,
                maxEpochDay = maxEditDeadline,
                confirmLabel = strings.confirm,
                cancelLabel = strings.cancel,
                onDismiss = { showEditCalendarPicker = false },
                onConfirm = { picked ->
                    editCustomDeadline = picked
                    showEditCalendarPicker = false
                }
            )
        }
    }

    if (showDeleteVaultDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteVaultDialog = false },
            title = { Text("Supprimer « ${vault.name} » ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (balance > 0L) {
                            "Ce coffre contient ${MoneyFormatter.format(balance, vault.currency)}. En le supprimant, ce solde sera automatiquement reversé dans votre Solde libre (${vault.currency.code})."
                        } else {
                            "Ce coffre et ses échéances planifiées seront définitivement supprimés."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    InlineValidationBanner(deleteVaultErr)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onDeleteVault(true)
                    if (res.isValid) {
                        showDeleteVaultDialog = false
                        onBack()
                    } else {
                        deleteVaultErr = res.errorMessage
                    }
                }) {
                    Text(strings.delete, color = c.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteVaultDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
