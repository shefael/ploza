package com.ploza.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ploza.app.data.BiometricAuthHelper
import com.ploza.app.data.PlozaAppState
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.CategoryOrSource
import com.ploza.app.domain.Currency
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.NotificationPref
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ReportPeriod
import com.ploza.app.domain.ThemeMode
import com.ploza.app.domain.ValidationResult
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.IconPickerGrid
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.NonIntrusiveAdSlot
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaProgressBar
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.components.formatEpochDay
import com.ploza.app.ui.theme.PlozaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * F09 / RG01 / RG13 : Rapports & Analyses (Hebdo, Mensuel, Annuel, Période libre, Coffres),
 * strictement séparés par devise, avec Top 3 hebdo, épargne par coffre, comparaison mois par mois
 * et une seule recommandation factuelle en conclusion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsAnalyticsScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    isOfflineOrAirplane: Boolean
) {
    val c = PlozaTheme.colors
    var period by remember { mutableStateOf(ReportPeriod.MONTHLY) }
    var currency by remember { mutableStateOf(Currency.FC) }
    var customStartDay by remember(todayEpochDay) { mutableLongStateOf(todayEpochDay - 29L) }
    var customEndDay by remember(todayEpochDay) { mutableLongStateOf(todayEpochDay) }

    val report = remember(
        state.entries,
        state.vaults,
        state.milestones,
        state.reconciliations,
        state.categoriesAndSources,
        state.language,
        currency,
        period,
        customStartDay,
        customEndDay,
        todayEpochDay
    ) {
        PlozaLedgerEngine.generateReport(
            currency = currency,
            period = period,
            entries = state.entries,
            vaults = state.vaults,
            milestones = state.milestones,
            reconciliations = state.reconciliations,
            categoriesCatalog = state.categoriesAndSources,
            todayEpochDay = todayEpochDay,
            customStartEpochDay = if (period == ReportPeriod.CUSTOM) customStartDay else null,
            customEndEpochDay = if (period == ReportPeriod.CUSTOM) customEndDay else null,
            language = state.language
        )
    }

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
            Text(strings.reportsTitle, style = MaterialTheme.typography.headlineLarge, color = c.textPrimary)
            CurrencySwitch(selected = currency, onSelect = { currency = it })
        }

        // Onglets de périodes défilables sans troncature sur petits écrans (360dp / fontScale 1.3)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ReportPeriod.entries) { p ->
                val active = p == period
                val shape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (active) c.segmentActiveBg else c.subtleSurface)
                        .border(
                            width = 1.dp,
                            color = if (active) c.borderStrong else c.borderDefault,
                            shape = shape
                        )
                        .clickable { period = p }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.periodLabel(p),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (active) c.textPrimary else c.textSecondary
                    )
                }
            }
        }

        if (period == ReportPeriod.CUSTOM) {
            PlozaCard(backgroundColor = c.subtleSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatEpochDay(customStartDay, todayEpochDay, strings)} → ${formatEpochDay(customEndDay, todayEpochDay, strings)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Text(
                        text = "${(customEndDay - customStartDay + 1L).coerceAtLeast(1L)} j",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accentPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(14L, 30L, 60L, 90L, 180L).forEach { span ->
                        val active = (customEndDay == todayEpochDay && (customEndDay - customStartDay + 1L) == span)
                        StatusChip(
                            text = "$span j",
                            tone = if (active) StatusTone.ACCENT else StatusTone.NEUTRAL,
                            onClick = {
                                customEndDay = todayEpochDay
                                customStartDay = todayEpochDay - (span - 1L)
                            }
                        )
                    }
                    StatusChip(
                        text = "Début −7j",
                        tone = StatusTone.NEUTRAL,
                        onClick = { customStartDay -= 7L }
                    )
                    StatusChip(
                        text = "Début +7j",
                        tone = StatusTone.NEUTRAL,
                        onClick = { customStartDay = (customStartDay + 7L).coerceAtMost(customEndDay) }
                    )
                }
            }
        }

        // 3 KPIs strictement mono-devise (RG01)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMiniCard(
                label = strings.expensesKpi,
                value = MoneyFormatter.format(report.totalExpensesMinor, currency),
                modifier = Modifier.weight(1f)
            )
            KpiMiniCard(
                label = strings.incomeKpi,
                value = MoneyFormatter.format(report.totalIncomeMinor, currency),
                modifier = Modifier.weight(1f)
            )
            KpiMiniCard(
                label = "${strings.savedKpi} (${report.savingsRatePercent}%)",
                value = MoneyFormatter.format(report.totalSavedMinor, currency),
                modifier = Modifier.weight(1f)
            )
        }

        // V2 (P5) : Indicateur Cash-Flow net (Entrées − Sorties)
        PlozaCard(backgroundColor = c.subtleSurface) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${strings.netCashFlowLabel} (${strings.incomeKpi} − ${strings.expensesKpi})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Text(
                    MoneyFormatter.format(report.netCashFlowMinor, currency, showSign = true),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = when {
                        report.netCashFlowMinor > 0L -> c.success
                        report.netCashFlowMinor < 0L -> c.error
                        else -> c.textPrimary
                    }
                )
            }
        }

        if (period == ReportPeriod.CALENDAR) {
            MonthlyCalendarReportSection(
                state = state,
                currency = currency,
                strings = strings,
                todayEpochDay = todayEpochDay
            )
        } else if (period == ReportPeriod.VAULTS) {
            PlozaCard {
                Text(
                    "${strings.savingsByVaultTitle} (${currency.code})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                if (report.vaultSummaries.isEmpty()) {
                    Text(
                        "0 ${strings.vaultsTitle.lowercase()} (${currency.code}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                } else {
                    report.vaultSummaries.forEach { vs ->
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        PlozaIconCatalog.resolve(vs.vault.iconKey),
                                        contentDescription = null,
                                        tint = c.accentPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(vs.vault.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                }
                                if (vs.vault.targetMinor != null) {
                                    Text(
                                        "${vs.percentage} %",
                                        color = if (vs.isGoalReached) c.success else c.accentPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (vs.vault.targetMinor != null) {
                                PlozaProgressBar(
                                    fraction = (vs.percentage / 100f).coerceIn(0f, 1f),
                                    isOverflow = vs.overflowMinor > 0L
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = buildString {
                                    append(MoneyFormatter.format(vs.currentMinor, currency))
                                    vs.vault.targetMinor?.let {
                                        append(" / ")
                                        append(MoneyFormatter.format(it, currency))
                                    }
                                    append(" · ✓ ${vs.checkedCount} · ! ${vs.missedCount}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            vs.projectedCompletionEpochDay?.let { proj ->
                                Text(
                                    text = "→ ${formatEpochDay(proj, todayEpochDay, strings)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                        }
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                }
            }
        } else {
            // F09 Hebdo : Top 3 catégories mis en avant
            if (period == ReportPeriod.WEEKLY && report.top3ExpenseCategories.isNotEmpty()) {
                PlozaCard(backgroundColor = c.subtleSurface) {
                    Text(
                        "${strings.top3CategoriesTitle} (${currency.code})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    report.top3ExpenseCategories.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                StatusChip(text = "#${idx + 1}", tone = StatusTone.ACCENT)
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    PlozaIconCatalog.resolve(cat.iconKey),
                                    contentDescription = null,
                                    tint = c.accentPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            }
                            Text(
                                "${MoneyFormatter.format(cat.amountMinor, currency)} (${cat.percent}%)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary
                            )
                        }
                    }
                }
            }

            // Dépenses par catégorie
            PlozaCard {
                Text(
                    "${strings.expensesByCategoryTitle} (${currency.code})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                if (report.expenseCategories.isEmpty()) {
                    Text("0 ${strings.expensesKpi.lowercase()}.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                } else {
                    report.expenseCategories.forEach { cat ->
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        PlozaIconCatalog.resolve(cat.iconKey),
                                        contentDescription = null,
                                        tint = c.accentPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                }
                                Text(
                                    "${MoneyFormatter.format(cat.amountMinor, currency)} (${cat.percent} %)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.borderDefault)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((cat.percent / 100f).coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.accentChart)
                                )
                            }
                        }
                    }
                }
            }

            // Revenus par source
            if (report.incomeSources.isNotEmpty()) {
                PlozaCard {
                    Text(
                        "${strings.incomeBySourceTitle} (${currency.code})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    report.incomeSources.forEach { src ->
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        PlozaIconCatalog.resolve(src.iconKey),
                                        contentDescription = null,
                                        tint = c.success,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(src.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                }
                                Text(
                                    "${MoneyFormatter.format(src.amountMinor, currency)} (${src.percent} %)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.borderDefault)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((src.percent / 100f).coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.success)
                                )
                            }
                        }
                    }
                }
            }

            // Épargne par coffre sur la période
            if (report.vaultPeriodSavings.isNotEmpty()) {
                PlozaCard {
                    Text(
                        "${strings.savingsByVaultTitle} (${currency.code})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    report.vaultPeriodSavings.forEach { vps ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(vps.vaultName, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "${strings.reserved} : ${MoneyFormatter.format(vps.currentBalanceMinor, currency)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                            Text(
                                MoneyFormatter.format(vps.savedInPeriodMinor, currency, showSign = true),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (vps.savedInPeriodMinor > 0L) c.success else c.textSecondary
                            )
                        }
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                }
            }

            // Comparaison mois par mois (Mensuel / Annuel / Période libre)
            if (period != ReportPeriod.WEEKLY && report.monthlyTrends.isNotEmpty()) {
                val maxMonthVal = report.monthlyTrends
                    .maxOf { maxOf(it.incomeMinor, it.expenseMinor, it.savedMinor) }
                    .coerceAtLeast(1L)

                PlozaCard {
                    Text(
                        "${strings.monthlyComparisonTitle} (${currency.code})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    report.monthlyTrends.forEach { pt ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    pt.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary
                                )
                                Text(
                                    "+${MoneyFormatter.formatBare(pt.incomeMinor)} / −${MoneyFormatter.formatBare(pt.expenseMinor)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            if (pt.incomeMinor > 0L) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((pt.incomeMinor.toFloat() / maxMonthVal.toFloat()).coerceIn(0.03f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.success)
                                )
                                Spacer(Modifier.height(3.dp))
                            }
                            if (pt.expenseMinor > 0L) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((pt.expenseMinor.toFloat() / maxMonthVal.toFloat()).coerceIn(0.03f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.accentChart)
                                )
                            }
                            if (pt.incomeMinor == 0L && pt.expenseMinor == 0L) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(0.04f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.borderDefault)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Écarts ajustés Détective (RG11) & taux d'épargne
        PlozaCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${strings.adjustmentsInPeriodLabel} (${currency.code})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Text(
                    "${MoneyFormatter.format(report.totalAdjustmentsMinor, currency, showSign = true)} (${report.adjustmentCount})",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (report.adjustmentCount > 0) c.warning else c.textPrimary
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.savingsRateLabel, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Text(
                    "${report.savingsRatePercent} %",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
            }
        }

        // 1 seule recommandation factuelle en conclusion (F09)
        PlozaCard(backgroundColor = c.subtleSurface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(PlozaIconCatalog.Lightbulb, null, tint = c.accentPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.recommendationTitle, style = MaterialTheme.typography.titleMedium, color = c.chipActiveFg)
            }
            Spacer(Modifier.height(6.dp))
            Text(report.singleRecommendation, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
        }

        NonIntrusiveAdSlot(
            isOfflineOrAirplane = isOfflineOrAirplane,
            consentGranted = state.adConsentGranted
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MonthlyCalendarReportSection(
    state: PlozaAppState,
    currency: Currency,
    strings: PlozaStrings,
    todayEpochDay: Long
) {
    val c = PlozaTheme.colors
    var monthOffset by remember { mutableIntStateOf(0) }
    val currentYm = remember(todayEpochDay, monthOffset) {
        YearMonth.from(LocalDate.ofEpochDay(todayEpochDay)).plusMonths(monthOffset.toLong())
    }
    var selectedDay by remember(currentYm) {
        mutableLongStateOf(
            if (monthOffset == 0) todayEpochDay else currentYm.atDay(1).toEpochDay()
        )
    }

    val dailyMap = remember(state.entries, currency, currentYm) {
        PlozaLedgerEngine.computeMonthlyCalendar(currency, currentYm, state.entries)
    }
    val locale = when (strings.language) {
        AppLanguage.EN -> Locale.ENGLISH
        AppLanguage.SW -> Locale.forLanguageTag("sw")
        AppLanguage.FR -> Locale.FRENCH
    }
    val monthTitle = remember(currentYm, locale) {
        currentYm.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)).replaceFirstChar { it.uppercase() }
    }

    val firstDayOfWeekOffset = (currentYm.atDay(1).dayOfWeek.value - 1) // 0 = Lundi .. 6 = Dimanche
    val daysInMonth = currentYm.lengthOfMonth()
    val totalCells = ((firstDayOfWeekOffset + daysInMonth + 6) / 7) * 7

    PlozaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { monthOffset -= 1 }) { Text("←", color = c.accentPrimary) }
            Text(monthTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            TextButton(onClick = { if (monthOffset < 0) monthOffset += 1 }) {
                Text("→", color = if (monthOffset < 0) c.accentPrimary else c.textSecondary)
            }
        }
        Spacer(Modifier.height(6.dp))
        val dayHeaders = listOf("L", "M", "M", "J", "V", "S", "D")
        Row(Modifier.fillMaxWidth()) {
            dayHeaders.forEach { h ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(h, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        for (week in 0 until (totalCells / 7)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (dow in 0..6) {
                    val cellIdx = week * 7 + dow
                    val dayNum = cellIdx - firstDayOfWeekOffset + 1
                    if (dayNum !in 1..daysInMonth) {
                        Spacer(Modifier.weight(1f).height(44.dp))
                    } else {
                        val epoch = currentYm.atDay(dayNum).toEpochDay()
                        val pt = dailyMap[epoch]
                        val isSel = epoch == selectedDay
                        val isToday = epoch == todayEpochDay
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSel -> c.chipActiveBg
                                        isToday -> c.subtleSurface
                                        else -> c.cardSurface
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isSel) c.accentPrimary else c.borderDefault,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedDay = epoch }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                dayNum.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSel) c.accentPrimary else c.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                if ((pt?.incomeMinor ?: 0L) > 0L) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(c.success))
                                }
                                if ((pt?.expenseMinor ?: 0L) > 0L) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(c.error))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val dayEntries = remember(state.entries, currency, selectedDay) {
        state.entries.filter {
            it.currency == currency && !it.isReversed && it.type != EntryType.REVERSAL && it.dateEpochDay == selectedDay
        }
    }
    val selectedPoint = dailyMap[selectedDay]

    PlozaCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatEpochDay(selectedDay, todayEpochDay, strings),
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary
            )
            Text(
                "+${MoneyFormatter.formatBare(selectedPoint?.incomeMinor ?: 0L)} / −${MoneyFormatter.format(selectedPoint?.expenseMinor ?: 0L, currency)}",
                style = MaterialTheme.typography.labelLarge,
                color = c.textSecondary
            )
        }
        Spacer(Modifier.height(8.dp))
        if (dayEntries.isEmpty()) {
            Text("0 opération ce jour.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        } else {
            dayEntries.forEach { entry ->
                val net = entry.signedFreeDeltaMinor + entry.signedVaultDeltaMinor
                val title = entry.motif ?: entry.categoryOrSourceName ?: entry.type.name
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                    Text(
                        MoneyFormatter.format(net, currency, showSign = true),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (net >= 0L) c.success else c.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    val c = PlozaTheme.colors
    PlozaCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * F10 / F11 / F12 : Paramètres, horaires des 9 notifications, sécurité PIN/biométrie/auto-lock
 * et sauvegarde/restauration d'un vrai fichier chiffré `.plz` (AES-256-GCM) via SAF Android.
 */
@Composable
fun SettingsScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onIndicativeRateChange: (Boolean, Double) -> Unit,
    onUpdateNotificationPref: (NotificationPref) -> Unit,
    onAutoLockMinutesChange: (Int) -> Unit,
    onChangePin: (String, String) -> ValidationResult,
    onBiometricChange: (Boolean) -> Unit,
    onScreenPrivacyChange: (Boolean) -> Unit = {},
    onSensitiveContentVisible: (Boolean) -> Unit = {},
    onAdConsentChange: (Boolean) -> Unit,
    onExportBackupBytes: suspend (String) -> Result<ByteArray>,
    onImportBackupBytes: suspend (ByteArray, String) -> Result<Unit>,
    onExportCsvBytes: suspend () -> Result<ByteArray>,
    onOpenCategoriesSources: () -> Unit
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val biometricSupported = remember(context) { BiometricAuthHelper.isAvailable(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showRecoveryCode by remember { mutableStateOf(false) }
    var editingTimePref by remember { mutableStateOf<NotificationPref?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(showPinDialog, showRecoveryCode, showExportDialog, showImportDialog) {
        onSensitiveContentVisible(showPinDialog || showRecoveryCode || showExportDialog || showImportDialog)
    }
    DisposableEffect(Unit) {
        onDispose { onSensitiveContentVisible(false) }
    }

    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingCsvBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var backupFeedback by remember { mutableStateOf<String?>(null) }
    var backupError by remember { mutableStateOf<String?>(null) }

    val createCsvFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingCsvBytes
        pendingCsvBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                            out.flush()
                        } ?: error("Impossible d'écrire le fichier CSV.")
                    }
                }
                res.onSuccess {
                    backupError = null
                    backupFeedback = "Export CSV enregistré (compatible Excel / Google Sheets)."
                }.onFailure {
                    backupError = it.localizedMessage ?: "Échec d'export CSV."
                }
            }
        }
    }

    val createPlzFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                            out.flush()
                        } ?: error("Impossible d'écrire le fichier .plz.")
                    }
                }
                res.onSuccess {
                    backupError = null
                    backupFeedback = "Sauvegarde chiffrée (.plz) enregistrée."
                }.onFailure {
                    backupError = it.localizedMessage ?: "Échec d'écriture du fichier .plz."
                }
            }
        }
    }

    val openPlzFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Impossible de lire le fichier sélectionné.")
                    }
                }
                readRes.onSuccess { bytes ->
                    pendingImportBytes = bytes
                    backupError = null
                    showImportDialog = true
                }.onFailure {
                    backupError = it.localizedMessage ?: "Fichier illisible."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(title = strings.settingsTitle, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Langue, Apparence, Taux indicatif & Catégories/Sources (F11)
            PlozaCard {
                Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                SegmentedPillRow(
                    items = AppLanguage.entries,
                    selected = state.language,
                    label = { "${it.shortLabel} · ${it.displayName}" },
                    onSelect = onLanguageChange
                )
                Spacer(Modifier.height(14.dp))
                Text(strings.appearanceLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                SegmentedPillRow(
                    items = ThemeMode.entries,
                    selected = state.themeMode,
                    label = { strings.themeLabel(it) },
                    onSelect = onThemeModeChange
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(strings.indicativeRateTitle, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                        Text(strings.indicativeRateSubtitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    }
                    Switch(
                        checked = state.indicativeRateEnabled,
                        onCheckedChange = { onIndicativeRateChange(it, state.indicativeRateFcPerUsd) },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }
                if (state.indicativeRateEnabled) {
                    var rateInput by remember(state.indicativeRateFcPerUsd) {
                        mutableStateOf(
                            if (state.indicativeRateFcPerUsd % 1.0 == 0.0) {
                                state.indicativeRateFcPerUsd.toLong().toString()
                            } else {
                                state.indicativeRateFcPerUsd.toString()
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rateInput,
                            onValueChange = { rateInput = it },
                            label = { Text("1 USD = ? FC") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val parsed = rateInput.replace(",", ".").toDoubleOrNull()
                            if (parsed != null && parsed > 0.0) {
                                onIndicativeRateChange(true, parsed)
                            }
                        }) {
                            Text(strings.save, color = c.accentPrimary)
                        }
                    }
                }
                HorizontalDivider(color = c.borderDefault, modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategoriesSources() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.categoriesAndSourcesTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                }
            }

            // Notifications & Horaires configurables regroupés dans une sous-vue dédiée (allègement V3)
            val enabledNotifsCount = state.notificationPrefs.count { it.enabled }
            PlozaCard(onClick = { showNotificationsSheet = true }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(PlozaIconCatalog.Notifications, null, tint = c.textPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Notifications & horaires",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = "$enabledNotifsCount / ${state.notificationPrefs.size} rappels actifs",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                    Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                }
            }

            // Sécurité & Sauvegarde chiffrée (.plz AES-256-GCM) (F12)
            PlozaCard {
                Text(strings.securityAndDataSection, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(10.dp))

                Text(strings.autoLockLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(6.dp))
                val lockOptions = listOf(0, 1, 2, 5, 15)
                SegmentedPillRow(
                    items = lockOptions,
                    selected = if (state.autoLockMinutes in lockOptions) state.autoLockMinutes else 2,
                    label = { min -> if (min == 0) "0m" else "${min}m" },
                    onSelect = onAutoLockMinutesChange
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPinDialog = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(PlozaIconCatalog.Lock, null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.changePinLabel, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                    }
                    Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                }

                if (biometricSupported) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(PlozaIconCatalog.Fingerprint, null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.enableBiometric, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        }
                        Switch(
                            checked = state.biometricEnabled,
                            onCheckedChange = onBiometricChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(PlozaIconCatalog.Hidden, null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Bloquer les captures d'écran", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            Text("Empêche les captures partout (toujours actif sur PIN et code de récupération)", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        }
                    }
                    Switch(
                        checked = state.screenPrivacyEnabled,
                        onCheckedChange = onScreenPrivacyChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }

                if (state.recoveryCode.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRecoveryCode = !showRecoveryCode }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Code de récupération PIN", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            Text(
                                text = if (showRecoveryCode) state.recoveryCode else "PLZ-••••-•••• (appuyer pour afficher)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (showRecoveryCode) c.textPrimary else c.textSecondary
                            )
                        }
                        Icon(
                            imageVector = if (showRecoveryCode) PlozaIconCatalog.Hidden else PlozaIconCatalog.Visible,
                            contentDescription = "Afficher le code de récupération",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlozaOutlineButton(
                        text = strings.exportEncryptedFileBtn,
                        icon = PlozaIconCatalog.ExportFile,
                        onClick = {
                            backupError = null
                            backupFeedback = null
                            showExportDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    PlozaOutlineButton(
                        text = strings.importEncryptedFileBtn,
                        icon = PlozaIconCatalog.ImportFile,
                        onClick = {
                            backupError = null
                            backupFeedback = null
                            openPlzFileLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                PlozaOutlineButton(
                    text = strings.exportCsvBtn,
                    icon = PlozaIconCatalog.CsvTable,
                    onClick = {
                        backupError = null
                        backupFeedback = null
                        scope.launch {
                            onExportCsvBytes().onSuccess { bytes ->
                                pendingCsvBytes = bytes
                                createCsvFileLauncher.launch("ploza_journal_${LocalDate.now()}.csv")
                            }.onFailure {
                                backupError = it.localizedMessage ?: "Échec de génération CSV."
                            }
                        }
                    }
                )
                backupFeedback?.let {
                    Spacer(Modifier.height(6.dp))
                    StatusChip(text = it, tone = StatusTone.SUCCESS, icon = PlozaIconCatalog.CheckCircle)
                }
                InlineValidationBanner(backupError)
                Spacer(Modifier.height(6.dp))
                Text(
                    strings.localDataNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
            }

            // Consentement publicitaire non intrusif (Section 8)
            PlozaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(PlozaIconCatalog.Shield, null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adConsentLabel, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                    }
                    Switch(
                        checked = state.adConsentGranted,
                        onCheckedChange = onAdConsentChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showNotificationsSheet) {
        AlertDialog(
            onDismissRequest = { showNotificationsSheet = false },
            title = { Text("Notifications & horaires") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.notificationPrefs.forEach { pref ->
                        val (title, hint) = strings.notificationTitleAndHint(pref.type)
                        val timeLabel = "${pref.hour.toString().padStart(2, '0')}:${pref.minute.toString().padStart(2, '0')}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                Text(hint, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                            if (pref.type.isConfigurableTime) {
                                StatusChip(
                                    text = timeLabel,
                                    tone = if (pref.enabled) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    icon = PlozaIconCatalog.Schedule,
                                    onClick = { editingTimePref = pref }
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Switch(
                                checked = pref.enabled,
                                onCheckedChange = { onUpdateNotificationPref(pref.copy(enabled = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                            )
                        }
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsSheet = false }) {
                    Text(strings.close)
                }
            }
        )
    }

    // Dialogue d'édition de l'horaire d'un rappel F10
    editingTimePref?.let { pref ->
        val (title, _) = strings.notificationTitleAndHint(pref.type)
        var hour by remember(pref) { mutableIntStateOf(pref.hour) }
        var minute by remember(pref) { mutableIntStateOf(pref.minute) }
        AlertDialog(
            onDismissRequest = { editingTimePref = null },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.displaySmall,
                        color = c.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("−1 h") }
                        TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1 h") }
                        TextButton(onClick = { minute = (minute + 45) % 60 }) { Text("−15 m") }
                        TextButton(onClick = { minute = (minute + 15) % 60 }) { Text("+15 m") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateNotificationPref(pref.copy(hour = hour, minute = minute, enabled = true))
                    editingTimePref = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingTimePref = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showPinDialog) {
        var oldPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(strings.changePinLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.hasPin) {
                        OutlinedTextField(
                            value = oldPin,
                            onValueChange = { oldPin = it.filter(Char::isDigit).take(6) },
                            label = { Text(strings.unlockTitle) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                        )
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(6) },
                        label = { Text(strings.pinLabel) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onChangePin(oldPin, newPin)
                    if (res.isValid) showPinDialog = false else err = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showExportDialog) {
        var password by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) showExportDialog = false },
            title = { Text(strings.exportEncryptedFileBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "AES-256-GCM · PBKDF2-HMAC-SHA256 (100 000 itérations)",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; err = null },
                        label = { Text("Mot de passe / Password (≥ 4)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        err = null
                        scope.launch {
                            val result = onExportBackupBytes(password)
                            busy = false
                            result.onSuccess { bytes ->
                                pendingExportBytes = bytes
                                showExportDialog = false
                                createPlzFileLauncher.launch("ploza_backup_${LocalDate.now()}.plz")
                            }.onFailure {
                                err = it.message
                            }
                        }
                    }
                ) { Text(if (busy) "..." else strings.exportEncryptedFileBtn) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showExportDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showImportDialog) {
        var password by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    showImportDialog = false
                    pendingImportBytes = null
                }
            },
            title = { Text(strings.importEncryptedFileBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; err = null },
                        label = { Text("Mot de passe / Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val bytes = pendingImportBytes
                        if (bytes == null) {
                            showImportDialog = false
                            return@TextButton
                        }
                        busy = true
                        err = null
                        scope.launch {
                            val result = onImportBackupBytes(bytes, password)
                            busy = false
                            result.onSuccess {
                                pendingImportBytes = null
                                showImportDialog = false
                                backupFeedback = "Fichier .plz restauré."
                            }.onFailure {
                                err = "Mot de passe ou fichier .plz invalide."
                            }
                        }
                    }
                ) { Text(if (busy) "..." else strings.confirm) }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        showImportDialog = false
                        pendingImportBytes = null
                    }
                ) { Text(strings.cancel) }
            }
        )
    }
}

/**
 * F11 — CRUD & Masquage Catégories de dépenses / Sources de revenus (avec icônes Material).
 */
@Composable
fun CategoriesSourcesScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    onBack: () -> Unit,
    onAdd: (ItemKind, String, String) -> ValidationResult,
    onToggleHide: (CategoryOrSource) -> Unit,
    onDelete: (CategoryOrSource) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var activeKind by remember { mutableStateOf(ItemKind.EXPENSE_CATEGORY) }
    var showAddDialog by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val items = state.categoriesAndSources.filter { it.kind == activeKind }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.categoriesAndSourcesTitle,
            onBack = onBack,
            trailing = {
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.createNew.removePrefix("+ "), color = c.accentPrimary)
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
            SegmentedPillRow(
                items = listOf(ItemKind.EXPENSE_CATEGORY, ItemKind.INCOME_SOURCE),
                selected = activeKind,
                label = { if (it == ItemKind.EXPENSE_CATEGORY) strings.expensesKpi else strings.incomeKpi },
                onSelect = { activeKind = it; errorMsg = null }
            )
            PlozaCard(backgroundColor = c.subtleSurface) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(PlozaIconCatalog.Lock, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Les éléments déjà utilisés dans le journal peuvent être masqués afin de préserver l'historique.",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                }
            }
            InlineValidationBanner(errorMsg)
            PlozaCard {
                items.forEach { item ->
                    val displayName = strings.localizedCatalogName(item)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (item.isHidden) c.subtleSurface else c.chipActiveBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PlozaIconCatalog.resolve(item.iconKey),
                                contentDescription = displayName,
                                tint = if (item.isHidden) c.textSecondary else c.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (item.isHidden) c.textSecondary else c.textPrimary
                            )
                            Text(
                                text = "${item.usageCount} op(s)" + if (item.isHidden) " · Masqué" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                        }
                        if (item.usageCount == 0 && item.isCustom) {
                            IconButton(onClick = {
                                val res = onDelete(item)
                                if (!res.isValid) errorMsg = res.errorMessage
                            }) {
                                Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error)
                            }
                        }
                        Switch(
                            checked = !item.isHidden,
                            onCheckedChange = { onToggleHide(item) },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                        )
                    }
                    HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var iconKey by remember {
            mutableStateOf(if (activeKind == ItemKind.EXPENSE_CATEGORY) "shopping_bag" else "work")
        }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(strings.createNew) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = {
                            Text(if (activeKind == ItemKind.EXPENSE_CATEGORY) strings.categoryMandatory else strings.sourceMandatory)
                        },
                        singleLine = true
                    )
                    IconPickerGrid(selectedKey = iconKey, onSelectKey = { iconKey = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onAdd(activeKind, name, iconKey)
                    if (res.isValid) showAddDialog = false else errorMsg = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(strings.cancel) } }
        )
    }
}
