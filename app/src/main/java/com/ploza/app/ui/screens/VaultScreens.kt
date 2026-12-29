package com.ploza.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaStrings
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

/**
 * F04 — Liste des coffres strictement séparée par devise (RG01).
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
                        val chip = when {
                            progress.isGoalReached && progress.overflowMinor > 0L ->
                                Triple("${strings.goalReachedTitle} (+${MoneyFormatter.formatBare(progress.overflowMinor)})", StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                            progress.isGoalReached ->
                                Triple(strings.goalReachedTitle, StatusTone.SUCCESS, PlozaIconCatalog.CheckCircle)
                            progress.missedCount > 0 ->
                                Triple("${progress.missedCount} manquée(s) → ${MoneyFormatter.format(progress.recalculatedPerRhythmMinor, vault.currency)}/${strings.rhythmUnit(vault.rhythm)}", StatusTone.WARNING, PlozaIconCatalog.Warning)
                            vault.targetMinor == null ->
                                Triple("Réserve libre", StatusTone.NEUTRAL, null)
                            else ->
                                Triple("${MoneyFormatter.format(progress.plannedPerRhythmMinor, vault.currency)} / ${strings.rhythmUnit(vault.rhythm)}", StatusTone.ACCENT, null)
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

/**
 * F04.1 / F04.2 : Création d'un coffre avec icône, devise, cible optionnelle, échéance et aperçu en direct du rythme.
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
        iconKey: String
    ) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("savings") }
    var currency by remember { mutableStateOf(Currency.FC) }
    var withTarget by remember { mutableStateOf(true) }
    var targetText by remember { mutableStateOf("") }
    var daysUntilDeadline by remember { mutableStateOf("30") }
    var rhythm by remember { mutableStateOf(DepositRhythm.WEEKLY) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val targetMinor = if (withTarget) MoneyFormatter.parseToMinor(targetText) else null
    val deadlineDays = daysUntilDeadline.toLongOrNull()?.takeIf { it > 0L }
    val deadlineEpoch = if (withTarget && deadlineDays != null) todayEpochDay + deadlineDays else null
    val previewRhythm = PlozaLedgerEngine.previewRequiredRhythmMinor(
        targetMinor, deadlineEpoch, todayEpochDay, rhythm
    )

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
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("${strings.targetAmountLabel} (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = daysUntilDeadline,
                        onValueChange = { daysUntilDeadline = it.filter(Char::isDigit) },
                        label = { Text(strings.deadlineDaysLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 7, 14, 30, 90, 180).forEach { preset ->
                            StatusChip(
                                text = "$preset j",
                                tone = if (daysUntilDeadline == preset.toString()) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { daysUntilDeadline = preset.toString() }
                            )
                        }
                    }
                }
            }

            if (withTarget) {
                PlozaCard {
                    Text(strings.depositRhythmLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedPillRow(
                        items = DepositRhythm.entries,
                        selected = rhythm,
                        label = { strings.rhythmLabel(it) },
                        onSelect = { rhythm = it }
                    )
                }

                if (previewRhythm != null) {
                    PlozaCard(backgroundColor = c.chipActiveBg, borderColor = c.accentPrimary) {
                        Text(strings.requiredRhythmPreview, style = MaterialTheme.typography.labelMedium, color = c.chipActiveFg)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${MoneyFormatter.format(previewRhythm, currency)} / ${strings.rhythmUnit(rhythm)}",
                            style = MaterialTheme.typography.headlineLarge,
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
                    val res = onCreate(name, currency, targetMinor, deadlineEpoch, rhythm, iconKey)
                    if (res.isValid) onBack() else errorMsg = res.errorMessage
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * F04.3 à F04.8 + RG05 / RG07 / RG08 / RG09 : Vue complète d'un coffre.
 * - Jauge % + débordement > 100 % + guidance d'achat à 100 % (F04.7).
 * - Cases à cocher manuelles avec montant modifiable avant validation (F04.3 / RG07).
 * - Transfert interne coffre ↔ coffre (RG05), dépôt, retrait, modification, archivage et annulation RG09.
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
    onUpdateVault: (String, Long?, Long?, DepositRhythm) -> ValidationResult,
    onSetArchived: (Boolean) -> Unit
) {
    val c = PlozaTheme.colors
    val vaultEntries = entries.filter { it.vaultId == vault.id }
    val balance = PlozaLedgerEngine.computeVaultBalance(vault.id, entries)
    val progress = PlozaLedgerEngine.computeVaultProgress(vault, balance, milestones, todayEpochDay)
    val vaultMilestones = milestones.filter { it.vaultId == vault.id }.sortedBy { it.sequenceIndex }
    val peerVaults = allVaults.filter { it.currency == vault.currency && it.id != vault.id && !it.isArchived }

    var checkingMilestone by remember { mutableStateOf<VaultMilestone?>(null) }
    var showDepositDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showGuidedPurchaseDialog by remember { mutableStateOf(false) }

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
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        text = "Prévu : ${MoneyFormatter.format(progress.plannedPerRhythmMinor, vault.currency)} / ${strings.rhythmUnit(vault.rhythm)} · Réel : ${MoneyFormatter.format(progress.actualAveragePerRhythmMinor, vault.currency)}",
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

            // F04.7 : Guidance objectif atteint (>= 100 %) + gestion du débordement (> 100 %)
            if (progress.isGoalReached && !vault.isArchived) {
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

            // F04.4 / RG08 : Alerte d'échéance manquée + rythme recalculé
            if (progress.missedCount > 0 && progress.recalculatedPerRhythmMinor > 0L) {
                PlozaCard(backgroundColor = c.warningContainer, borderColor = c.warning) {
                    StatusChip(
                        text = "${progress.missedCount} échéance(s) manquée(s)",
                        tone = StatusTone.WARNING,
                        icon = PlozaIconCatalog.Warning
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Nouveau rythme restant : ${MoneyFormatter.format(progress.recalculatedPerRhythmMinor, vault.currency)} / ${strings.rhythmUnit(vault.rhythm)} (${progress.remainingCount} restante(s)).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.warning
                    )
                }
            }

            // Boutons d'actions du coffre (Déposer / Retirer / Transférer coffre↔coffre)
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

            // F04.3 / RG07 : Cases à cocher manuelles
            if (vaultMilestones.isNotEmpty()) {
                PlozaCard {
                    Text(strings.milestonesTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(strings.manualCheckboxesNote, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    vaultMilestones.forEach { ms ->
                        val effectiveMissed = ms.status == MilestoneStatus.MISSED ||
                            (ms.status == MilestoneStatus.UPCOMING && ms.dueEpochDay < todayEpochDay)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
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
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                }
            }

            // Historique complet du coffre + annulation RG09
            PlozaCard {
                Text(strings.ledgerHistoryTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                if (vaultEntries.isEmpty()) {
                    Text("0 mouvement.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                } else {
                    vaultEntries.forEach { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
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
                                    Icon(PlozaIconCatalog.Undo, "RG09", tint = c.textSecondary)
                                }
                            }
                        }
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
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
                        Text("→ ${strings.freeBalance} (RG05)", modifier = Modifier.weight(1f))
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
        var editDaysLeft by remember {
            mutableStateOf(
                vault.deadlineEpochDay?.let { (it - todayEpochDay).coerceAtLeast(1L).toString() } ?: ""
            )
        }
        var editRhythm by remember { mutableStateOf(vault.rhythm) }
        var editErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editVaultTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text(strings.vaultNameMandatory) }, singleLine = true)
                    OutlinedTextField(
                        value = editTarget,
                        onValueChange = { editTarget = it },
                        label = { Text("${strings.targetAmountLabel} (${vault.currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editDaysLeft,
                        onValueChange = { editDaysLeft = it.filter(Char::isDigit) },
                        label = { Text(strings.deadlineDaysLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    SegmentedPillRow(
                        items = DepositRhythm.entries,
                        selected = editRhythm,
                        label = { strings.rhythmLabel(it) },
                        onSelect = { editRhythm = it }
                    )
                    InlineValidationBanner(editErr)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val newDeadline = editDaysLeft.toLongOrNull()?.takeIf { it > 0L }?.let { todayEpochDay + it }
                    val res = onUpdateVault(editName, MoneyFormatter.parseToMinor(editTarget), newDeadline, editRhythm)
                    if (res.isValid) showEditDialog = false else editErr = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) } }
        )
    }
}
