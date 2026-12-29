package com.ploza.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.data.PlozaAppState
import com.ploza.app.domain.BudgetHealth
import com.ploza.app.domain.Currency
import com.ploza.app.domain.CurrencyBalanceSummary
import com.ploza.app.domain.DebtStatus
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlannedStatus
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ValidationResult
import com.ploza.app.domain.WalletAccount
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.NonIntrusiveAdSlot
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaLogoMark
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.theme.PlozaTheme

/**
 * Accueil Soldes épuré (niveau produit financier moderne) :
 * - En-tête sobre avec logo P. et accès direct au Journal et aux Paramètres (zéro badge "Hors-ligne").
 * - Carte héroïque mono-devise focalisée + aperçu instantané de la seconde devise (séparation stricte USD / FC).
 * - Progressive disclosure pour la ventilation des portefeuilles, coffres et opérations sur solde libre.
 * - Un seul CTA marron principal (+ Dépense) accompagné d'actions secondaires neutres.
 */
@Composable
fun HomeBalancesScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    isOfflineOrAirplane: Boolean,
    onOpenExpense: () -> Unit,
    onOpenIncome: () -> Unit,
    onOpenVaults: () -> Unit,
    onOpenVaultDetail: (String) -> Unit,
    onOpenWallets: (Currency) -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenDetective: () -> Unit,
    onOpenArbitrage: (Currency, Long?, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlanning: () -> Unit,
    onOpenHistory: () -> Unit,
    onZeroSpendToday: () -> Unit,
    onToggleAmountsMasked: () -> Unit = {},
    onDeclareStartingMoney: (Long?, Long?, Long?, Long?) -> ValidationResult,
    onFreeBalanceAction: (Currency, Long, Boolean, String, String?) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var focusedCurrency by rememberSaveable { mutableStateOf(Currency.FC) }
    var freeDialogState by remember { mutableStateOf<Pair<Currency, Boolean>?>(null) }
    var showDeclareMoneyDialog by remember { mutableStateOf(false) }
    val masked = state.amountsMasked

    val primarySummary = if (focusedCurrency == Currency.FC) state.fcSummary else state.usdSummary
    val secondarySummary = if (focusedCurrency == Currency.FC) state.usdSummary else state.fcSummary

    val hasAnyInflowEver = remember(state.entries) {
        state.entries.any {
            !it.isReversed && (
                it.type == EntryType.INITIAL_BALANCE ||
                    it.type == EntryType.INCOME ||
                    it.type == EntryType.FREE_DEPOSIT ||
                    it.type == EntryType.VAULT_DEPOSIT
                )
        }
    }

    val todayEntries = remember(state.entries, todayEpochDay) {
        state.entries.filter {
            !it.isReversed &&
                it.type != EntryType.REVERSAL &&
                it.type != EntryType.ZERO_SPEND_CHECKIN &&
                it.dateEpochDay == todayEpochDay
        }
    }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    val primaryIndicativeLabel = remember(
        focusedCurrency,
        state.indicativeRateEnabled,
        state.indicativeRateFcPerUsd,
        primarySummary.generalBalanceMinor,
        masked
    ) {
        if (!state.indicativeRateEnabled || primarySummary.generalBalanceMinor == 0L || state.indicativeRateFcPerUsd <= 0.0) {
            null
        } else if (masked) {
            val targetCur = if (focusedCurrency == Currency.FC) Currency.USD else Currency.FC
            "${strings.indicativeEquivalentPrefix} · ${MoneyFormatter.formatMasked(targetCur)}"
        } else if (focusedCurrency == Currency.FC) {
            val eqUsd = MoneyFormatter.convertIndicative(primarySummary.generalBalanceMinor, state.indicativeRateFcPerUsd, Currency.FC)
            "${strings.indicativeEquivalentPrefix} · ${MoneyFormatter.format(eqUsd, Currency.USD)}"
        } else {
            val eqFc = MoneyFormatter.convertIndicative(primarySummary.generalBalanceMinor, state.indicativeRateFcPerUsd, Currency.USD)
            "${strings.indicativeEquivalentPrefix} · ${MoneyFormatter.format(eqFc, Currency.FC)}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // En-tête minimaliste : identité officielle + actions utilitaires sobres
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlozaLogoMark(size = 36.dp, cornerRadius = 10.dp, glyphPadding = 7.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "PLŌZA",
                    style = MaterialTheme.typography.titleLarge.copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = c.brandWordmark
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleAmountsMasked) {
                    Icon(
                        imageVector = if (masked) PlozaIconCatalog.Hidden else PlozaIconCatalog.Visible,
                        contentDescription = "Masquer les montants",
                        tint = c.textPrimary
                    )
                }
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        imageVector = PlozaIconCatalog.History,
                        contentDescription = strings.ledgerHistoryTitle,
                        tint = c.textPrimary
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = PlozaIconCatalog.Settings,
                        contentDescription = strings.settingsTitle,
                        tint = c.textPrimary
                    )
                }
            }
        }

        state.storeRecoveryNotice?.let { notice ->
            PlozaCard(backgroundColor = c.warningContainer, borderColor = c.warning) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.warning
                )
                Spacer(Modifier.height(10.dp))
                PlozaOutlineButton(
                    text = strings.importEncryptedFileBtn,
                    icon = PlozaIconCatalog.ImportFile,
                    onClick = onOpenSettings
                )
            }
        }

        if (state.isBackupReminderDue) {
            PlozaCard(backgroundColor = c.subtleSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Pensez à exporter une sauvegarde .plz",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = "Plus de 30 jours depuis votre dernière sauvegarde chiffrée.",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text("Sauvegarder", color = c.textPrimary)
                    }
                }
            }
        }

        // Invitation discrète si aucun solde initial n'a été déclaré
        if (!hasAnyInflowEver) {
            PlozaCard(backgroundColor = c.cardSurface) {
                Text(
                    text = strings.declareAvailableMoneyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.declareAvailableMoneyHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                PlozaOutlineButton(
                    text = strings.declareNowCta,
                    icon = PlozaIconCatalog.AddCircle,
                    onClick = { showDeclareMoneyDialog = true }
                )
            }
        }

        // Carte héroïque de la devise active (FC ou USD)
        HeroCurrencyBalanceCard(
            summary = primarySummary,
            selectedCurrency = focusedCurrency,
            onSelectCurrency = { focusedCurrency = it },
            strings = strings,
            amountsMasked = masked,
            indicativeLabel = primaryIndicativeLabel,
            onFreeAction = { isDeposit -> freeDialogState = focusedCurrency to isDeposit },
            onGlobalWithdrawal = { onOpenArbitrage(focusedCurrency, null, "") },
            onOpenWallets = { onOpenWallets(focusedCurrency) },
            onOpenVaultsTab = onOpenVaults,
            onOpenVault = onOpenVaultDetail
        )

        // Aperçu compact de la seconde devise (strictement séparée, bascule en 1 tap)
        SecondaryCurrencySummaryStrip(
            summary = secondarySummary,
            strings = strings,
            amountsMasked = masked,
            onClick = { focusedCurrency = secondarySummary.currency }
        )

        // Actions principales : seul "+ Dépense" porte le marron CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlozaPrimaryButton(
                text = strings.expenseAction,
                icon = PlozaIconCatalog.RemoveCircle,
                onClick = onOpenExpense,
                modifier = Modifier.weight(1f)
            )
            PlozaOutlineButton(
                text = strings.incomeAction,
                icon = PlozaIconCatalog.AddCircle,
                onClick = onOpenIncome,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            )
        }

        // Accès rapide secondaire sobre (Budgets, Dettes, Détective)
        val allBudgetStatuses = state.fcBudgetStatuses + state.usdBudgetStatuses
        val warningBudgetsCount = allBudgetStatuses.count { it.health != BudgetHealth.SAFE }
        val openDebtsCount = state.debts.count { it.status == DebtStatus.OPEN }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactToolTile(
                title = strings.budgetsTitle.substringBefore(" &"),
                icon = PlozaIconCatalog.Budget,
                badgeCount = warningBudgetsCount.takeIf { it > 0 },
                isWarningBadge = true,
                onClick = onOpenBudgets,
                modifier = Modifier.weight(1f)
            )
            CompactToolTile(
                title = strings.debtsTitle.substringBefore(" &"),
                icon = PlozaIconCatalog.Debt,
                badgeCount = openDebtsCount.takeIf { it > 0 },
                isWarningBadge = false,
                onClick = onOpenDebts,
                modifier = Modifier.weight(1f)
            )
            CompactToolTile(
                title = strings.detectiveAction,
                icon = PlozaIconCatalog.Detective,
                badgeCount = null,
                isWarningBadge = false,
                onClick = onOpenDetective,
                modifier = Modifier.weight(1f)
            )
        }

        // Section unifiée & calme : Aujourd'hui (Pointage, Échéances dues & Mouvements du jour)
        val dueMilestones = remember(state.milestones, state.vaults, todayEpochDay) {
            state.milestones.filter { ms ->
                (ms.status == MilestoneStatus.UPCOMING || ms.status == MilestoneStatus.MISSED) &&
                    ms.dueEpochDay <= todayEpochDay &&
                    state.vaults.any { it.id == ms.vaultId && !it.isArchived }
            }.take(3)
        }
        val duePlanned = remember(state.plannedExpenses, todayEpochDay) {
            state.plannedExpenses.filter {
                it.status == PlannedStatus.PENDING && it.dueEpochDay <= todayEpochDay
            }.take(3)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.todaySectionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary
            )
            if (todayEntries.isNotEmpty()) {
                TextButton(
                    onClick = onOpenHistory,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = strings.ledgerHistoryTitle,
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        PlozaCard(contentPadding = PaddingValues(16.dp)) {
            // Pointage rapide du soir
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (!state.todayZeroSpendLogged) onZeroSpendToday() else onOpenExpense()
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (state.todayZeroSpendLogged) c.successContainer else c.subtleSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlozaIconCatalog.CheckCircle,
                        contentDescription = null,
                        tint = if (state.todayZeroSpendLogged) c.success else c.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = strings.nothingSpentToday,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Text(
                        text = if (state.todayZeroSpendLogged) strings.eveningCheckinDone else strings.eveningCheckinPending,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.todayZeroSpendLogged) c.success else c.textSecondary
                    )
                }
                Icon(
                    imageVector = PlozaIconCatalog.ChevronRight,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Échéances de coffres dues aujourd'hui
            dueMilestones.forEach { ms ->
                val vault = state.vaults.firstOrNull { it.id == ms.vaultId }
                if (vault != null) {
                    HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenVaultDetail(vault.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = PlozaIconCatalog.resolve(vault.iconKey),
                            contentDescription = null,
                            tint = c.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${vault.name} · ${ms.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = MoneyFormatter.format(ms.plannedAmountMinor, vault.currency),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                        }
                        Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Dépenses planifiées arrivées à échéance
            duePlanned.forEach { p ->
                HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlanning() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(PlozaIconCatalog.NavPlanning, null, tint = c.warning, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.label, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(
                            text = MoneyFormatter.format(p.amountMinor, p.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                    }
                    Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                }
            }

            // Mouvements enregistrés aujourd'hui (sans bruit +0 / -0 quand vide)
            if (todayEntries.isNotEmpty()) {
                HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))
                todayEntries.take(5).forEachIndexed { idx, entry ->
                    if (idx > 0) Spacer(Modifier.height(10.dp))
                    val netDelta = entry.signedFreeDeltaMinor + entry.signedVaultDeltaMinor
                    val catItem = entry.categoryOrSourceId?.let { id -> state.categoriesAndSources.firstOrNull { it.id == id } }
                    val walletLabel = entry.walletId?.let { walletMap[it] }?.let(strings::localizedWalletName)
                    val title = entry.motif ?: catItem?.let(strings::localizedCatalogName) ?: entry.categoryOrSourceName ?: entry.type.name

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.subtleSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PlozaIconCatalog.resolve(catItem?.iconKey ?: "wallet"),
                                contentDescription = null,
                                tint = if (netDelta > 0L) c.success else c.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                walletLabel,
                                entry.tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" }
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (masked) {
                                MoneyFormatter.formatMasked(entry.currency)
                            } else if (entry.type == EntryType.WALLET_TRANSFER || entry.type == EntryType.VAULT_TRANSFER) {
                                "⇄ ${MoneyFormatter.format(entry.amountMinor, entry.currency)}"
                            } else {
                                MoneyFormatter.format(netDelta, entry.currency, showSign = true)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                netDelta > 0L -> c.success
                                else -> c.textPrimary
                            }
                        )
                    }
                }
            }
        }

        NonIntrusiveAdSlot(
            isOfflineOrAirplane = isOfflineOrAirplane,
            consentGranted = state.adConsentGranted
        )

        Spacer(Modifier.height(8.dp))
    }

    freeDialogState?.let { (currency, isDeposit) ->
        val currencyWallets = state.wallets.filter { it.currency == currency && !it.isArchived }
        FreeBalanceActionDialog(
            currency = currency,
            isDeposit = isDeposit,
            wallets = currencyWallets,
            strings = strings,
            onDismiss = { freeDialogState = null },
            onConfirm = { amountMinor, motif, walletId ->
                val res = onFreeBalanceAction(currency, amountMinor, isDeposit, motif, walletId)
                if (res.isValid) {
                    freeDialogState = null
                } else if (res.requiresArbitrage) {
                    freeDialogState = null
                    onOpenArbitrage(currency, amountMinor, motif)
                }
                res
            }
        )
    }

    if (showDeclareMoneyDialog) {
        DeclareStartingMoneyDialog(
            strings = strings,
            onDismiss = { showDeclareMoneyDialog = false },
            onConfirm = { fcCash, fcMomo, usdCash, usdMomo ->
                val res = onDeclareStartingMoney(fcCash, fcMomo, usdCash, usdMomo)
                if (res.isValid) showDeclareMoneyDialog = false
                res
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCurrencyBalanceCard(
    summary: CurrencyBalanceSummary,
    selectedCurrency: Currency,
    onSelectCurrency: (Currency) -> Unit,
    strings: PlozaStrings,
    amountsMasked: Boolean,
    indicativeLabel: String?,
    onFreeAction: (Boolean) -> Unit,
    onGlobalWithdrawal: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenVaultsTab: () -> Unit,
    onOpenVault: (String) -> Unit
) {
    val c = PlozaTheme.colors
    var showDetails by rememberSaveable { mutableStateOf(false) }

    PlozaCard(contentPadding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CurrencySwitch(
                selected = selectedCurrency,
                onSelect = onSelectCurrency
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.subtleSurface)
                    .clickable(onClick = onOpenWallets)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = PlozaIconCatalog.WalletSecondary,
                    contentDescription = null,
                    tint = c.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.walletsTitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = if (amountsMasked) MoneyFormatter.formatMasked(summary.currency)
            else MoneyFormatter.format(summary.generalBalanceMinor, summary.currency),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp, lineHeight = 42.sp),
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (indicativeLabel != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = indicativeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary
            )
        }

        Spacer(Modifier.height(18.dp))

        // Répartition Solde libre vs Réservé (sans caractères ASCII ├─ / └─)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.subtleSurface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenWallets)
            ) {
                Text(
                    text = strings.freeBalance,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (amountsMasked) MoneyFormatter.formatMasked(summary.currency)
                    else MoneyFormatter.format(summary.freeBalanceMinor, summary.currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .height(28.dp)
                    .background(c.borderDefault)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenVaultsTab)
            ) {
                Text(
                    text = strings.reserved,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (amountsMasked) MoneyFormatter.formatMasked(summary.currency)
                    else MoneyFormatter.format(summary.reservedBalanceMinor, summary.currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Progressive disclosure : ventilation détaillée des portefeuilles / coffres et opérations libres
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDetails = !showDetails }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showDetails) "Masquer la répartition" else "Répartition & ajustements",
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary
            )
            Text(
                text = if (showDetails) "−" else "+",
                style = MaterialTheme.typography.titleMedium,
                color = c.textSecondary
            )
        }

        AnimatedVisibility(visible = showDetails) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                if (summary.walletBalances.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.walletBalances.forEach { wb ->
                            val wAmt = if (amountsMasked) "••••" else MoneyFormatter.formatBare(wb.balanceMinor)
                            StatusChip(
                                text = "${strings.localizedWalletName(wb.wallet)} · $wAmt",
                                tone = StatusTone.NEUTRAL,
                                icon = PlozaIconCatalog.resolve(wb.wallet.iconKey),
                                onClick = onOpenWallets
                            )
                        }
                    }
                }
                if (summary.vaultBalances.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.vaultBalances.forEach { item ->
                            val vAmt = if (amountsMasked) "••••" else MoneyFormatter.formatBare(item.balanceMinor)
                            StatusChip(
                                text = "${item.vault.name} · $vAmt",
                                tone = StatusTone.ACCENT,
                                icon = PlozaIconCatalog.resolve(item.vault.iconKey),
                                onClick = { onOpenVault(item.vault.id) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { onFreeAction(true) }, modifier = Modifier.weight(1f)) {
                        Text(strings.depositFreeBtn, color = c.textPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    TextButton(onClick = { onFreeAction(false) }, modifier = Modifier.weight(1f)) {
                        Text(strings.withdrawFreeBtn, color = c.textPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    TextButton(onClick = onGlobalWithdrawal, modifier = Modifier.weight(1.3f)) {
                        Icon(PlozaIconCatalog.Arbitrage, null, tint = c.textPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            strings.globalWithdrawBtn,
                            color = c.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondaryCurrencySummaryStrip(
    summary: CurrencyBalanceSummary,
    strings: PlozaStrings,
    amountsMasked: Boolean,
    onClick: () -> Unit
) {
    val c = PlozaTheme.colors
    val freeText = if (amountsMasked) MoneyFormatter.formatMasked(summary.currency)
    else MoneyFormatter.format(summary.freeBalanceMinor, summary.currency)
    val totalText = if (amountsMasked) MoneyFormatter.formatMasked(summary.currency)
    else MoneyFormatter.format(summary.generalBalanceMinor, summary.currency)

    PlozaCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.subtleSurface)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = summary.currency.code,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${strings.freeBalance} : $freeText",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = totalText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = PlozaIconCatalog.ChevronRight,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactToolTile(
    title: String,
    icon: ImageVector,
    badgeCount: Int?,
    isWarningBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.cardSurface)
            .border(1.dp, c.borderDefault, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = c.textPrimary,
                modifier = Modifier.size(19.dp)
            )
            if (badgeCount != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isWarningBadge) c.warningContainer else c.subtleSurface)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (isWarningBadge) c.warning else c.textPrimary
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeBalanceActionDialog(
    currency: Currency,
    isDeposit: Boolean,
    wallets: List<WalletAccount>,
    strings: PlozaStrings,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String?) -> ValidationResult
) {
    var amountText by remember { mutableStateOf("") }
    var motif by remember { mutableStateOf("") }
    var selectedWalletId by remember(wallets) { mutableStateOf(wallets.firstOrNull()?.id) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isDeposit) "${strings.depositFreeBtn} (${currency.code})"
                else "${strings.withdrawFreeBtn} (${currency.code})"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("${strings.amount} (${currency.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wallets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        wallets.forEach { w ->
                            StatusChip(
                                text = strings.localizedWalletName(w),
                                tone = if (selectedWalletId == w.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                icon = PlozaIconCatalog.resolve(w.iconKey),
                                onClick = { selectedWalletId = w.id }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = motif,
                    onValueChange = { motif = it },
                    label = { Text(strings.motifMandatory) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                InlineValidationBanner(errorMsg)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = MoneyFormatter.parseToMinor(amountText) ?: 0L
                val res = onConfirm(minor, motif, selectedWalletId)
                if (!res.isValid && !res.requiresArbitrage) errorMsg = res.errorMessage
            }) { Text(strings.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun DeclareStartingMoneyDialog(
    strings: PlozaStrings,
    onDismiss: () -> Unit,
    onConfirm: (Long?, Long?, Long?, Long?) -> ValidationResult
) {
    var fcCash by remember { mutableStateOf("") }
    var fcMomo by remember { mutableStateOf("") }
    var usdCash by remember { mutableStateOf("") }
    var usdMomo by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.declareAvailableMoneyTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    strings.declareAvailableMoneyHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlozaTheme.colors.textSecondary
                )
                OutlinedTextField(
                    value = fcCash,
                    onValueChange = { fcCash = it; errorMsg = null },
                    label = { Text("FC · Espèces") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fcMomo,
                    onValueChange = { fcMomo = it; errorMsg = null },
                    label = { Text("FC · Mobile Money") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usdCash,
                    onValueChange = { usdCash = it; errorMsg = null },
                    label = { Text("USD · Espèces") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usdMomo,
                    onValueChange = { usdMomo = it; errorMsg = null },
                    label = { Text("USD · Mobile Money") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                InlineValidationBanner(errorMsg)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val res = onConfirm(
                    MoneyFormatter.parseToMinor(fcCash),
                    MoneyFormatter.parseToMinor(fcMomo),
                    MoneyFormatter.parseToMinor(usdCash),
                    MoneyFormatter.parseToMinor(usdMomo)
                )
                if (!res.isValid) errorMsg = res.errorMessage
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
