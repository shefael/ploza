package com.ploza.app.ui

import android.app.Activity
import android.app.Application
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ploza.app.data.PlozaRepository
import com.ploza.app.domain.Currency
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.stringsFor
import com.ploza.app.notifications.ReminderReceiver
import com.ploza.app.ui.components.NonIntrusiveInterstitialDialog
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.screens.BudgetsEnvelopesScreen
import com.ploza.app.ui.screens.CategoriesSourcesScreen
import com.ploza.app.ui.screens.DebtsAndLoansScreen
import com.ploza.app.ui.screens.HomeBalancesScreen
import com.ploza.app.ui.screens.LedgerHistoryScreen
import com.ploza.app.ui.screens.OnboardingPinSetupScreen
import com.ploza.app.ui.screens.OnboardingWelcomeScreen
import com.ploza.app.ui.screens.PinUnlockScreen
import com.ploza.app.ui.screens.PlanningUpcomingScreen
import com.ploza.app.ui.screens.QuickExpenseScreen
import com.ploza.app.ui.screens.QuickIncomeScreen
import com.ploza.app.ui.screens.ReconciliationDetectiveScreen
import com.ploza.app.ui.screens.ReportsAnalyticsScreen
import com.ploza.app.ui.screens.SettingsScreen
import com.ploza.app.ui.screens.VaultCreateScreen
import com.ploza.app.ui.screens.VaultDetailScreen
import com.ploza.app.ui.screens.VaultsListScreen
import com.ploza.app.ui.screens.WalletsAndTransferScreen
import com.ploza.app.ui.screens.WithdrawalArbitrageScreen
import com.ploza.app.ui.theme.PlozaDimens
import com.ploza.app.ui.theme.PlozaTheme

enum class PlozaTab { HOME, ENTRY, VAULTS, PLANNING, REPORTS }

sealed interface OverlayRoute {
    data object OnboardingPin : OverlayRoute
    data class ExpenseEntry(
        val initialCurrency: Currency = Currency.FC,
        val initialAmountMinor: Long? = null,
        val editingEntryId: String? = null
    ) : OverlayRoute
    data class IncomeEntry(
        val initialCurrency: Currency = Currency.USD,
        val initialAmountMinor: Long? = null,
        val editingEntryId: String? = null
    ) : OverlayRoute
    data class Wallets(val initialCurrency: Currency = Currency.FC) : OverlayRoute
    data object Budgets : OverlayRoute
    data object Debts : OverlayRoute
    data object VaultCreate : OverlayRoute
    data class VaultDetail(val vaultId: String) : OverlayRoute
    data class WithdrawalArbitrage(
        val currency: Currency,
        val amountMinor: Long? = null,
        val motif: String = "",
        val asExpenseCategoryId: String? = null,
        val asExpenseCategoryName: String? = null,
        val expenseNote: String? = null,
        val plannedExpenseId: String? = null
    ) : OverlayRoute
    data object Detective : OverlayRoute
    data class LedgerHistory(val initialCurrency: Currency = Currency.FC) : OverlayRoute
    data object Settings : OverlayRoute
    data object CategoriesSources : OverlayRoute
}

private fun encodeOverlayRoute(route: OverlayRoute): String = when (route) {
    OverlayRoute.OnboardingPin -> "onboarding_pin"
    is OverlayRoute.ExpenseEntry ->
        "expense_entry|${route.initialCurrency.code}|${route.initialAmountMinor ?: ""}|${route.editingEntryId ?: ""}"
    is OverlayRoute.IncomeEntry ->
        "income_entry|${route.initialCurrency.code}|${route.initialAmountMinor ?: ""}|${route.editingEntryId ?: ""}"
    is OverlayRoute.Wallets -> "wallets|${route.initialCurrency.code}"
    OverlayRoute.Budgets -> "budgets"
    OverlayRoute.Debts -> "debts"
    OverlayRoute.VaultCreate -> "vault_create"
    is OverlayRoute.VaultDetail -> "vault_detail|${route.vaultId}"
    is OverlayRoute.WithdrawalArbitrage -> listOf(
        "arbitrage",
        route.currency.code,
        route.amountMinor?.toString().orEmpty(),
        route.asExpenseCategoryId.orEmpty(),
        route.asExpenseCategoryName.orEmpty(),
        route.plannedExpenseId.orEmpty(),
        route.expenseNote.orEmpty(),
        route.motif
    ).joinToString("|")
    OverlayRoute.Detective -> "detective"
    is OverlayRoute.LedgerHistory -> "ledger_history|${route.initialCurrency.code}"
    OverlayRoute.Settings -> "settings"
    OverlayRoute.CategoriesSources -> "categories_sources"
}

private fun decodeOverlayRoute(encoded: String): OverlayRoute? {
    val parts = encoded.split("|")
    return when (parts.firstOrNull()) {
        "onboarding_pin" -> OverlayRoute.OnboardingPin
        "expense_entry" -> OverlayRoute.ExpenseEntry(
            initialCurrency = Currency.fromCode(parts.getOrNull(1) ?: "FC"),
            initialAmountMinor = parts.getOrNull(2)?.toLongOrNull(),
            editingEntryId = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
        )
        "income_entry" -> OverlayRoute.IncomeEntry(
            initialCurrency = Currency.fromCode(parts.getOrNull(1) ?: "USD"),
            initialAmountMinor = parts.getOrNull(2)?.toLongOrNull(),
            editingEntryId = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
        )
        "wallets" -> OverlayRoute.Wallets(
            initialCurrency = Currency.fromCode(parts.getOrNull(1) ?: "FC")
        )
        "budgets" -> OverlayRoute.Budgets
        "debts" -> OverlayRoute.Debts
        "vault_create" -> OverlayRoute.VaultCreate
        "vault_detail" -> parts.getOrNull(1)?.let { OverlayRoute.VaultDetail(it) }
        "arbitrage" -> OverlayRoute.WithdrawalArbitrage(
            currency = Currency.fromCode(parts.getOrNull(1) ?: "FC"),
            amountMinor = parts.getOrNull(2)?.toLongOrNull(),
            asExpenseCategoryId = parts.getOrNull(3)?.takeIf { it.isNotBlank() },
            asExpenseCategoryName = parts.getOrNull(4)?.takeIf { it.isNotBlank() },
            plannedExpenseId = parts.getOrNull(5)?.takeIf { it.isNotBlank() },
            expenseNote = parts.getOrNull(6)?.takeIf { it.isNotBlank() },
            motif = parts.drop(7).joinToString("|")
        )
        "detective" -> OverlayRoute.Detective
        "ledger_history" -> OverlayRoute.LedgerHistory(
            initialCurrency = Currency.fromCode(parts.getOrNull(1) ?: "FC")
        )
        "settings" -> OverlayRoute.Settings
        "categories_sources" -> OverlayRoute.CategoriesSources
        else -> null
    }
}

private val OverlayStackSaver: Saver<SnapshotStateList<OverlayRoute>, Any> = listSaver(
    save = { list -> list.map(::encodeOverlayRoute) },
    restore = { saved ->
        mutableStateListOf<OverlayRoute>().apply {
            saved.mapNotNull(::decodeOverlayRoute).forEach(::add)
        }
    }
)

@Composable
fun PlozaApp(
    repository: PlozaRepository,
    initialOpenRoute: String? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: PlozaViewModel = viewModel(
        factory = remember(app, repository) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlozaViewModel(app, repository) as T
                }
            }
        }
    )

    val state by vm.uiState.collectAsState()
    val isAirplaneMode by vm.isAirplaneMode.collectAsState()
    val showInterstitialAd by vm.showInterstitialAd.collectAsState()

    val strings = stringsFor(state.language)
    val today = repository.todayEpochDay()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(PlozaTab.HOME) }
    var showQuickEntryMenu by remember { mutableStateOf(false) }
    val overlayStack = rememberSaveable(saver = OverlayStackSaver) { mutableStateListOf() }

    LaunchedEffect(activeTab) {
        vm.refreshConnectivityState()
        if (activeTab == PlozaTab.REPORTS) {
            vm.onReportsTabVisited()
        }
    }

    LaunchedEffect(initialOpenRoute, state.onboardingDone, state.isUnlocked) {
        if (initialOpenRoute == null || !state.onboardingDone || !state.isUnlocked) return@LaunchedEffect
        when (initialOpenRoute) {
            ReminderReceiver.ROUTE_EXPENSE -> overlayStack.add(OverlayRoute.ExpenseEntry())
            "income" -> overlayStack.add(OverlayRoute.IncomeEntry())
            ReminderReceiver.ROUTE_PLANNING -> activeTab = PlozaTab.PLANNING
            ReminderReceiver.ROUTE_VAULTS -> activeTab = PlozaTab.VAULTS
            ReminderReceiver.ROUTE_DETECTIVE -> overlayStack.add(OverlayRoute.Detective)
            ReminderReceiver.ROUTE_REPORTS -> activeTab = PlozaTab.REPORTS
        }
        onRouteConsumed()
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        repository.clearBanner()
    }

    var hasSensitiveOverlay by remember { mutableStateOf(false) }
    val topOverlay = overlayStack.lastOrNull()
    val isPinScreen = (!state.onboardingDone && topOverlay == OverlayRoute.OnboardingPin) ||
        (state.hasPin && !state.isUnlocked)
    val shouldBlockScreenshots = isPinScreen || hasSensitiveOverlay || state.screenPrivacyEnabled

    LaunchedEffect(shouldBlockScreenshots, context) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (shouldBlockScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    PlozaTheme(themeMode = state.themeMode) {
        val c = PlozaTheme.colors

        BackHandler(enabled = overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.backgroundCanvas)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            when {
                !state.isInitialized -> {
                    Box(Modifier.fillMaxSize().background(c.backgroundCanvas))
                }

                !state.onboardingDone && overlayStack.lastOrNull() != OverlayRoute.OnboardingPin -> {
                    OnboardingWelcomeScreen(
                        language = state.language,
                        strings = strings,
                        onLanguageChange = repository::setLanguage,
                        onContinueToPin = { overlayStack.add(OverlayRoute.OnboardingPin) }
                    )
                }

                !state.onboardingDone && overlayStack.lastOrNull() == OverlayRoute.OnboardingPin -> {
                    OnboardingPinSetupScreen(
                        strings = strings,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onComplete = { pin, bio, usdCash, fcCash, evening, usdMomo, fcMomo ->
                            val res = repository.completeOnboarding(
                                pin = pin,
                                biometricEnabled = bio,
                                initialUsdMinor = usdCash,
                                initialFcMinor = fcCash,
                                eveningReminderEnabled = evening,
                                initialUsdMomoMinor = usdMomo,
                                initialFcMomoMinor = fcMomo
                            )
                            if (res.isValid) overlayStack.clear()
                            res
                        }
                    )
                }

                state.hasPin && !state.isUnlocked -> {
                    PinUnlockScreen(
                        strings = strings,
                        biometricEnabled = state.biometricEnabled,
                        onVerifyPin = repository::unlockWithPin,
                        onBiometricUnlocked = repository::unlockWithBiometricSuccess,
                        onRecoverPinWithCode = repository::resetPinWithRecoveryCode,
                        onFactoryReset = repository::factoryResetAllData
                    )
                }

                overlayStack.isNotEmpty() -> {
                    when (val top = overlayStack.last()) {
                        OverlayRoute.OnboardingPin -> {
                            overlayStack.removeAt(overlayStack.lastIndex)
                        }
                        is OverlayRoute.ExpenseEntry -> {
                            val editingEntry = top.editingEntryId?.let { id ->
                                state.entries.firstOrNull { it.id == id }
                            }
                            QuickExpenseScreen(
                                state = state,
                                strings = strings,
                                todayEpochDay = today,
                                initialCurrency = top.initialCurrency,
                                initialAmountMinor = top.initialAmountMinor,
                                editingEntry = editingEntry,
                                onClose = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onZeroSpend = { repository.recordZeroSpendToday() },
                                onSubmitExpense = repository::addExpense,
                                onModifyExpense = { orig, amt, cur, catId, catName, vId, note, date, wId, tags, receipt, voice ->
                                    repository.modifyRecentEntry(
                                        original = orig,
                                        newAmountMinor = amt,
                                        newCurrency = cur,
                                        newCategoryOrSourceId = catId,
                                        newCategoryOrSourceName = catName,
                                        newMotif = catName,
                                        newVaultId = vId,
                                        newNote = note,
                                        newDateEpochDay = date,
                                        newWalletId = wId,
                                        newTags = tags,
                                        newReceiptImagePath = receipt,
                                        newVoiceMemoPath = voice
                                    )
                                },
                                onSubmitBatch = repository::addBatchExpenses,
                                onCreateCategory = { name, iconKey ->
                                    repository.addCategoryOrSource(ItemKind.EXPENSE_CATEGORY, name, iconKey)
                                },
                                onSaveTemplate = { tpl ->
                                    repository.addQuickTemplate(
                                        label = tpl.label,
                                        amountMinor = tpl.amountMinor,
                                        currency = tpl.currency,
                                        isIncome = false,
                                        categoryOrSourceId = tpl.categoryOrSourceId,
                                        categoryOrSourceName = tpl.categoryOrSourceName,
                                        iconKey = tpl.iconKey,
                                        walletId = tpl.walletId
                                    )
                                },
                                onDeleteTemplate = repository::deleteQuickTemplate,
                                onNeedArbitrage = { cur, amount, catId, catName, note ->
                                    overlayStack.removeAt(overlayStack.lastIndex)
                                    overlayStack.add(
                                        OverlayRoute.WithdrawalArbitrage(
                                            currency = cur,
                                            amountMinor = amount,
                                            motif = catName,
                                            asExpenseCategoryId = catId,
                                            asExpenseCategoryName = catName,
                                            expenseNote = note
                                        )
                                    )
                                }
                            )
                        }
                        is OverlayRoute.IncomeEntry -> {
                            val editingEntry = top.editingEntryId?.let { id ->
                                state.entries.firstOrNull { it.id == id }
                            }
                            QuickIncomeScreen(
                                state = state,
                                strings = strings,
                                todayEpochDay = today,
                                initialCurrency = top.initialCurrency,
                                initialAmountMinor = top.initialAmountMinor,
                                editingEntry = editingEntry,
                                onClose = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onSubmitIncome = { amt, cur, motif, srcId, srcName, vId, date, wId, tags, voice ->
                                    repository.addIncome(
                                        amountMinor = amt,
                                        currency = cur,
                                        motif = motif,
                                        sourceId = srcId,
                                        sourceName = srcName,
                                        destinationVaultId = vId,
                                        dateEpochDay = date,
                                        walletId = wId,
                                        tags = tags,
                                        voiceMemoPath = voice
                                    )
                                },
                                onModifyIncome = { orig, amt, cur, srcId, srcName, motif, vId, date, wId, tags, voice ->
                                    repository.modifyRecentEntry(
                                        original = orig,
                                        newAmountMinor = amt,
                                        newCurrency = cur,
                                        newCategoryOrSourceId = srcId,
                                        newCategoryOrSourceName = srcName,
                                        newMotif = motif,
                                        newVaultId = vId,
                                        newNote = orig.note,
                                        newDateEpochDay = date,
                                        newWalletId = wId,
                                        newTags = tags,
                                        newVoiceMemoPath = voice
                                    )
                                },
                                onCreateSource = { name, iconKey ->
                                    repository.addCategoryOrSource(ItemKind.INCOME_SOURCE, name, iconKey)
                                }
                            )
                        }
                        is OverlayRoute.Wallets -> {
                            WalletsAndTransferScreen(
                                state = state,
                                strings = strings,
                                initialCurrency = top.initialCurrency,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onCreateWallet = { name, cur, kind -> repository.createWallet(name, cur, kind) },
                                onDeleteWallet = repository::deleteWallet,
                                onTransferBetweenWallets = repository::transferBetweenWallets,
                                onExchangeCurrency = repository::exchangeCurrency,
                                onFreeBalanceAction = repository::recordFreeBalanceAction
                            )
                        }
                        OverlayRoute.Budgets -> {
                            BudgetsEnvelopesScreen(
                                state = state,
                                strings = strings,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onUpsertBudget = repository::upsertCategoryBudget,
                                onDeleteBudget = repository::deleteCategoryBudget
                            )
                        }
                        OverlayRoute.Debts -> {
                            DebtsAndLoansScreen(
                                state = state,
                                strings = strings,
                                todayEpochDay = today,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onCreateDebt = repository::createDebt,
                                onRecordRepayment = repository::recordDebtRepayment,
                                onDeleteDebt = repository::deleteDebt
                            )
                        }
                        OverlayRoute.VaultCreate -> {
                            VaultCreateScreen(
                                strings = strings,
                                todayEpochDay = today,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onCreate = repository::createVault
                            )
                        }
                        is OverlayRoute.VaultDetail -> {
                            val vault = state.vaults.firstOrNull { it.id == top.vaultId }
                            if (vault == null) {
                                overlayStack.removeAt(overlayStack.lastIndex)
                            } else {
                                VaultDetailScreen(
                                    vault = vault,
                                    allVaults = state.vaults,
                                    entries = state.entries,
                                    milestones = state.milestones,
                                    strings = strings,
                                    todayEpochDay = today,
                                    onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                    onCheckMilestone = { ms, actual -> repository.checkVaultMilestone(vault, ms, actual) },
                                    onDeposit = { amt, fromFree, m -> repository.depositToVault(vault, amt, fromFree, m) },
                                    onWithdraw = { amt, toFree, m -> repository.withdrawFromVault(vault, amt, toFree, m) },
                                    onTransferToVault = { dest, amt, m -> repository.transferBetweenVaults(vault, dest, amt, m) },
                                    onReverseEntry = repository::reverseEntry,
                                    onUpdateVault = { name, target, dead, r, rule ->
                                        repository.updateVault(vault, name, target, dead, r, rule)
                                    },
                                    onSetArchived = { archived -> repository.setVaultArchived(vault, archived) },
                                    onDeleteVault = { transferToFree -> repository.deleteVault(vault, transferToFree) }
                                )
                            }
                        }
                        is OverlayRoute.WithdrawalArbitrage -> {
                            WithdrawalArbitrageScreen(
                                state = state,
                                strings = strings,
                                initialCurrency = top.currency,
                                initialAmountMinor = top.amountMinor,
                                initialMotif = top.motif,
                                asExpenseCategoryId = top.asExpenseCategoryId,
                                asExpenseCategoryName = top.asExpenseCategoryName,
                                expenseNote = top.expenseNote,
                                plannedExpenseToConfirmId = top.plannedExpenseId,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onConfirm = repository::executeArbitratedWithdrawal
                            )
                        }
                        OverlayRoute.Detective -> {
                            ReconciliationDetectiveScreen(
                                state = state,
                                strings = strings,
                                todayEpochDay = today,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onOpenForgottenExpense = { cur, amt ->
                                    overlayStack.add(
                                        OverlayRoute.ExpenseEntry(
                                            initialCurrency = cur,
                                            initialAmountMinor = amt.takeIf { it > 0L }
                                        )
                                    )
                                },
                                onOpenForgottenIncome = { cur, amt ->
                                    overlayStack.add(
                                        OverlayRoute.IncomeEntry(
                                            initialCurrency = cur,
                                            initialAmountMinor = amt.takeIf { it > 0L }
                                        )
                                    )
                                },
                                onOpenHistoryForCurrency = { cur ->
                                    overlayStack.add(OverlayRoute.LedgerHistory(initialCurrency = cur))
                                },
                                onRecordAligned = repository::recordAlignedReconciliation,
                                onResolveAdjustment = repository::resolveDiscrepancyWithAdjustment
                            )
                        }
                        is OverlayRoute.LedgerHistory -> {
                            LedgerHistoryScreen(
                                state = state,
                                strings = strings,
                                todayEpochDay = today,
                                initialCurrency = top.initialCurrency,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onEditEntry = { entry ->
                                    when (entry.type) {
                                        EntryType.EXPENSE -> overlayStack.add(
                                            OverlayRoute.ExpenseEntry(
                                                initialCurrency = entry.currency,
                                                editingEntryId = entry.id
                                            )
                                        )
                                        EntryType.INCOME -> overlayStack.add(
                                            OverlayRoute.IncomeEntry(
                                                initialCurrency = entry.currency,
                                                editingEntryId = entry.id
                                            )
                                        )
                                        else -> Unit
                                    }
                                },
                                onReverseEntry = repository::reverseEntry,
                                onDeleteCleanedEntry = repository::deleteCleanedHistoryEntry,
                                onPurgeOldHistory = repository::purgeHistoryBefore
                            )
                        }
                        OverlayRoute.Settings -> {
                            SettingsScreen(
                                state = state,
                                strings = strings,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onLanguageChange = repository::setLanguage,
                                onThemeModeChange = repository::setThemeMode,
                                onIndicativeRateChange = repository::setIndicativeRate,
                                onUpdateNotificationPref = repository::updateNotificationPref,
                                onAutoLockMinutesChange = repository::setAutoLockMinutes,
                                onChangePin = repository::changePin,
                                onBiometricChange = repository::setBiometricEnabled,
                                onScreenPrivacyChange = repository::setScreenPrivacyEnabled,
                                onSensitiveContentVisible = { hasSensitiveOverlay = it },
                                onAdConsentChange = repository::setAdConsentGranted,
                                onExportBackupBytes = repository::exportEncryptedBackupBytes,
                                onImportBackupBytes = repository::importEncryptedBackupBytes,
                                onExportCsvBytes = repository::exportCsvBytes,
                                onOpenCategoriesSources = { overlayStack.add(OverlayRoute.CategoriesSources) }
                            )
                        }
                        OverlayRoute.CategoriesSources -> {
                            CategoriesSourcesScreen(
                                state = state,
                                strings = strings,
                                onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                                onAdd = repository::addCategoryOrSource,
                                onToggleHide = repository::toggleHideCategoryOrSource,
                                onDelete = repository::deleteUnusedCategoryOrSource
                            )
                        }
                    }
                }

                else -> {
                    Scaffold(
                        containerColor = c.backgroundCanvas,
                        bottomBar = {
                            PlozaBottomNav(
                                activeTab = activeTab,
                                labels = listOf(
                                    strings.navBalances,
                                    strings.navEntry,
                                    strings.navVaults,
                                    strings.navPlanning,
                                    strings.navReports
                                ),
                                onSelectTab = { tab ->
                                    if (tab == PlozaTab.ENTRY) {
                                        showQuickEntryMenu = true
                                    } else {
                                        activeTab = tab
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (activeTab) {
                                PlozaTab.HOME -> HomeBalancesScreen(
                                    state = state,
                                    strings = strings,
                                    todayEpochDay = today,
                                    isOfflineOrAirplane = isAirplaneMode,
                                    onOpenExpense = { overlayStack.add(OverlayRoute.ExpenseEntry()) },
                                    onOpenIncome = { overlayStack.add(OverlayRoute.IncomeEntry()) },
                                    onOpenVaults = { activeTab = PlozaTab.VAULTS },
                                    onOpenVaultDetail = { vaultId -> overlayStack.add(OverlayRoute.VaultDetail(vaultId)) },
                                    onOpenWallets = { cur -> overlayStack.add(OverlayRoute.Wallets(cur)) },
                                    onOpenBudgets = { overlayStack.add(OverlayRoute.Budgets) },
                                    onOpenDebts = { overlayStack.add(OverlayRoute.Debts) },
                                    onOpenDetective = { overlayStack.add(OverlayRoute.Detective) },
                                    onOpenArbitrage = { cur, amt, motif ->
                                        overlayStack.add(
                                            OverlayRoute.WithdrawalArbitrage(
                                                currency = cur,
                                                amountMinor = amt,
                                                motif = motif
                                            )
                                        )
                                    },
                                    onOpenSettings = { overlayStack.add(OverlayRoute.Settings) },
                                    onOpenPlanning = { activeTab = PlozaTab.PLANNING },
                                    onOpenHistory = { overlayStack.add(OverlayRoute.LedgerHistory()) },
                                    onZeroSpendToday = { repository.recordZeroSpendToday() },
                                    onToggleAmountsMasked = { repository.setAmountsMasked(!state.amountsMasked) },
                                    onDeclareStartingMoney = repository::declareStartingBalances,
                                    onFreeBalanceAction = repository::recordFreeBalanceAction
                                )
                                PlozaTab.VAULTS -> VaultsListScreen(
                                    state = state,
                                    strings = strings,
                                    todayEpochDay = today,
                                    onCreateVault = { overlayStack.add(OverlayRoute.VaultCreate) },
                                    onOpenVault = { id -> overlayStack.add(OverlayRoute.VaultDetail(id)) }
                                )
                                PlozaTab.PLANNING -> PlanningUpcomingScreen(
                                    state = state,
                                    strings = strings,
                                    todayEpochDay = today,
                                    onAddPlanned = repository::addPlannedExpense,
                                    onConfirm = repository::confirmPlannedExpense,
                                    onNeedArbitrageForPlanned = { item ->
                                        overlayStack.add(
                                            OverlayRoute.WithdrawalArbitrage(
                                                currency = item.currency,
                                                amountMinor = item.amountMinor,
                                                motif = item.label,
                                                asExpenseCategoryId = item.categoryId,
                                                asExpenseCategoryName = item.categoryName,
                                                expenseNote = "Planification confirmée",
                                                plannedExpenseId = item.id
                                            )
                                        )
                                    },
                                    onPostpone = repository::postponePlannedExpense,
                                    onCancel = repository::cancelPlannedExpense,
                                    onDeletePlanned = repository::deletePlannedExpense
                                )
                                PlozaTab.REPORTS -> ReportsAnalyticsScreen(
                                    state = state,
                                    strings = strings,
                                    todayEpochDay = today,
                                    isOfflineOrAirplane = isAirplaneMode
                                )
                                PlozaTab.ENTRY -> Unit
                            }
                        }
                    }

                    if (showQuickEntryMenu) {
                        UnifiedEntryQuickMenuDialog(
                            strings = strings,
                            onDismiss = { showQuickEntryMenu = false },
                            onExpense = {
                                showQuickEntryMenu = false
                                overlayStack.add(OverlayRoute.ExpenseEntry())
                            },
                            onIncome = {
                                showQuickEntryMenu = false
                                overlayStack.add(OverlayRoute.IncomeEntry())
                            },
                            onWalletTransfer = {
                                showQuickEntryMenu = false
                                overlayStack.add(OverlayRoute.Wallets(Currency.FC))
                            },
                            onBudgets = {
                                showQuickEntryMenu = false
                                overlayStack.add(OverlayRoute.Budgets)
                            },
                            onDebts = {
                                showQuickEntryMenu = false
                                overlayStack.add(OverlayRoute.Debts)
                            }
                        )
                    }

                    if (showInterstitialAd && !isAirplaneMode && state.adConsentGranted) {
                        NonIntrusiveInterstitialDialog(onDismiss = vm::dismissInterstitialAd)
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (overlayStack.isEmpty()) PlozaDimens.BottomNavHeight + 8.dp else 16.dp)
            )
        }
    }
}

@Composable
private fun UnifiedEntryQuickMenuDialog(
    strings: PlozaStrings,
    onDismiss: () -> Unit,
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onWalletTransfer: () -> Unit,
    onBudgets: () -> Unit,
    onDebts: () -> Unit
) {
    val c = PlozaTheme.colors
    val actions = listOf(
        Triple(PlozaIconCatalog.RemoveCircle, strings.newExpenseTitle, onExpense),
        Triple(PlozaIconCatalog.AddCircle, strings.newIncomeTitle, onIncome),
        Triple(PlozaIconCatalog.Arbitrage, "Change USD ↔ FC / Transfert", onWalletTransfer),
        Triple(PlozaIconCatalog.Budget, strings.budgetsTitle, onBudgets),
        Triple(PlozaIconCatalog.Debt, strings.debtsTitle, onDebts)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.quickActionsMenuTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { (icon, label, action) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.subtleSurface)
                            .clickable(onClick = action)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = c.accentPrimary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(PlozaIconCatalog.ChevronRight, null, tint = c.textSecondary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun PlozaBottomNav(
    activeTab: PlozaTab,
    labels: List<String>,
    onSelectTab: (PlozaTab) -> Unit
) {
    val c = PlozaTheme.colors
    val items: List<Triple<PlozaTab, String, ImageVector>> = listOf(
        Triple(PlozaTab.HOME, labels[0], PlozaIconCatalog.NavBalances),
        Triple(PlozaTab.ENTRY, labels[1], PlozaIconCatalog.NavEntry),
        Triple(PlozaTab.VAULTS, labels[2], PlozaIconCatalog.NavVaults),
        Triple(PlozaTab.PLANNING, labels[3], PlozaIconCatalog.NavPlanning),
        Triple(PlozaTab.REPORTS, labels[4], PlozaIconCatalog.NavReports)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.navBackground)
    ) {
        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PlozaDimens.BottomNavHeight)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            items.forEach { (tab, label, icon) ->
                val active = tab == activeTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (active) c.subtleSurface else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) c.textPrimary else c.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (active) c.textPrimary else c.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
