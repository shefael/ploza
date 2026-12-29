package com.ploza.app.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ploza.app.data.LocalMediaManager
import com.ploza.app.data.PlozaAppState
import com.ploza.app.data.VoiceMemoPlayer
import com.ploza.app.domain.Currency
import com.ploza.app.domain.DurationUnit
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlannedExpense
import com.ploza.app.domain.PlannedStatus
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaScheduleEngine
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.Recurrence
import com.ploza.app.domain.ResolutionPath
import com.ploza.app.domain.ScheduleFrequency
import com.ploza.app.domain.ScheduleRule
import com.ploza.app.domain.ValidationResult
import com.ploza.app.ui.components.AudioMemoPlayerBar
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.EmptyStateCard
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.components.formatEpochDay
import com.ploza.app.ui.theme.PlozaTheme
import kotlin.math.abs

/**
 * F07 / RG01 / RG10 : Planification des dépenses futures (aucun impact avant confirmation).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanningUpcomingScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    onAddPlanned: (
        label: String,
        amountMinor: Long,
        currency: Currency,
        dueEpochDay: Long,
        categoryId: String?,
        categoryName: String,
        recurrence: Recurrence,
        linkedVaultId: String?,
        scheduleRule: ScheduleRule?
    ) -> ValidationResult,
    onConfirm: (PlannedExpense) -> ValidationResult,
    onNeedArbitrageForPlanned: (PlannedExpense) -> Unit,
    onPostpone: (PlannedExpense, Long) -> Unit,
    onCancel: (PlannedExpense) -> Unit,
    onDeletePlanned: (PlannedExpense) -> Unit = {}
) {
    val c = PlozaTheme.colors
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletePlannedTarget by remember { mutableStateOf<PlannedExpense?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val pending = state.plannedExpenses.filter { it.status == PlannedStatus.PENDING }
        .sortedBy { it.dueEpochDay }
    val cancelledOrConfirmed = state.plannedExpenses.filter { it.status != PlannedStatus.PENDING }
        .sortedByDescending { it.createdAtMillis }
        .take(5)

    val totalUsd = pending.filter { it.currency == Currency.USD }.sumOf { it.amountMinor }
    val totalFc = pending.filter { it.currency == Currency.FC }.sumOf { it.amountMinor }
    val dueToday = pending.filter { it.dueEpochDay <= todayEpochDay }
    val upcoming = pending.filter { it.dueEpochDay > todayEpochDay }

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
            Text(strings.upcomingTitle, style = MaterialTheme.typography.headlineLarge, color = c.textPrimary)
            TextButton(onClick = { showCreateDialog = true }) {
                Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.planExpenseBtn, color = c.accentPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }

        // Deux cartes séparées USD / FC (RG01)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlozaCard(modifier = Modifier.weight(1f)) {
                Text(strings.toPlanUsd, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                Text(MoneyFormatter.format(totalUsd, Currency.USD), style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            }
            PlozaCard(modifier = Modifier.weight(1f)) {
                Text(strings.toPlanFc, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                Text(MoneyFormatter.format(totalFc, Currency.FC), style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            }
        }
        Text(text = strings.zeroImpactNote, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)

        InlineValidationBanner(actionError)

        dueToday.forEach { item ->
            PlozaCard(borderColor = c.borderStrong) {
                StatusChip("${strings.todayWord} · 09h00", StatusTone.ACCENT, PlozaIconCatalog.Schedule)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item.label, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(
                        MoneyFormatter.format(item.amountMinor, item.currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(strings.recurrenceLabel(item.recurrence), StatusTone.NEUTRAL)
                    StatusChip(item.categoryName, StatusTone.NEUTRAL)
                    item.linkedVaultId?.let { vId ->
                        state.vaults.firstOrNull { it.id == vId }?.let { v ->
                            StatusChip(v.name, StatusTone.ACCENT, PlozaIconCatalog.resolve(v.iconKey))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlozaPrimaryButton(
                        text = strings.confirm,
                        onClick = {
                            val res = onConfirm(item)
                            when {
                                res.isValid -> actionError = null
                                res.requiresArbitrage -> {
                                    actionError = null
                                    onNeedArbitrageForPlanned(item)
                                }
                                else -> actionError = res.errorMessage
                            }
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                    PlozaOutlineButton(
                        text = "${strings.postponeBtn} +1j",
                        onClick = { actionError = null; onPostpone(item, 1L) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onPostpone(item, 7L) }) {
                        Text("+7 j", color = c.accentPrimary)
                    }
                    TextButton(onClick = { onCancel(item) }) {
                        Text(strings.cancel, color = c.textSecondary)
                    }
                }
            }
        }

        if (pending.isEmpty()) {
            EmptyStateCard(
                title = "0 ${strings.upcomingTitle.lowercase()}",
                description = strings.zeroImpactNote,
                icon = PlozaIconCatalog.NavPlanning,
                ctaText = "+ ${strings.planExpenseBtn}",
                onCta = { showCreateDialog = true }
            )
        } else if (upcoming.isNotEmpty()) {
            PlozaCard {
                upcoming.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${formatEpochDay(item.dueEpochDay, todayEpochDay, strings)} · ${item.label}",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = c.textPrimary
                            )
                            Text(
                                text = "${strings.recurrenceLabel(item.recurrence)} · ${item.categoryName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = MoneyFormatter.format(item.amountMinor, item.currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Row {
                                TextButton(onClick = { onCancel(item) }) {
                                    Text(strings.cancel, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                }
                                IconButton(
                                    onClick = { deletePlannedTarget = item },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                }
            }
        }

        if (cancelledOrConfirmed.isNotEmpty()) {
            PlozaCard(backgroundColor = c.subtleSurface) {
                Text("Historique récent", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(6.dp))
                cancelledOrConfirmed.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                        Text(
                            "${MoneyFormatter.format(item.amountMinor, item.currency)} · ${if (item.status == PlannedStatus.CONFIRMED) "Confirmée" else "Annulée"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.status == PlannedStatus.CONFIRMED) c.success else c.textSecondary
                        )
                        IconButton(
                            onClick = { deletePlannedTarget = item },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    deletePlannedTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletePlannedTarget = null },
            title = { Text("Supprimer « ${target.label} » ?") },
            text = {
                Text(
                    "Cette dépense planifiée sera définitivement supprimée de la liste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlanned(target)
                    deletePlannedTarget = null
                }) { Text(strings.delete, color = c.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletePlannedTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showCreateDialog) {
        val categories = state.categoriesAndSources.filter { it.kind == ItemKind.EXPENSE_CATEGORY && !it.isHidden }
        var label by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var currency by remember { mutableStateOf(Currency.FC) }
        var horizonUnit by remember { mutableStateOf(DurationUnit.DAYS) }
        var daysStr by remember { mutableStateOf("1") }
        var recurrence by remember { mutableStateOf(Recurrence.ONCE) }
        var useMonthlyWeekdays by remember { mutableStateOf(false) }
        val selectedWeekdays = remember { mutableStateListOf<Int>() }
        var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }
        var linkedVaultId by remember { mutableStateOf<String?>(null) }
        var err by remember { mutableStateOf<String?>(null) }
        val currencyVaults = state.vaults.filter { it.currency == currency && !it.isArchived }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.planExpenseBtn) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Libellé") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it },
                            label = { Text(strings.amount) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Spacer(Modifier.width(8.dp))
                        CurrencySwitch(selected = currency, onSelect = { currency = it; linkedVaultId = null })
                    }
                    SegmentedPillRow(
                        items = DurationUnit.entries,
                        selected = horizonUnit,
                        label = ::durationUnitLabel,
                        onSelect = { horizonUnit = it }
                    )
                    OutlinedTextField(
                        value = daysStr,
                        onValueChange = { daysStr = it.filter(Char::isDigit).take(4) },
                        label = { Text("Dans combien de ${durationUnitLabel(horizonUnit).lowercase()} ? (≤ 10 ans)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    SegmentedPillRow(
                        items = Recurrence.entries,
                        selected = recurrence,
                        label = { strings.recurrenceLabel(it) },
                        onSelect = {
                            recurrence = it
                            if (it == Recurrence.ONCE) useMonthlyWeekdays = false
                        }
                    )
                    if (recurrence == Recurrence.MONTHLY) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(
                                text = "Date fixe du mois",
                                tone = if (!useMonthlyWeekdays) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { useMonthlyWeekdays = false }
                            )
                            StatusChip(
                                text = "Jours précis (ex. Samedis)",
                                tone = if (useMonthlyWeekdays) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = {
                                    useMonthlyWeekdays = true
                                    if (selectedWeekdays.isEmpty()) selectedWeekdays.add(6)
                                }
                            )
                        }
                    }
                    if (recurrence == Recurrence.WEEKLY || (recurrence == Recurrence.MONTHLY && useMonthlyWeekdays)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..7).forEach { dow ->
                                val active = dow in selectedWeekdays
                                StatusChip(
                                    text = dayOfWeekShortLabel(dow),
                                    tone = if (active) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    onClick = {
                                        if (active) selectedWeekdays.remove(dow) else selectedWeekdays.add(dow)
                                    }
                                )
                            }
                        }
                    }
                    Text(strings.categoryMandatory, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            val active = cat.id == selectedCategoryId
                            val catName = strings.localizedCatalogName(cat)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) c.chipActiveBg else c.subtleSurface)
                                    .border(1.dp, if (active) c.accentPrimary else c.borderDefault, RoundedCornerShape(999.dp))
                                    .clickable { selectedCategoryId = cat.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(PlozaIconCatalog.resolve(cat.iconKey), null, tint = if (active) c.accentPrimary else c.textSecondary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(catName, style = MaterialTheme.typography.labelMedium, color = if (active) c.chipActiveFg else c.textPrimary)
                            }
                        }
                    }
                    if (currencyVaults.isNotEmpty()) {
                        Text("${strings.originPrefix} (${currency.code})", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val freeActive = linkedVaultId == null
                            StatusChip(
                                text = strings.freeBalance,
                                tone = if (freeActive) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { linkedVaultId = null }
                            )
                            currencyVaults.forEach { v ->
                                StatusChip(
                                    text = v.name,
                                    tone = if (linkedVaultId == v.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    icon = PlozaIconCatalog.resolve(v.iconKey),
                                    onClick = { linkedVaultId = v.id }
                                )
                            }
                        }
                    }
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cat = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
                    val catLabel = cat?.let(strings::localizedCatalogName) ?: "Autre"
                    val dueEpoch = daysStr.toIntOrNull()?.let { amt ->
                        if (amt == 0) todayEpochDay
                        else PlozaScheduleEngine.computeDeadlineEpochDay(todayEpochDay, amt, horizonUnit)
                    } ?: todayEpochDay
                    val customRule = when {
                        recurrence == Recurrence.WEEKLY && selectedWeekdays.isNotEmpty() ->
                            ScheduleRule(
                                frequency = ScheduleFrequency.WEEKLY_DAYS,
                                daysOfWeek = selectedWeekdays.toList()
                            )
                        recurrence == Recurrence.MONTHLY && useMonthlyWeekdays ->
                            ScheduleRule(
                                frequency = ScheduleFrequency.MONTHLY_WEEKDAYS,
                                daysOfWeek = selectedWeekdays.toList().ifEmpty { listOf(6) }
                            )
                        else -> null
                    }
                    val res = onAddPlanned(
                        label,
                        MoneyFormatter.parseToMinor(amountStr) ?: 0L,
                        currency,
                        dueEpoch,
                        cat?.id,
                        catLabel,
                        recurrence,
                        linkedVaultId,
                        customRule
                    )
                    if (res.isValid) showCreateDialog = false else err = res.errorMessage
                }) { Text(strings.planExpenseBtn) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) } }
        )
    }
}

/**
 * F08 / RG11 / CA-06 : Réconciliation « Détective » (par devise séparément, 4 voies de résolution, zéro pub).
 */
@Composable
fun ReconciliationDetectiveScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    onBack: () -> Unit,
    onOpenForgottenExpense: (Currency, Long) -> Unit,
    onOpenForgottenIncome: (Currency, Long) -> Unit,
    onOpenHistoryForCurrency: (Currency) -> Unit,
    onRecordAligned: (Currency) -> Unit,
    onResolveAdjustment: (Currency, Long, Long, String) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(Currency.FC) }
    var realInput by remember { mutableStateOf("") }
    var showAdjustDialog by remember { mutableStateOf(false) }
    var adjustMotif by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val theoretical = if (currency == Currency.USD) state.usdSummary.generalBalanceMinor else state.fcSummary.generalBalanceMinor
    val declaredReal = MoneyFormatter.parseToMinor(realInput)
    val diff = declaredReal?.let { PlozaLedgerEngine.computeDiscrepancy(theoretical, it) }
    val recentReconciliations = state.reconciliations.filter { it.currency == currency }.take(5)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.detectiveTitle,
            subtitle = strings.detectiveSubtitle,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SegmentedPillRow(
                items = listOf(Currency.FC, Currency.USD),
                selected = currency,
                label = { "${it.code} (${it.isoCode})" },
                onSelect = {
                    currency = it
                    realInput = ""
                    errorMsg = null
                }
            )

            PlozaCard {
                OutlinedTextField(
                    value = realInput,
                    onValueChange = { realInput = it; errorMsg = null },
                    label = { Text("${strings.realAmountInHand} (${currency.code})") },
                    placeholder = { Text(MoneyFormatter.formatBare(theoretical)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${strings.theoreticalBalanceLabel} (${currency.code})", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(
                        MoneyFormatter.format(theoretical, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                }
            }

            if (diff != null) {
                if (diff == 0L) {
                    PlozaCard(backgroundColor = c.successContainer, borderColor = c.success) {
                        Text(strings.discrepancyAligned, style = MaterialTheme.typography.titleMedium, color = c.success)
                        Spacer(Modifier.height(10.dp))
                        PlozaPrimaryButton(
                            text = strings.confirm,
                            onClick = {
                                onRecordAligned(currency)
                                realInput = ""
                            }
                        )
                    }
                } else {
                    PlozaCard(backgroundColor = c.warningContainer, borderColor = c.warning) {
                        StatusChip(strings.discrepancyDetected, StatusTone.WARNING, PlozaIconCatalog.Warning)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Écart : ${MoneyFormatter.format(diff, currency, showSign = true)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.warning
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.discrepancyNeutralHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary
                        )
                    }

                    PlozaCard {
                        Text(strings.resolve4PathsTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        ResolutionPath.entries.forEach { path ->
                            val (title, subtitle) = strings.resolutionTitle(path)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (path) {
                                            ResolutionPath.FORGOTTEN_EXPENSE ->
                                                onOpenForgottenExpense(currency, if (diff < 0L) abs(diff) else 0L)
                                            ResolutionPath.FORGOTTEN_INCOME ->
                                                onOpenForgottenIncome(currency, if (diff > 0L) diff else 0L)
                                            ResolutionPath.MOTIVATED_ADJUSTMENT ->
                                                showAdjustDialog = true
                                            ResolutionPath.ENTRY_CORRECTION ->
                                                onOpenHistoryForCurrency(currency)
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                }
                                Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                            }
                            HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                        }
                    }
                }
            }

            if (recentReconciliations.isNotEmpty()) {
                PlozaCard(backgroundColor = c.subtleSurface) {
                    Text("${strings.adjustmentsInPeriodLabel} (${currency.code})", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    recentReconciliations.forEach { rec ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rec.motif} · ${formatEpochDay(rec.dateEpochDay, todayEpochDay, strings)}", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            Text(MoneyFormatter.format(rec.discrepancyMinor, rec.currency, showSign = true), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.warning)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAdjustDialog && declaredReal != null) {
        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = { Text(strings.resolutionTitle(ResolutionPath.MOTIVATED_ADJUSTMENT).first) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = adjustMotif,
                        onValueChange = { adjustMotif = it },
                        label = { Text(strings.motifMandatory) },
                        singleLine = true
                    )
                    InlineValidationBanner(errorMsg)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onResolveAdjustment(currency, theoretical, declaredReal, adjustMotif)
                    if (res.isValid) {
                        showAdjustDialog = false
                        adjustMotif = ""
                        realInput = ""
                    } else errorMsg = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdjustDialog = false }) { Text(strings.cancel) } }
        )
    }
}

enum class HistoryTypeFilter { ALL, EXPENSE, INCOME, VAULT, ADJUSTMENT }
enum class HistoryWindowFilter(val days: Long?) { DAYS_7(7L), DAYS_30(30L), ALL(null) }

/**
 * F05 / F06 / RG09 : Journal global filtrable par devise, type, catégorie/source et période,
 * avec modification des saisies ≤ 7 jours et annulation par écriture inverse journalisée.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerHistoryScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    initialCurrency: Currency = Currency.FC,
    onBack: () -> Unit,
    onEditEntry: (LedgerEntry) -> Unit,
    onReverseEntry: (LedgerEntry) -> ValidationResult,
    onDeleteCleanedEntry: (LedgerEntry) -> ValidationResult = { ValidationResult.ok() },
    onPurgeOldHistory: (Long) -> ValidationResult = { ValidationResult.ok() }
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(initialCurrency) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(HistoryTypeFilter.ALL) }
    var windowFilter by remember { mutableStateOf(HistoryWindowFilter.DAYS_30) }
    var selectedCategoryOrSourceId by remember { mutableStateOf<String?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var previewReceiptPath by remember { mutableStateOf<String?>(null) }
    var playingVoicePath by remember { mutableStateOf<String?>(null) }
    var showPurgeDialog by remember { mutableStateOf(false) }
    var deleteEntryTarget by remember { mutableStateOf<LedgerEntry?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val voicePlayer = remember { VoiceMemoPlayer() }
    DisposableEffect(Unit) {
        onDispose { voicePlayer.stop() }
    }

    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    val availableTags = remember(state.entries, currency) {
        state.entries
            .filter { it.currency == currency && !it.isReversed }
            .flatMap { it.tags }
            .distinct()
            .take(12)
    }

    val availableCatalogChips = remember(state.entries, currency, typeFilter) {
        val ids = state.entries
            .filter { it.currency == currency && it.categoryOrSourceId != null }
            .mapNotNull { it.categoryOrSourceId }
            .toSet()
        state.categoriesAndSources.filter { it.id in ids }
    }

    val cleanQuery = searchQuery.trim().lowercase()
    val filtered = state.entries.filter { entry ->
        if (entry.currency != currency) return@filter false
        val windowDays = windowFilter.days
        if (windowDays != null && entry.dateEpochDay < todayEpochDay - (windowDays - 1L)) return@filter false
        if (selectedCategoryOrSourceId != null && entry.categoryOrSourceId != selectedCategoryOrSourceId) return@filter false
        if (selectedTag != null && selectedTag !in entry.tags) return@filter false
        if (cleanQuery.isNotEmpty()) {
            val walletName = entry.walletId?.let { walletMap[it] }?.let(strings::localizedWalletName).orEmpty()
            val vaultName = entry.vaultId?.let { id -> state.vaults.firstOrNull { it.id == id }?.name }.orEmpty()
            val haystack = listOfNotNull(
                entry.motif,
                entry.note,
                entry.categoryOrSourceName,
                walletName,
                vaultName,
                entry.tags.joinToString(" "),
                MoneyFormatter.formatBare(entry.amountMinor)
            ).joinToString(" ").lowercase()
            if (!haystack.contains(cleanQuery)) return@filter false
        }
        when (typeFilter) {
            HistoryTypeFilter.ALL -> true
            HistoryTypeFilter.EXPENSE -> entry.type == EntryType.EXPENSE || entry.type == EntryType.FREE_WITHDRAWAL || entry.type == EntryType.VAULT_WITHDRAWAL_OUT
            HistoryTypeFilter.INCOME -> entry.type == EntryType.INCOME || entry.type == EntryType.FREE_DEPOSIT || entry.type == EntryType.INITIAL_BALANCE
            HistoryTypeFilter.VAULT -> entry.vaultId != null
            HistoryTypeFilter.ADJUSTMENT -> entry.type == EntryType.RECONCILIATION_ADJUSTMENT || entry.type == EntryType.REVERSAL || entry.type == EntryType.WALLET_TRANSFER || entry.type == EntryType.CURRENCY_EXCHANGE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.ledgerHistoryTitle,
            subtitle = strings.ledgerHistorySubtitle,
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showPurgeDialog = true }) {
                    Icon(PlozaIconCatalog.Delete, "Nettoyer l'historique ancien", tint = c.textSecondary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "filters_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher motif, note, #tag, montant...") },
                        singleLine = true,
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(PlozaIconCatalog.Close, strings.close, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CurrencySwitch(
                            selected = currency,
                            onSelect = {
                                currency = it
                                selectedCategoryOrSourceId = null
                                errorMsg = null
                            }
                        )
                        SegmentedPillRow(
                            items = HistoryWindowFilter.entries,
                            selected = windowFilter,
                            label = {
                                when (it) {
                                    HistoryWindowFilter.DAYS_7 -> "7 j"
                                    HistoryWindowFilter.DAYS_30 -> "30 j"
                                    HistoryWindowFilter.ALL -> "Tout"
                                }
                            },
                            onSelect = { windowFilter = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SegmentedPillRow(
                        items = HistoryTypeFilter.entries,
                        selected = typeFilter,
                        label = {
                            when (it) {
                                HistoryTypeFilter.ALL -> "Tout"
                                HistoryTypeFilter.EXPENSE -> strings.expensesKpi
                                HistoryTypeFilter.INCOME -> strings.incomeKpi
                                HistoryTypeFilter.VAULT -> strings.vaultsTitle
                                HistoryTypeFilter.ADJUSTMENT -> "Ajust."
                            }
                        },
                        onSelect = { typeFilter = it; selectedCategoryOrSourceId = null }
                    )

                    if (availableCatalogChips.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(
                                text = "Toutes sources/cat.",
                                tone = if (selectedCategoryOrSourceId == null) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { selectedCategoryOrSourceId = null }
                            )
                            availableCatalogChips.forEach { cat ->
                                StatusChip(
                                    text = strings.localizedCatalogName(cat),
                                    tone = if (selectedCategoryOrSourceId == cat.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    icon = PlozaIconCatalog.resolve(cat.iconKey),
                                    onClick = {
                                        selectedCategoryOrSourceId = if (selectedCategoryOrSourceId == cat.id) null else cat.id
                                    }
                                )
                            }
                        }
                    }

                    if (availableTags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableTags.forEach { tag ->
                                StatusChip(
                                    text = "#$tag",
                                    tone = if (selectedTag == tag) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    icon = PlozaIconCatalog.Tag,
                                    onClick = { selectedTag = if (selectedTag == tag) null else tag }
                                )
                            }
                        }
                    }

                    InlineValidationBanner(errorMsg)
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty_history") {
                    EmptyStateCard(
                        title = "0 écriture (${currency.code})",
                        description = strings.ledgerHistorySubtitle,
                        icon = PlozaIconCatalog.History
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    val netDelta = entry.signedFreeDeltaMinor + entry.signedVaultDeltaMinor
                    val vaultName = entry.vaultId?.let { id -> state.vaults.firstOrNull { it.id == id }?.name }
                    val walletName = entry.walletId?.let { id -> walletMap[id] }?.let(strings::localizedWalletName)
                    val catItem = entry.categoryOrSourceId?.let { id -> state.categoriesAndSources.firstOrNull { it.id == id } }
                    val title = entry.motif ?: catItem?.let(strings::localizedCatalogName) ?: entry.categoryOrSourceName ?: entry.type.name
                    val editable = PlozaLedgerEngine.canModifyEntry(entry, todayEpochDay)

                    PlozaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = PlozaIconCatalog.resolve(catItem?.iconKey ?: if (entry.vaultId != null) "savings" else "wallet"),
                                contentDescription = null,
                                tint = if (entry.isReversed) c.textSecondary else c.accentPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        entry.type == EntryType.ZERO_SPEND_CHECKIN -> "0 ${currency.code} · ${strings.nothingSpentToday}"
                                        entry.type == EntryType.WALLET_TRANSFER || netDelta == 0L -> "⇄ ${MoneyFormatter.format(entry.amountMinor, entry.currency)}"
                                        else -> MoneyFormatter.format(netDelta, entry.currency, showSign = true)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.isReversed) c.textSecondary else c.textPrimary
                                )
                                Text(
                                    text = buildString {
                                        append(title)
                                        if (walletName != null) append(" · $walletName")
                                        if (vaultName != null) append(" · $vaultName")
                                        if (entry.tags.isNotEmpty()) append(" · ${entry.tags.joinToString(" ") { "#$it" }}")
                                        append(" · ")
                                        append(formatEpochDay(entry.dateEpochDay, todayEpochDay, strings))
                                        if (entry.isReversed) append(" · Annulée")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                            if (!entry.receiptImagePath.isNullOrBlank()) {
                                IconButton(onClick = { previewReceiptPath = entry.receiptImagePath }) {
                                    Icon(PlozaIconCatalog.Photo, strings.receiptPhotoLabel, tint = c.accentPrimary, modifier = Modifier.size(19.dp))
                                }
                            }
                            if (!entry.voiceMemoPath.isNullOrBlank()) {
                                val path = entry.voiceMemoPath
                                val isExpanded = playingVoicePath == path
                                IconButton(onClick = {
                                    if (isExpanded) {
                                        voicePlayer.stop()
                                        playingVoicePath = null
                                    } else {
                                        playingVoicePath = path
                                        voicePlayer.togglePlayPause(path) {}
                                    }
                                }) {
                                    Icon(
                                        if (isExpanded) PlozaIconCatalog.Close else PlozaIconCatalog.Play,
                                        strings.voiceMemoLabel,
                                        tint = c.accentPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (editable) {
                                IconButton(onClick = { onEditEntry(entry) }) {
                                    Icon(PlozaIconCatalog.Edit, strings.edit, tint = c.accentPrimary, modifier = Modifier.size(19.dp))
                                }
                            }
                            if (!entry.isReversed && entry.type != EntryType.REVERSAL) {
                                IconButton(onClick = {
                                    val res = onReverseEntry(entry)
                                    errorMsg = if (res.isValid) null else res.errorMessage
                                }) {
                                    Icon(PlozaIconCatalog.Undo, strings.cancel, tint = c.textSecondary, modifier = Modifier.size(19.dp))
                                }
                            } else {
                                IconButton(onClick = { deleteEntryTarget = entry }) {
                                    Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (!entry.voiceMemoPath.isNullOrBlank() && playingVoicePath == entry.voiceMemoPath) {
                            Spacer(Modifier.height(10.dp))
                            AudioMemoPlayerBar(
                                audioPath = entry.voiceMemoPath,
                                player = voicePlayer,
                                strings = strings
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    deleteEntryTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteEntryTarget = null },
            title = { Text("Supprimer du journal ?") },
            text = {
                Text(
                    "Cette écriture annulée sera retirée définitivement de votre historique sans modifier vos soldes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onDeleteCleanedEntry(target)
                    errorMsg = if (res.isValid) null else res.errorMessage
                    deleteEntryTarget = null
                }) { Text(strings.delete, color = c.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteEntryTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showPurgeDialog) {
        var selectedDays by remember { mutableStateOf(90L) }
        AlertDialog(
            onDismissRequest = { showPurgeDialog = false },
            title = { Text("Nettoyer l'historique ancien") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Supprime les anciennes lignes détaillées tout en conservant exactement vos soldes actuels (portefeuilles et coffres) via un report consolidé.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    SegmentedPillRow(
                        items = listOf(30L, 90L, 365L),
                        selected = selectedDays,
                        label = { d ->
                            when (d) {
                                30L -> "> 1 mois"
                                90L -> "> 3 mois"
                                else -> "> 1 an"
                            }
                        },
                        onSelect = { selectedDays = it }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onPurgeOldHistory(todayEpochDay - selectedDays)
                    errorMsg = if (res.isValid) null else res.errorMessage
                    showPurgeDialog = false
                }) { Text("Nettoyer", color = c.error) }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    previewReceiptPath?.let { path ->
        val bmp = remember(path) { LocalMediaManager.loadBitmapThumbnail(path, maxDim = 1024) }
        AlertDialog(
            onDismissRequest = { previewReceiptPath = null },
            title = { Text(strings.receiptPhotoLabel) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = strings.receiptPhotoLabel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text("Image introuvable sur l'appareil.")
                }
            },
            confirmButton = {
                TextButton(onClick = { previewReceiptPath = null }) { Text(strings.close) }
            }
        )
    }
}
