package com.ploza.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import com.ploza.app.domain.BudgetCycle
import com.ploza.app.domain.BudgetHealth
import com.ploza.app.domain.CategoryOrSource
import com.ploza.app.domain.Currency
import com.ploza.app.domain.DebtKind
import com.ploza.app.domain.DebtRecord
import com.ploza.app.domain.DebtStatus
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ValidationResult
import com.ploza.app.domain.WalletKind
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.EmptyStateCard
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
 * V2 (P1) — Gestion des Portefeuilles réels (Espèces, Mobile Money, Banque) & Transferts internes.
 * Un transfert interne (ex. retrait Mobile Money → Espèces) ne fausse ni les dépenses ni les revenus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletsAndTransferScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    initialCurrency: Currency = Currency.FC,
    onBack: () -> Unit,
    onCreateWallet: (String, Currency, WalletKind) -> ValidationResult,
    onDeleteWallet: (String) -> ValidationResult = { ValidationResult.ok() },
    onTransferBetweenWallets: (String, String, Long, String) -> ValidationResult,
    onExchangeCurrency: (String, String, Long, Long, String) -> ValidationResult = { _, _, _, _, _ -> ValidationResult.ok() },
    onFreeBalanceAction: (Currency, Long, Boolean, String, String?) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(initialCurrency) }
    val summary = if (currency == Currency.USD) state.usdSummary else state.fcSummary
    val wallets = summary.walletBalances

    var srcWalletId by remember(wallets) { mutableStateOf(wallets.firstOrNull()?.wallet?.id) }
    var dstWalletId by remember(wallets) { mutableStateOf(wallets.getOrNull(1)?.wallet?.id ?: wallets.firstOrNull()?.wallet?.id) }
    var transferAmount by remember { mutableStateOf("") }
    var transferMotif by remember { mutableStateOf("") }
    var transferError by remember { mutableStateOf<String?>(null) }

    // État Change USD <-> FC
    var exFromCurrency by remember { mutableStateOf(Currency.USD) }
    val exToCurrency = if (exFromCurrency == Currency.USD) Currency.FC else Currency.USD
    val exFromWallets = if (exFromCurrency == Currency.USD) state.usdSummary.walletBalances else state.fcSummary.walletBalances
    val exToWallets = if (exToCurrency == Currency.USD) state.usdSummary.walletBalances else state.fcSummary.walletBalances
    var exFromWalletId by remember(exFromWallets) { mutableStateOf(exFromWallets.firstOrNull()?.wallet?.id) }
    var exToWalletId by remember(exToWallets) { mutableStateOf(exToWallets.firstOrNull()?.wallet?.id) }
    var exFromAmountText by remember { mutableStateOf("") }
    var exToAmountText by remember { mutableStateOf("") }
    var exMotif by remember { mutableStateOf("") }
    var exError by remember { mutableStateOf<String?>(null) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var adjustWalletDialog by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var deleteWalletTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var walletDeleteError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.walletsTitle,
            subtitle = "Espèces · Mobile Money · Banque",
            onBack = onBack,
            trailing = {
                CurrencySwitch(
                    selected = currency,
                    onSelect = {
                        currency = it
                        transferError = null
                    }
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlozaCard(backgroundColor = c.subtleSurface) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${strings.freeBalance} (${currency.code})", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(
                        MoneyFormatter.format(summary.freeBalanceMinor, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${strings.walletsTitle} (${currency.code})", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.createNew.removePrefix("+ "), color = c.accentPrimary)
                }
            }

            wallets.forEach { wb ->
                PlozaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                PlozaIconCatalog.resolve(wb.wallet.iconKey),
                                contentDescription = null,
                                tint = c.accentPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(strings.localizedWalletName(wb.wallet), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                Text(strings.walletKindLabel(wb.wallet.kind), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                        }
                        Text(
                            MoneyFormatter.format(wb.balanceMinor, currency),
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { adjustWalletDialog = wb.wallet.id to true }) {
                                Text("+ Ajouter fonds", color = c.accentPrimary)
                            }
                            TextButton(onClick = { adjustWalletDialog = wb.wallet.id to false }) {
                                Text("− Retirer fonds", color = c.textSecondary)
                            }
                        }
                        if (!wb.wallet.isDefault) {
                            IconButton(
                                onClick = {
                                    walletDeleteError = null
                                    deleteWalletTarget = wb.wallet.id to strings.localizedWalletName(wb.wallet)
                                }
                            ) {
                                Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            InlineValidationBanner(walletDeleteError)

            // V3.1 — Opération réelle de Change de devises (USD ↔ FC) sans fausser dépenses/revenus
            PlozaCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(PlozaIconCatalog.Arbitrage, null, tint = c.textPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Change de devises (USD ↔ FC)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Convertissez votre argent en main ou Mobile Money (ex. 100 USD → 285 000 FC) sans fausser vos dépenses ni revenus.",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                SegmentedPillRow(
                    items = listOf(Currency.USD, Currency.FC),
                    selected = exFromCurrency,
                    label = { if (it == Currency.USD) "USD → FC" else "FC → USD" },
                    onSelect = {
                        exFromCurrency = it
                        exError = null
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text("Sorti depuis (${exFromCurrency.code}) :", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    exFromWallets.forEach { wb ->
                        StatusChip(
                            text = "${strings.localizedWalletName(wb.wallet)} (${MoneyFormatter.formatBare(wb.balanceMinor)})",
                            tone = if (exFromWalletId == wb.wallet.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                            onClick = { exFromWalletId = wb.wallet.id }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = exFromAmountText,
                    onValueChange = { exFromAmountText = it; exError = null },
                    label = { Text("Montant sorti (${exFromCurrency.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("Reçu dans (${exToCurrency.code}) :", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    exToWallets.forEach { wb ->
                        StatusChip(
                            text = strings.localizedWalletName(wb.wallet),
                            tone = if (exToWalletId == wb.wallet.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                            onClick = { exToWalletId = wb.wallet.id }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = exToAmountText,
                    onValueChange = { exToAmountText = it; exError = null },
                    label = { Text("Montant réellement reçu (${exToCurrency.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = exMotif,
                    onValueChange = { exMotif = it },
                    label = { Text(strings.motifOptional) },
                    placeholder = { Text("Ex. Cambiste, Bureau de change...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                InlineValidationBanner(exError)
                PlozaPrimaryButton(
                    text = "Valider le change (${exFromCurrency.code} → ${exToCurrency.code})",
                    icon = PlozaIconCatalog.Arbitrage,
                    onClick = {
                        val sId = exFromWalletId
                        val dId = exToWalletId
                        val sAmt = MoneyFormatter.parseToMinor(exFromAmountText) ?: 0L
                        val dAmt = MoneyFormatter.parseToMinor(exToAmountText) ?: 0L
                        if (sId == null || dId == null) {
                            exError = "Sélectionnez les portefeuilles source et destination."
                        } else {
                            val res = onExchangeCurrency(sId, dId, sAmt, dAmt, exMotif)
                            if (res.isValid) {
                                exFromAmountText = ""
                                exToAmountText = ""
                                exMotif = ""
                                exError = null
                            } else {
                                exError = res.errorMessage
                            }
                        }
                    }
                )
            }

            // Transfert interne entre portefeuilles (0 impact dépenses/revenus)
            if (wallets.size >= 2) {
                PlozaCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(PlozaIconCatalog.SwapVaults, null, tint = c.accentPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.walletTransferTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Déplace l'argent (ex. retrait Mobile Money → Espèces) sans créer de fausse dépense.",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))

                    Text("Depuis :", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        wallets.forEach { wb ->
                            StatusChip(
                                text = "${strings.localizedWalletName(wb.wallet)} (${MoneyFormatter.formatBare(wb.balanceMinor)})",
                                tone = if (srcWalletId == wb.wallet.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = {
                                    srcWalletId = wb.wallet.id
                                    if (dstWalletId == wb.wallet.id) {
                                        dstWalletId = wallets.firstOrNull { it.wallet.id != wb.wallet.id }?.wallet?.id
                                    }
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Vers :", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        wallets.forEach { wb ->
                            StatusChip(
                                text = strings.localizedWalletName(wb.wallet),
                                tone = if (dstWalletId == wb.wallet.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = { dstWalletId = wb.wallet.id }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = transferAmount,
                        onValueChange = { transferAmount = it; transferError = null },
                        label = { Text("${strings.amount} (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = transferMotif,
                        onValueChange = { transferMotif = it },
                        label = { Text(strings.motifOptional) },
                        placeholder = { Text("Ex. Cash-out Mobile Money") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    InlineValidationBanner(transferError)
                    PlozaPrimaryButton(
                        text = "Valider le transfert (${currency.code})",
                        icon = PlozaIconCatalog.SwapVaults,
                        onClick = {
                            val amt = MoneyFormatter.parseToMinor(transferAmount) ?: 0L
                            val sId = srcWalletId
                            val dId = dstWalletId
                            if (sId == null || dId == null) {
                                transferError = "Sélectionnez deux portefeuilles."
                            } else {
                                val res = onTransferBetweenWallets(sId, dId, amt, transferMotif)
                                if (res.isValid) {
                                    transferAmount = ""
                                    transferMotif = ""
                                    transferError = null
                                } else {
                                    transferError = res.errorMessage
                                }
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(WalletKind.MOBILE_MONEY) }
        var err by remember { mutableStateOf<String?>(null) }
        val presets = listOf(
            "M-Pesa" to WalletKind.MOBILE_MONEY,
            "Airtel Money" to WalletKind.MOBILE_MONEY,
            "Orange Money" to WalletKind.MOBILE_MONEY,
            "Rawbank" to WalletKind.BANK,
            "Equity BCDC" to WalletKind.BANK,
            "Caisse maison" to WalletKind.CASH
        )
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("${strings.createNew} · ${strings.walletsTitle} (${currency.code})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { (presetName, presetKind) ->
                            StatusChip(
                                text = presetName,
                                tone = if (name == presetName) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = {
                                    name = presetName
                                    kind = presetKind
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; err = null },
                        label = { Text("Nom (ex. M-Pesa, Rawbank...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SegmentedPillRow(
                        items = listOf(WalletKind.CASH, WalletKind.MOBILE_MONEY, WalletKind.BANK),
                        selected = kind,
                        label = { strings.walletKindLabel(it) },
                        onSelect = { kind = it }
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onCreateWallet(name, currency, kind)
                    if (res.isValid) showCreateDialog = false else err = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    deleteWalletTarget?.let { (wId, wName) ->
        AlertDialog(
            onDismissRequest = { deleteWalletTarget = null },
            title = { Text("Supprimer « $wName » ?") },
            text = {
                Text(
                    "Ce portefeuille personnalisé sera définitivement retiré de votre liste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onDeleteWallet(wId)
                    deleteWalletTarget = null
                    walletDeleteError = if (res.isValid) null else res.errorMessage
                }) { Text(strings.delete, color = c.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteWalletTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    adjustWalletDialog?.let { (walletId, isDeposit) ->
        var amtText by remember { mutableStateOf("") }
        var motif by remember { mutableStateOf(if (isDeposit) "Dépôt portefeuille" else "Retrait portefeuille") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { adjustWalletDialog = null },
            title = { Text(if (isDeposit) "+ Ajouter fonds (${currency.code})" else "− Retirer fonds (${currency.code})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amtText,
                        onValueChange = { amtText = it; err = null },
                        label = { Text("${strings.amount} (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = motif,
                        onValueChange = { motif = it; err = null },
                        label = { Text(strings.motifMandatory) },
                        singleLine = true
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minor = MoneyFormatter.parseToMinor(amtText) ?: 0L
                    val res = onFreeBalanceAction(currency, minor, isDeposit, motif, walletId)
                    if (res.isValid) adjustWalletDialog = null else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { adjustWalletDialog = null }) { Text(strings.cancel) }
            }
        )
    }
}

/**
 * V2 (P2) — Écran des Budgets & Enveloppes de dépenses par catégorie (inspiré de Tablo & Goodbudget).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetsEnvelopesScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    onBack: () -> Unit,
    onUpsertBudget: (
        categoryId: String,
        categoryName: String,
        iconKey: String,
        currency: Currency,
        limitMinor: Long,
        cycle: BudgetCycle
    ) -> ValidationResult,
    onDeleteBudget: (String) -> Unit
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(Currency.FC) }
    var showUpsertDialog by remember { mutableStateOf(false) }

    val statuses = if (currency == Currency.USD) state.usdBudgetStatuses else state.fcBudgetStatuses
    val totalLimit = statuses.sumOf { it.budget.limitMinor }
    val totalSpent = statuses.sumOf { it.spentMinor }
    val expenseCategories = state.categoriesAndSources.filter {
        it.kind == ItemKind.EXPENSE_CATEGORY && !it.isHidden
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.budgetsTitle,
            subtitle = strings.budgetsSubtitle,
            onBack = onBack,
            trailing = {
                CurrencySwitch(selected = currency, onSelect = { currency = it })
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${statuses.size} enveloppe(s) (${currency.code})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textSecondary
                )
                TextButton(onClick = { showUpsertDialog = true }) {
                    Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.createNew.removePrefix("+ "), color = c.accentPrimary)
                }
            }

            if (statuses.isNotEmpty()) {
                PlozaCard(backgroundColor = c.subtleSurface) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Consommé / Plafond global", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                        Text(
                            "${MoneyFormatter.formatBare(totalSpent)} / ${MoneyFormatter.format(totalLimit, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val globalPct = if (totalLimit > 0L) (totalSpent.toFloat() / totalLimit.toFloat()) else 0f
                    PlozaProgressBar(fraction = globalPct.coerceIn(0f, 1f), isOverflow = totalSpent > totalLimit)
                }
            }

            if (statuses.isEmpty()) {
                EmptyStateCard(
                    title = "0 enveloppe (${currency.code})",
                    description = "Fixez un plafond mensuel ou hebdomadaire par catégorie (ex. Nourriture, Transport) pour maîtriser le rythme quotidien.",
                    icon = PlozaIconCatalog.Budget,
                    ctaText = "+ Créer une enveloppe",
                    onCta = { showUpsertDialog = true }
                )
            } else {
                statuses.forEach { bs ->
                    val statusTone = when (bs.health) {
                        BudgetHealth.EXCEEDED -> StatusTone.ERROR
                        BudgetHealth.WARNING -> StatusTone.WARNING
                        BudgetHealth.SAFE -> StatusTone.SUCCESS
                    }
                    PlozaCard(
                        borderColor = when (bs.health) {
                            BudgetHealth.EXCEEDED -> c.error
                            BudgetHealth.WARNING -> c.warning
                            BudgetHealth.SAFE -> c.borderDefault
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    PlozaIconCatalog.resolve(bs.budget.iconKey),
                                    contentDescription = null,
                                    tint = c.accentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(bs.budget.categoryName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                    Text(strings.budgetCycleLabel(bs.budget.cycle), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                }
                            }
                            StatusChip(text = "${bs.percentUsed} %", tone = statusTone)
                            IconButton(onClick = { onDeleteBudget(bs.budget.id) }) {
                                Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${MoneyFormatter.formatBare(bs.spentMinor)} / ${MoneyFormatter.format(bs.budget.limitMinor, currency)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        PlozaProgressBar(
                            fraction = (bs.percentUsed / 100f).coerceIn(0f, 1f),
                            isOverflow = bs.health == BudgetHealth.EXCEEDED
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (bs.remainingMinor >= 0L) {
                                "Reste ${MoneyFormatter.format(bs.remainingMinor, currency)} (${bs.daysRemainingInCycle} j) · Cadence ≤ ${MoneyFormatter.format(bs.dailyAllowanceMinor, currency)}/j"
                            } else {
                                "Plafond dépassé de ${MoneyFormatter.format(-bs.remainingMinor, currency)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (bs.remainingMinor >= 0L) c.textSecondary else c.error
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showUpsertDialog) {
        var selectedCat by remember { mutableStateOf<CategoryOrSource?>(expenseCategories.firstOrNull()) }
        var cycle by remember { mutableStateOf(BudgetCycle.MONTHLY) }
        var limitText by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showUpsertDialog = false },
            title = { Text("+ Enveloppe (${currency.code})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedPillRow(
                        items = BudgetCycle.entries,
                        selected = cycle,
                        label = { strings.budgetCycleLabel(it) },
                        onSelect = { cycle = it }
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        expenseCategories.forEach { cat ->
                            val label = strings.localizedCatalogName(cat)
                            StatusChip(
                                text = label,
                                tone = if (selectedCat?.id == cat.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                icon = PlozaIconCatalog.resolve(cat.iconKey),
                                onClick = { selectedCat = cat }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it; err = null },
                        label = { Text("Plafond (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cat = selectedCat
                    val minor = MoneyFormatter.parseToMinor(limitText) ?: 0L
                    if (cat == null) {
                        err = strings.categoryMandatory
                    } else {
                        val res = onUpsertBudget(
                            cat.id,
                            strings.localizedCatalogName(cat),
                            cat.iconKey,
                            currency,
                            minor,
                            cycle
                        )
                        if (res.isValid) showUpsertDialog = false else err = res.errorMessage
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showUpsertDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

/**
 * V2 (P4) — Écran Dettes & Prêts (« On me doit » / « Je dois ») synchronisé avec les portefeuilles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtsAndLoansScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    onBack: () -> Unit,
    onCreateDebt: (
        personName: String,
        kind: DebtKind,
        currency: Currency,
        principalMinor: Long,
        motif: String,
        dueEpochDay: Long?,
        walletId: String?,
        impactBalanceNow: Boolean
    ) -> ValidationResult,
    onRecordRepayment: (debtId: String, amountMinor: Long, walletId: String?) -> ValidationResult,
    onDeleteDebt: (String) -> Unit = {}
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(Currency.FC) }
    var showSettled by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<DebtRecord?>(null) }
    var deleteDebtTarget by remember { mutableStateOf<DebtRecord?>(null) }

    val currencyDebts = state.debts.filter { it.currency == currency }
    val openDebts = currencyDebts.filter { it.status == DebtStatus.OPEN }
    val owedToMeTotal = openDebts.filter { it.kind == DebtKind.LENT_BY_ME }.sumOf { it.remainingMinor }
    val owedByMeTotal = openDebts.filter { it.kind == DebtKind.BORROWED_BY_ME }.sumOf { it.remainingMinor }
    val displayed = currencyDebts.filter { showSettled || it.status == DebtStatus.OPEN }
    val currencyWallets = state.wallets.filter { it.currency == currency && !it.isArchived }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.debtsTitle,
            subtitle = "${strings.owedToMeLabel} · ${strings.owedByMeLabel}",
            onBack = onBack,
            trailing = {
                CurrencySwitch(selected = currency, onSelect = { currency = it })
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlozaCard(modifier = Modifier.weight(1f)) {
                    Text(strings.owedToMeLabel, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MoneyFormatter.format(owedToMeTotal, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.success
                    )
                }
                PlozaCard(modifier = Modifier.weight(1f)) {
                    Text(strings.owedByMeLabel, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        MoneyFormatter.format(owedByMeTotal, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.warning
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Afficher soldées", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = showSettled,
                        onCheckedChange = { showSettled = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.createNew.removePrefix("+ "), color = c.accentPrimary)
                }
            }

            if (displayed.isEmpty()) {
                EmptyStateCard(
                    title = "0 dossier (${currency.code})",
                    description = "Suivez l'argent prêté ou emprunté et enregistrez chaque remboursement partiel ou total sur votre portefeuille.",
                    icon = PlozaIconCatalog.Debt,
                    ctaText = "+ Ajouter un prêt / une dette",
                    onCta = { showCreateDialog = true }
                )
            } else {
                displayed.forEach { debt ->
                    val isLent = debt.kind == DebtKind.LENT_BY_ME
                    val pct = if (debt.principalMinor > 0L) (debt.settledMinor.toFloat() / debt.principalMinor.toFloat()) else 1f
                    PlozaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(debt.personName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                Text(debt.motif, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusChip(
                                    text = when {
                                        debt.status == DebtStatus.SETTLED -> "Soldé"
                                        isLent -> strings.owedToMeLabel
                                        else -> strings.owedByMeLabel
                                    },
                                    tone = when {
                                        debt.status == DebtStatus.SETTLED -> StatusTone.NEUTRAL
                                        isLent -> StatusTone.SUCCESS
                                        else -> StatusTone.WARNING
                                    }
                                )
                                IconButton(onClick = { deleteDebtTarget = debt }) {
                                    Icon(PlozaIconCatalog.Delete, strings.delete, tint = c.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Reste : ${MoneyFormatter.format(debt.remainingMinor, currency)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.textPrimary
                            )
                            Text(
                                "sur ${MoneyFormatter.format(debt.principalMinor, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        PlozaProgressBar(fraction = pct.coerceIn(0f, 1f))
                        debt.dueEpochDay?.let { due ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Échéance : ${formatEpochDay(due, todayEpochDay, strings)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (debt.status == DebtStatus.OPEN && due < todayEpochDay) c.error else c.textSecondary
                            )
                        }
                        if (debt.status == DebtStatus.OPEN) {
                            Spacer(Modifier.height(10.dp))
                            PlozaOutlineButton(
                                text = if (isLent) "+ Recevoir un remboursement" else "− Verser un remboursement",
                                icon = PlozaIconCatalog.CheckCircle,
                                onClick = { repayTarget = debt }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    deleteDebtTarget?.let { d ->
        AlertDialog(
            onDismissRequest = { deleteDebtTarget = null },
            title = { Text("Supprimer ce dossier ?") },
            text = {
                Text(
                    "Le suivi « ${d.personName} » sera retiré de la liste (les mouvements déjà comptabilisés dans votre journal restent intacts).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDebt(d.id)
                    deleteDebtTarget = null
                }) { Text(strings.delete, color = c.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteDebtTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showCreateDialog) {
        var kind by remember { mutableStateOf(DebtKind.LENT_BY_ME) }
        var person by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var motif by remember { mutableStateOf("") }
        var dueDaysText by remember { mutableStateOf("") }
        var selectedWalletId by remember(currencyWallets) { mutableStateOf(currencyWallets.firstOrNull()?.id) }
        var impactNow by remember { mutableStateOf(true) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("${strings.debtsTitle} (${currency.code})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedPillRow(
                        items = listOf(DebtKind.LENT_BY_ME, DebtKind.BORROWED_BY_ME),
                        selected = kind,
                        label = { if (it == DebtKind.LENT_BY_ME) strings.owedToMeLabel else strings.owedByMeLabel },
                        onSelect = { kind = it }
                    )
                    OutlinedTextField(
                        value = person,
                        onValueChange = { person = it; err = null },
                        label = { Text("Personne / Tiers") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; err = null },
                        label = { Text("${strings.amount} (${currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = motif,
                        onValueChange = { motif = it },
                        label = { Text(strings.motifOptional) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDaysText,
                        onValueChange = { dueDaysText = it.filter(Char::isDigit) },
                        label = { Text("Échéance en jours (optionnel, ex. 14)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Impacter mon portefeuille maintenant",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = impactNow,
                            onCheckedChange = { impactNow = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                        )
                    }
                    if (impactNow && currencyWallets.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            currencyWallets.forEach { w ->
                                StatusChip(
                                    text = strings.localizedWalletName(w),
                                    tone = if (selectedWalletId == w.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    onClick = { selectedWalletId = w.id }
                                )
                            }
                        }
                    }
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minor = MoneyFormatter.parseToMinor(amountText) ?: 0L
                    val dueDay = dueDaysText.toLongOrNull()?.takeIf { it > 0L }?.let { todayEpochDay + it }
                    val res = onCreateDebt(
                        person,
                        kind,
                        currency,
                        minor,
                        motif,
                        dueDay,
                        selectedWalletId,
                        impactNow
                    )
                    if (res.isValid) showCreateDialog = false else err = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    repayTarget?.let { debt ->
        var amtText by remember(debt) { mutableStateOf(MoneyFormatter.formatBare(debt.remainingMinor).replace(" ", "")) }
        var selectedWalletId by remember(currencyWallets) {
            mutableStateOf(debt.walletId ?: currencyWallets.firstOrNull()?.id)
        }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { repayTarget = null },
            title = { Text("Remboursement · ${debt.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Reste dû : ${MoneyFormatter.format(debt.remainingMinor, debt.currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = amtText,
                        onValueChange = { amtText = it; err = null },
                        label = { Text("${strings.amount} (${debt.currency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    if (currencyWallets.isNotEmpty()) {
                        Text(strings.walletsTitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            currencyWallets.forEach { w ->
                                StatusChip(
                                    text = strings.localizedWalletName(w),
                                    tone = if (selectedWalletId == w.id) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                    onClick = { selectedWalletId = w.id }
                                )
                            }
                        }
                    }
                    InlineValidationBanner(err)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minor = MoneyFormatter.parseToMinor(amtText) ?: 0L
                    val res = onRecordRepayment(debt.id, minor, selectedWalletId)
                    if (res.isValid) repayTarget = null else err = res.errorMessage
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { repayTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}
