package com.ploza.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
import java.time.LocalDate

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

/**
 * V3 — Création d'un coffre avec sélecteur libre de durée (Jours, Semaines, Mois, Années jusqu'à 10 ans)
 * et fréquences avancées (multi-occurrences/jour, jours précis de la semaine, occurrences mensuelles ciblées).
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
        scheduleRule: ScheduleRule?
    ) -> ValidationResult
) {
    val c = PlozaTheme.colors
    val todayDate = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }

    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("savings") }
    var currency by remember { mutableStateOf(Currency.FC) }
    var withTarget by remember { mutableStateOf(true) }
    var targetText by remember { mutableStateOf("") }

    // Durée libre (jusqu'à 10 ans)
    var durationUnit by remember { mutableStateOf(DurationUnit.MONTHS) }
    var durationValueText by remember { mutableStateOf("3") }

    // Règle de récurrence V3
    var frequency by remember { mutableStateOf(ScheduleFrequency.WEEKLY_DAYS) }
    var occurrencesPerDay by remember { mutableIntStateOf(1) }
    val selectedDaysOfWeek = remember { mutableStateListOf(todayDate.dayOfWeek.value) }
    var anchorDayOfMonthText by remember { mutableStateOf(todayDate.dayOfMonth.toString()) }
    val selectedMonthlyOrdinals = remember { mutableStateListOf<Int>() } // vide = toutes les occurrences du mois

    var errorMsg by remember { mutableStateOf<String?>(null) }

    val targetMinor = if (withTarget) MoneyFormatter.parseToMinor(targetText) else null
    val parsedDuration = durationValueText.toIntOrNull()?.takeIf { it > 0 }
    val deadlineEpoch = if (withTarget && parsedDuration != null) {
        PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, parsedDuration, durationUnit)
    } else null

    val mappedRhythm = when (frequency) {
        ScheduleFrequency.DAILY -> DepositRhythm.DAILY
        ScheduleFrequency.WEEKLY_DAYS -> DepositRhythm.WEEKLY
        ScheduleFrequency.MONTHLY_DATE, ScheduleFrequency.MONTHLY_WEEKDAYS -> DepositRhythm.MONTHLY
    }

    val scheduleRule = remember(
        withTarget,
        frequency,
        occurrencesPerDay,
        selectedDaysOfWeek.toList(),
        anchorDayOfMonthText,
        selectedMonthlyOrdinals.toList()
    ) {
        if (!withTarget) null
        else PlozaScheduleEngine.normalizeRule(
            ScheduleRule(
                frequency = frequency,
                interval = 1,
                occurrencesPerDay = occurrencesPerDay,
                daysOfWeek = selectedDaysOfWeek.toList(),
                anchorDayOfMonth = anchorDayOfMonthText.toIntOrNull()?.coerceIn(1, 31) ?: todayDate.dayOfMonth,
                monthlyWeekOrdinals = selectedMonthlyOrdinals.toList()
            ),
            todayEpochDay
        )
    }

    val totalOccurrences = remember(deadlineEpoch, scheduleRule) {
        if (deadlineEpoch != null && scheduleRule != null) {
            PlozaScheduleEngine.countTotalOccurrences(todayEpochDay, deadlineEpoch, scheduleRule)
        } else null
    }
    val previewRhythm = remember(targetMinor, deadlineEpoch, mappedRhythm, scheduleRule) {
        PlozaLedgerEngine.previewRequiredRhythmMinor(
            targetMinor = targetMinor,
            deadlineEpochDay = deadlineEpoch,
            startEpochDay = todayEpochDay,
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

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Durée libre (jusqu'à 10 ans)",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedPillRow(
                        items = DurationUnit.entries,
                        selected = durationUnit,
                        label = ::durationUnitLabel,
                        onSelect = { newUnit ->
                            durationUnit = newUnit
                            durationValueText = when (newUnit) {
                                DurationUnit.DAYS -> "30"
                                DurationUnit.WEEKS -> "12"
                                DurationUnit.MONTHS -> "6"
                                DurationUnit.YEARS -> "1"
                            }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = durationValueText,
                        onValueChange = { durationValueText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Nombre de ${durationUnitLabel(durationUnit).lowercase()}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    val presets = when (durationUnit) {
                        DurationUnit.DAYS -> listOf(7, 15, 30, 90, 180, 365)
                        DurationUnit.WEEKS -> listOf(4, 8, 12, 26, 52, 104)
                        DurationUnit.MONTHS -> listOf(1, 3, 6, 12, 24, 60)
                        DurationUnit.YEARS -> listOf(1, 2, 3, 5, 8, 10)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { preset ->
                            StatusChip(
                                text = "$preset ${durationUnitLabel(durationUnit).lowercase()}",
                                tone = if (durationValueText == preset.toString()) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { durationValueText = preset.toString() }
                            )
                        }
                    }
                    if (deadlineEpoch != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Date cible : ${formatEpochDay(deadlineEpoch, todayEpochDay, strings)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                    }
                }
            }

            if (withTarget) {
                PlozaCard {
                    Text(strings.depositRhythmLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedPillRow(
                        items = ScheduleFrequency.entries,
                        selected = frequency,
                        label = { freq ->
                            when (freq) {
                                ScheduleFrequency.DAILY -> "Jour"
                                ScheduleFrequency.WEEKLY_DAYS -> "Semaine"
                                ScheduleFrequency.MONTHLY_DATE -> "Mois (Date)"
                                ScheduleFrequency.MONTHLY_WEEKDAYS -> "Mois (Jours)"
                            }
                        },
                        onSelect = { freq ->
                            frequency = freq
                            if (freq == ScheduleFrequency.MONTHLY_WEEKDAYS && selectedDaysOfWeek.isEmpty()) {
                                selectedDaysOfWeek.add(6) // Samedi par défaut
                            }
                        }
                    )

                    if (frequency == ScheduleFrequency.WEEKLY_DAYS || frequency == ScheduleFrequency.MONTHLY_WEEKDAYS) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Jours précis de dépôt",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..7).forEach { dow ->
                                val active = dow in selectedDaysOfWeek
                                StatusChip(
                                    text = dayOfWeekShortLabel(dow),
                                    tone = if (active) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    onClick = {
                                        if (active) {
                                            if (selectedDaysOfWeek.size > 1) selectedDaysOfWeek.remove(dow)
                                        } else {
                                            selectedDaysOfWeek.add(dow)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if (frequency == ScheduleFrequency.MONTHLY_DATE) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = anchorDayOfMonthText,
                            onValueChange = { anchorDayOfMonthText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Jour du mois (1 à 31 · ajusté auto fév/30)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (frequency == ScheduleFrequency.MONTHLY_WEEKDAYS) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Occurrences du mois (vide = toutes)",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(
                                text = "Tous",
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

                if (previewRhythm != null && totalOccurrences != null) {
                    PlozaCard(backgroundColor = c.subtleSurface, borderColor = c.borderStrong) {
                        Text(
                            text = "${strings.requiredRhythmPreview} · $totalOccurrences dépôt(s) au total",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${MoneyFormatter.format(previewRhythm, currency)} / ${formatScheduleCadenceLabel(mappedRhythm, scheduleRule, strings)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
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
                    val res = onCreate(name, currency, targetMinor, deadlineEpoch, mappedRhythm, iconKey, scheduleRule)
                    if (res.isValid) onBack() else errorMsg = res.errorMessage
                }
            )
            Spacer(Modifier.height(16.dp))
        }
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
        var editName by remember { mutableStateOf(vault.name) }
        var editTarget by remember { mutableStateOf(vault.targetMinor?.let { MoneyFormatter.formatBare(it).replace(" ", "") } ?: "") }
        var editUnit by remember { mutableStateOf(DurationUnit.DAYS) }
        var editDurationVal by remember {
            mutableStateOf(
                vault.deadlineEpochDay?.let { (it - todayEpochDay).coerceAtLeast(1L).toString() } ?: ""
            )
        }
        var editRhythm by remember { mutableStateOf(vault.rhythm) }
        var editPerDay by remember { mutableIntStateOf(vault.scheduleRule?.occurrencesPerDay ?: 1) }
        var editErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editVaultTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        items = DurationUnit.entries,
                        selected = editUnit,
                        label = ::durationUnitLabel,
                        onSelect = { editUnit = it }
                    )
                    OutlinedTextField(
                        value = editDurationVal,
                        onValueChange = { editDurationVal = it.filter(Char::isDigit).take(4) },
                        label = { Text("Durée restante (${durationUnitLabel(editUnit).lowercase()})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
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
                    val newDeadline = editDurationVal.toIntOrNull()?.takeIf { it > 0 }?.let {
                        PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, it, editUnit)
                    }
                    val updatedRule = (vault.scheduleRule ?: PlozaScheduleEngine.defaultRuleForRhythm(editRhythm, todayEpochDay)).copy(
                        frequency = when (editRhythm) {
                            DepositRhythm.DAILY -> ScheduleFrequency.DAILY
                            DepositRhythm.WEEKLY -> vault.scheduleRule?.frequency?.takeIf { it == ScheduleFrequency.WEEKLY_DAYS } ?: ScheduleFrequency.WEEKLY_DAYS
                            DepositRhythm.MONTHLY -> vault.scheduleRule?.frequency?.takeIf { it == ScheduleFrequency.MONTHLY_WEEKDAYS } ?: ScheduleFrequency.MONTHLY_DATE
                        },
                        occurrencesPerDay = editPerDay
                    )
                    val res = onUpdateVault(editName, MoneyFormatter.parseToMinor(editTarget), newDeadline, editRhythm, updatedRule)
                    if (res.isValid) showEditDialog = false else editErr = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) } }
        )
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
