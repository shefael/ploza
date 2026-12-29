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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.NonIntrusiveAdSlot
import com.ploza.app.ui.components.OfflineModeChip
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.theme.PlozaTheme

/**
 * F02 / F03 / RG01 / RG13 / CA-03 + V2 (P1 / P2 / P4) : Écran d'accueil Soldes.
 * - Deux cartes strictement séparées (USD et FC), jamais additionnées.
 * - Répartition claire du Solde libre par Portefeuille (Espèces, Mobile Money, Banque...) + Coffres réservés.
 * - Appel direct « Déclarer l'argent disponible » tant qu'aucun fonds initial n'est saisi.
 * - Journal en direct des mouvements d'aujourd'hui (Entrées / Sorties / Reste).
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
    onDeclareStartingMoney: (Long?, Long?, Long?, Long?) -> ValidationResult,
    onFreeBalanceAction: (Currency, Long, Boolean, String, String?) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var freeDialogState by remember { mutableStateOf<Pair<Currency, Boolean>?>(null) }
    var showDeclareMoneyDialog by remember { mutableStateOf(false) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PLŌZA.",
                style = MaterialTheme.typography.headlineLarge,
                color = c.brandWordmark
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OfflineModeChip(label = strings.offlineBadge)
                Spacer(Modifier.width(4.dp))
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

        // V2 (P1) : Appel mis en avant si l'utilisateur n'a pas encore déclaré l'argent qu'il possède
        if (!hasAnyInflowEver) {
            PlozaCard(backgroundColor = c.chipActiveBg, borderColor = c.accentPrimary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(PlozaIconCatalog.NavBalances, null, tint = c.accentPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            strings.declareAvailableMoneyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.chipActiveFg
                        )
                        Text(
                            strings.declareAvailableMoneyHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PlozaPrimaryButton(
                    text = strings.declareNowCta,
                    icon = PlozaIconCatalog.AddCircle,
                    onClick = { showDeclareMoneyDialog = true }
                )
            }
        }

        // Carte FC (mise en avant pour l'usage quotidien, strictement séparée de l'USD — RG01)
        CurrencyBalanceCard(
            summary = state.fcSummary,
            strings = strings,
            icon = PlozaIconCatalog.WalletSecondary,
            indicativeLabel = if (state.indicativeRateEnabled && state.fcSummary.generalBalanceMinor != 0L && state.indicativeRateFcPerUsd > 0.0) {
                val eqUsd = (state.fcSummary.generalBalanceMinor / state.indicativeRateFcPerUsd).toLong()
                "${strings.indicativeEquivalentPrefix} : ${MoneyFormatter.format(eqUsd, Currency.USD)}"
            } else null,
            onFreeAction = { isDeposit -> freeDialogState = Currency.FC to isDeposit },
            onGlobalWithdrawal = { onOpenArbitrage(Currency.FC, null, "") },
            onOpenWallets = { onOpenWallets(Currency.FC) },
            onOpenVault = onOpenVaultDetail
        )

        // Carte USD (RG01 : jamais combinée au FC)
        CurrencyBalanceCard(
            summary = state.usdSummary,
            strings = strings,
            icon = PlozaIconCatalog.NavBalances,
            indicativeLabel = if (state.indicativeRateEnabled && state.usdSummary.generalBalanceMinor != 0L) {
                val eqFc = (state.usdSummary.generalBalanceMinor * state.indicativeRateFcPerUsd).toLong()
                "${strings.indicativeEquivalentPrefix} : ${MoneyFormatter.format(eqFc, Currency.FC)}"
            } else null,
            onFreeAction = { isDeposit -> freeDialogState = Currency.USD to isDeposit },
            onGlobalWithdrawal = { onOpenArbitrage(Currency.USD, null, "") },
            onOpenWallets = { onOpenWallets(Currency.USD) },
            onOpenVault = onOpenVaultDetail
        )

        // Actions rapides principales : Dépense & Revenu côte à côte à égalité visuelle
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(
                text = strings.expenseAction,
                icon = PlozaIconCatalog.RemoveCircle,
                isPrimary = true,
                onClick = onOpenExpense,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                text = strings.incomeAction,
                icon = PlozaIconCatalog.AddCircle,
                isPrimary = false,
                onClick = onOpenIncome,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(
                text = strings.vaultsAction,
                icon = PlozaIconCatalog.NavVaults,
                isPrimary = false,
                onClick = onOpenVaults,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                text = strings.detectiveAction,
                icon = PlozaIconCatalog.Detective,
                isPrimary = false,
                onClick = onOpenDetective,
                modifier = Modifier.weight(1f)
            )
        }

        // V2 (P2 & P4) : Accès rapide Enveloppes Budgétaires & Dettes/Prêts
        val allBudgetStatuses = state.fcBudgetStatuses + state.usdBudgetStatuses
        val warningBudgetsCount = allBudgetStatuses.count { it.health != BudgetHealth.SAFE }
        val openDebtsCount = state.debts.count { it.status == DebtStatus.OPEN }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlozaCard(
                modifier = Modifier.weight(1f),
                onClick = onOpenBudgets
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(PlozaIconCatalog.Budget, null, tint = c.accentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        strings.budgetsTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                StatusChip(
                    text = when {
                        warningBudgetsCount > 0 -> "$warningBudgetsCount alerte(s)"
                        allBudgetStatuses.isNotEmpty() -> "${allBudgetStatuses.size} actif(s)"
                        else -> "Configurer"
                    },
                    tone = if (warningBudgetsCount > 0) StatusTone.WARNING else StatusTone.NEUTRAL
                )
            }
            PlozaCard(
                modifier = Modifier.weight(1f),
                onClick = onOpenDebts
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(PlozaIconCatalog.Debt, null, tint = c.accentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        strings.debtsTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                StatusChip(
                    text = if (openDebtsCount > 0) "$openDebtsCount en cours" else "0 en cours",
                    tone = if (openDebtsCount > 0) StatusTone.ACCENT else StatusTone.NEUTRAL
                )
            }
        }

        // V2 (P1) : Journal direct des mouvements d'aujourd'hui (clarté immédiate Entrées vs Sorties)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.todayJournalTitle,
                style = MaterialTheme.typography.titleMedium,
                color = c.textSecondary
            )
            TextButton(onClick = onOpenHistory) {
                Text(strings.ledgerHistoryTitle, color = c.accentPrimary, style = MaterialTheme.typography.labelMedium)
            }
        }

        PlozaCard {
            listOf(Currency.FC, Currency.USD).forEach { cur ->
                val curToday = todayEntries.filter { it.currency == cur }
                val todayIn = curToday.filter {
                    it.type == EntryType.INCOME || it.type == EntryType.FREE_DEPOSIT || it.type == EntryType.INITIAL_BALANCE
                }.sumOf { it.amountMinor }
                val todayOut = curToday.filter {
                    it.type == EntryType.EXPENSE || it.type == EntryType.FREE_WITHDRAWAL || it.type == EntryType.VAULT_WITHDRAWAL_OUT
                }.sumOf { it.amountMinor }

                if (todayIn > 0L || todayOut > 0L || cur == Currency.FC) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusChip(text = cur.code, tone = StatusTone.NEUTRAL)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "+${MoneyFormatter.format(todayIn, cur)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (todayIn > 0L) c.success else c.textSecondary
                            )
                            Text(
                                text = "−${MoneyFormatter.format(todayOut, cur)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (todayOut > 0L) c.error else c.textSecondary
                            )
                        }
                    }
                }
            }

            if (todayEntries.isNotEmpty()) {
                HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))
                todayEntries.take(6).forEach { entry ->
                    val netDelta = entry.signedFreeDeltaMinor + entry.signedVaultDeltaMinor
                    val catItem = entry.categoryOrSourceId?.let { id -> state.categoriesAndSources.firstOrNull { it.id == id } }
                    val walletLabel = entry.walletId?.let { walletMap[it] }?.let(strings::localizedWalletName)
                    val title = entry.motif ?: catItem?.let(strings::localizedCatalogName) ?: entry.categoryOrSourceName ?: entry.type.name
                    val hasMedia = !entry.receiptImagePath.isNullOrBlank() || !entry.voiceMemoPath.isNullOrBlank()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = PlozaIconCatalog.resolve(catItem?.iconKey ?: "wallet"),
                            contentDescription = null,
                            tint = if (netDelta >= 0L) c.success else c.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    if (walletLabel != null) append(walletLabel)
                                    if (entry.tags.isNotEmpty()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(entry.tags.joinToString(" ") { "#$it" })
                                    }
                                    if (hasMedia) {
                                        if (isNotEmpty()) append(" · ")
                                        append("Pièce jointe")
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (entry.type == EntryType.WALLET_TRANSFER || entry.type == EntryType.VAULT_TRANSFER) {
                                "⇄ ${MoneyFormatter.format(entry.amountMinor, entry.currency)}"
                            } else {
                                MoneyFormatter.format(netDelta, entry.currency, showSign = true)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                netDelta > 0L -> c.success
                                netDelta < 0L -> c.textPrimary
                                else -> c.textSecondary
                            }
                        )
                    }
                }
            }
        }

        // Section Échéances & Pointage du soir
        Text(
            text = strings.todaySectionTitle,
            style = MaterialTheme.typography.titleMedium,
            color = c.textSecondary
        )

        val dueMilestones = state.milestones.filter { ms ->
            (ms.status == MilestoneStatus.UPCOMING || ms.status == MilestoneStatus.MISSED) &&
                ms.dueEpochDay <= todayEpochDay &&
                state.vaults.any { it.id == ms.vaultId && !it.isArchived }
        }.take(3)
        val duePlanned = state.plannedExpenses.filter {
            it.status == PlannedStatus.PENDING && it.dueEpochDay <= todayEpochDay
        }.take(3)

        PlozaCard {
            dueMilestones.forEach { ms ->
                val vault = state.vaults.firstOrNull { it.id == ms.vaultId }
                if (vault != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenVaultDetail(vault.id) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            PlozaIconCatalog.resolve(vault.iconKey),
                            contentDescription = null,
                            tint = c.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${vault.name} · ${ms.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = MoneyFormatter.format(ms.plannedAmountMinor, vault.currency),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                        Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                    }
                    HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
                }
            }

            duePlanned.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlanning() }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(PlozaIconCatalog.NavPlanning, null, tint = c.warning, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.label, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(
                            text = MoneyFormatter.format(p.amountMinor, p.currency),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                    }
                    Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                }
                HorizontalDivider(color = c.borderDefault, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!state.todayZeroSpendLogged) onZeroSpendToday() else onOpenExpense()
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    PlozaIconCatalog.CheckCircle,
                    null,
                    tint = if (state.todayZeroSpendLogged) c.success else c.accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(strings.nothingSpentToday, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(
                        text = if (state.todayZeroSpendLogged) strings.eveningCheckinDone else strings.eveningCheckinPending,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.todayZeroSpendLogged) c.success else c.textSecondary
                    )
                }
                Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
            }
        }

        NonIntrusiveAdSlot(
            isOfflineOrAirplane = isOfflineOrAirplane,
            consentGranted = state.adConsentGranted
        )

        Spacer(Modifier.height(12.dp))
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
private fun CurrencyBalanceCard(
    summary: CurrencyBalanceSummary,
    strings: PlozaStrings,
    icon: ImageVector,
    indicativeLabel: String?,
    onFreeAction: (Boolean) -> Unit,
    onGlobalWithdrawal: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenVault: (String) -> Unit
) {
    val c = PlozaTheme.colors
    PlozaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(text = "${summary.currency.code} (${summary.currency.isoCode})", tone = StatusTone.NEUTRAL)
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(
                    text = "⇄ ${strings.walletsTitle}",
                    tone = StatusTone.ACCENT,
                    onClick = onOpenWallets
                )
                Spacer(Modifier.width(8.dp))
                Icon(icon, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = MoneyFormatter.format(summary.generalBalanceMinor, summary.currency),
            style = MaterialTheme.typography.displaySmall,
            color = c.textPrimary
        )
        if (indicativeLabel != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = indicativeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
        Spacer(Modifier.height(10.dp))

        // Arborescence F03 : ├─ Solde libre + ventilation par portefeuille V2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("├─ ${strings.freeBalance}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Text(
                text = MoneyFormatter.format(summary.freeBalanceMinor, summary.currency),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
        }
        if (summary.walletBalances.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                summary.walletBalances.forEach { wb ->
                    StatusChip(
                        text = "${strings.localizedWalletName(wb.wallet)} : ${MoneyFormatter.formatBare(wb.balanceMinor)}",
                        tone = StatusTone.NEUTRAL,
                        icon = PlozaIconCatalog.resolve(wb.wallet.iconKey),
                        onClick = onOpenWallets
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("└─ ${strings.reserved}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Text(
                text = MoneyFormatter.format(summary.reservedBalanceMinor, summary.currency),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
        }

        if (summary.vaultBalances.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                summary.vaultBalances.forEach { item ->
                    StatusChip(
                        text = "${MoneyFormatter.formatBare(item.balanceMinor)} ${item.vault.name}",
                        tone = StatusTone.ACCENT,
                        icon = PlozaIconCatalog.resolve(item.vault.iconKey),
                        onClick = { onOpenVault(item.vault.id) }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = { onFreeAction(true) }, modifier = Modifier.weight(1f)) {
                Text(strings.depositFreeBtn, color = c.accentPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            TextButton(onClick = { onFreeAction(false) }, modifier = Modifier.weight(1f)) {
                Text(strings.withdrawFreeBtn, color = c.accentPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            TextButton(onClick = onGlobalWithdrawal, modifier = Modifier.weight(1.3f)) {
                Icon(PlozaIconCatalog.Arbitrage, null, tint = c.accentPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    strings.globalWithdrawBtn,
                    color = c.accentPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    text: String,
    icon: ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlozaTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(58.dp)
            .clip(shape)
            .background(if (isPrimary) c.accentPrimary else c.cardSurface)
            .then(if (!isPrimary) Modifier.border(1.dp, c.borderDefault, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isPrimary) c.onAccentPrimary else c.accentPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPrimary) c.onAccentPrimary else c.textPrimary,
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
                    label = { Text("FC · Espèces (Poche)") },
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
                    label = { Text("USD · Espèces (Poche)") },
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
