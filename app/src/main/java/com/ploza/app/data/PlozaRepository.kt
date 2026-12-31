package com.ploza.app.data

import android.content.Context
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.BatchExpenseDraft
import com.ploza.app.domain.BudgetCycle
import com.ploza.app.domain.BudgetHealth
import com.ploza.app.domain.CategoryBudget
import com.ploza.app.domain.CategoryBudgetStatus
import com.ploza.app.domain.CategoryOrSource
import com.ploza.app.domain.Currency
import com.ploza.app.domain.CurrencyBalanceSummary
import com.ploza.app.domain.DebtKind
import com.ploza.app.domain.DebtRecord
import com.ploza.app.domain.DebtStatus
import com.ploza.app.domain.DepositRhythm
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.NotificationPref
import com.ploza.app.domain.NotificationType
import com.ploza.app.domain.PlannedExpense
import com.ploza.app.domain.PlannedStatus
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaScheduleEngine
import com.ploza.app.domain.PlozaVaultSnapshot
import com.ploza.app.domain.QuickTemplate
import com.ploza.app.domain.ReconciliationRecord
import com.ploza.app.domain.Recurrence
import com.ploza.app.domain.ResolutionPath
import com.ploza.app.domain.ScheduleRule
import com.ploza.app.domain.ThemeMode
import com.ploza.app.domain.ValidationResult
import com.ploza.app.domain.Vault
import com.ploza.app.domain.VaultMilestone
import com.ploza.app.domain.WalletAccount
import com.ploza.app.domain.WalletKind
import com.ploza.app.domain.stringsFor
import com.ploza.app.notifications.ReminderReceiver
import com.ploza.app.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

data class PlozaAppState(
    val isInitialized: Boolean = false,
    val onboardingDone: Boolean = false,
    val hasPin: Boolean = false,
    val isUnlocked: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 2,
    val language: AppLanguage = AppLanguage.FR,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val indicativeRateEnabled: Boolean = false,
    val indicativeRateFcPerUsd: Double = 2850.0,
    val adConsentGranted: Boolean = false,
    val amountsMasked: Boolean = false,
    val screenPrivacyEnabled: Boolean = false,
    val storeRecoveryNotice: String? = null,
    val recoveryCode: String = "",
    val lastBackupEpochDay: Long? = null,
    val isBackupReminderDue: Boolean = false,
    val entries: List<LedgerEntry> = emptyList(),
    val vaults: List<Vault> = emptyList(),
    val milestones: List<VaultMilestone> = emptyList(),
    val plannedExpenses: List<PlannedExpense> = emptyList(),
    val categoriesAndSources: List<CategoryOrSource> = emptyList(),
    val reconciliations: List<ReconciliationRecord> = emptyList(),
    val notificationPrefs: List<NotificationPref> = emptyList(),
    val wallets: List<WalletAccount> = emptyList(),
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val usdBudgetStatuses: List<CategoryBudgetStatus> = emptyList(),
    val fcBudgetStatuses: List<CategoryBudgetStatus> = emptyList(),
    val quickTemplates: List<QuickTemplate> = emptyList(),
    val debts: List<DebtRecord> = emptyList(),
    val lastReconciliationEpochDayUsd: Long? = null,
    val lastReconciliationEpochDayFc: Long? = null,
    val usdSummary: CurrencyBalanceSummary = CurrencyBalanceSummary(Currency.USD, 0L, 0L, 0L, emptyList()),
    val fcSummary: CurrencyBalanceSummary = CurrencyBalanceSummary(Currency.FC, 0L, 0L, 0L, emptyList()),
    val todayZeroSpendLogged: Boolean = false,
    val statusBannerMessage: String? = null
)

/**
 * Repository local-first réactif (sans SQLite), adossé au store atomique chiffré AES-256-GCM.
 * Toutes les mutations sont sérialisées par Mutex sur Dispatchers.IO et exposées via StateFlow.
 */
class PlozaRepository(
    private val appContext: Context?,
    private val store: VaultStore,
    val security: SecurityPreferences,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockEpochDay: () -> Long = { LocalDate.now().toEpochDay() },
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val snapshotLock = Any()
    private val persistMutex = Mutex()

    @Volatile
    private var memorySnapshot: PlozaVaultSnapshot? = null

    private val _state = MutableStateFlow(PlozaAppState())
    val state: StateFlow<PlozaAppState> = _state.asStateFlow()

    @Volatile
    private var backgroundedAtMillis: Long? = null

    init {
        scope.launch {
            val snap = store.load()
            synchronized(snapshotLock) {
                if (memorySnapshot == null) {
                    memorySnapshot = snap
                    publishSnapshot(snap, unlockIfNoPin = true, banner = store.lastRecoveryNotice)
                }
            }
        }
    }

    fun todayEpochDay(): Long = clockEpochDay()

    suspend fun awaitInitialized(): PlozaAppState {
        val snap = store.load()
        synchronized(snapshotLock) {
            if (memorySnapshot == null || !_state.value.isInitialized) {
                memorySnapshot = snap
                publishSnapshot(snap, unlockIfNoPin = true, banner = store.lastRecoveryNotice)
            }
        }
        return _state.value
    }

    suspend fun flushPendingWrites() {
        val snap = synchronized(snapshotLock) { memorySnapshot } ?: return
        persistMutex.withLock {
            store.replaceAll(snap)
        }
    }

    fun defaultWalletId(currency: Currency, snapshotWallets: List<WalletAccount> = _state.value.wallets): String? =
        (snapshotWallets.firstOrNull { it.currency == currency && it.isDefault && !it.isArchived }
            ?: snapshotWallets.firstOrNull { it.currency == currency && !it.isArchived }
            ?: snapshotWallets.firstOrNull { it.currency == currency })?.id

    private fun publishSnapshot(
        snapshot: PlozaVaultSnapshot,
        unlockIfNoPin: Boolean = false,
        forceUnlocked: Boolean? = null,
        banner: String? = _state.value.statusBannerMessage
    ) {
        val today = todayEpochDay()
        val entries = snapshot.entries
        val vaults = snapshot.vaults
        val wallets = snapshot.wallets

        // Comptage d'utilisation réel pour interdire la suppression des catégories/sources utilisées (F11)
        val usageCounts = mutableMapOf<String, Int>()
        entries.forEach { e ->
            if (!e.isReversed && e.type != EntryType.REVERSAL) {
                e.categoryOrSourceId?.let { id -> usageCounts[id] = (usageCounts[id] ?: 0) + 1 }
                e.categoryOrSourceName?.let { n -> usageCounts["name:${n.lowercase()}"] = (usageCounts["name:${n.lowercase()}"] ?: 0) + 1 }
            }
        }
        val enrichedCatalog = snapshot.categoriesAndSources.map { item ->
            val count = usageCounts[item.id] ?: usageCounts["name:${item.name.lowercase()}"] ?: 0
            item.copy(usageCount = count)
        }

        val usdSummary = PlozaLedgerEngine.computeBalance(Currency.USD, entries, vaults, wallets)
        val fcSummary = PlozaLedgerEngine.computeBalance(Currency.FC, entries, vaults, wallets)
        val usdBudgets = PlozaLedgerEngine.computeBudgetStatuses(Currency.USD, snapshot.categoryBudgets, entries, today)
        val fcBudgets = PlozaLedgerEngine.computeBudgetStatuses(Currency.FC, snapshot.categoryBudgets, entries, today)
        val zeroSpendToday = entries.any {
            it.type == EntryType.ZERO_SPEND_CHECKIN && !it.isReversed && it.dateEpochDay == today
        }

        val hasPin = security.hasPin()
        val onboardingDone = security.isOnboardingDone()
        val unlocked = when {
            forceUnlocked != null -> forceUnlocked
            unlockIfNoPin -> !hasPin || !onboardingDone
            else -> _state.value.isUnlocked
        }

        val lastBackup = security.getLastBackupEpochDay()
        val activeEntryCount = entries.count { !it.isReversed && it.type != EntryType.REVERSAL }
        val oldestEntryDay = entries.minOfOrNull { it.dateEpochDay }
        val backupReminderDue = activeEntryCount >= 5 && (
            (lastBackup != null && today - lastBackup >= 30L) ||
                (lastBackup == null && oldestEntryDay != null && today - oldestEntryDay >= 30L)
            )

        _state.value = PlozaAppState(
            isInitialized = true,
            onboardingDone = onboardingDone,
            hasPin = hasPin,
            isUnlocked = unlocked,
            biometricEnabled = security.isBiometricEnabled(),
            autoLockMinutes = security.getAutoLockMinutes(),
            language = security.getLanguage(),
            themeMode = security.getThemeMode(),
            indicativeRateEnabled = security.isIndicativeRateEnabled(),
            indicativeRateFcPerUsd = security.getIndicativeRateFcPerUsd(),
            adConsentGranted = security.isAdConsentGranted(),
            amountsMasked = security.isAmountsMasked(),
            screenPrivacyEnabled = security.isScreenPrivacyEnabled(),
            storeRecoveryNotice = store.lastRecoveryNotice,
            recoveryCode = if (hasPin) security.getOrCreateRecoveryCode() else "",
            lastBackupEpochDay = lastBackup,
            isBackupReminderDue = backupReminderDue,
            entries = entries,
            vaults = vaults,
            milestones = snapshot.milestones,
            plannedExpenses = snapshot.plannedExpenses,
            categoriesAndSources = enrichedCatalog,
            reconciliations = snapshot.reconciliations,
            notificationPrefs = snapshot.notificationPrefs,
            wallets = wallets,
            categoryBudgets = snapshot.categoryBudgets,
            usdBudgetStatuses = usdBudgets,
            fcBudgetStatuses = fcBudgets,
            quickTemplates = snapshot.quickTemplates,
            debts = snapshot.debts,
            lastReconciliationEpochDayUsd = snapshot.lastReconciliationEpochDayUsd,
            lastReconciliationEpochDayFc = snapshot.lastReconciliationEpochDayFc,
            usdSummary = usdSummary,
            fcSummary = fcSummary,
            todayZeroSpendLogged = zeroSpendToday,
            statusBannerMessage = banner
        )
    }

    /**
     * V3 : Mutation instantanée en mémoire (< 0,2 ms sur le thread appelant, ZÉRO runBlocking I/O)
     * suivie d'une persistance chiffrée séquentielle sur ioDispatcher.
     */
    private fun mutateStoreSync(
        banner: String? = null,
        forceUnlocked: Boolean? = null,
        transform: (PlozaVaultSnapshot) -> PlozaVaultSnapshot
    ) {
        val nextSnapshot = synchronized(snapshotLock) {
            val base = memorySnapshot ?: EncryptedLocalStore.createSeededSnapshot()
            val updated = EncryptedLocalStore.normalizeSnapshot(transform(base))
            memorySnapshot = updated
            publishSnapshot(updated, forceUnlocked = forceUnlocked, banner = banner)
            updated
        }
        scope.launch {
            persistMutex.withLock {
                val latest = synchronized(snapshotLock) { memorySnapshot } ?: nextSnapshot
                store.replaceAll(latest)
            }
        }
    }

    fun clearBanner() {
        _state.value = _state.value.copy(statusBannerMessage = null)
    }

    fun lockAppIfPinSet() {
        if (security.hasPin() && security.isOnboardingDone()) {
            _state.value = _state.value.copy(isUnlocked = false)
        }
    }

    fun onAppBackgrounded() {
        backgroundedAtMillis = clockMillis()
    }

    fun onAppForegrounded() {
        val bgAt = backgroundedAtMillis ?: return
        backgroundedAtMillis = null
        val minutes = security.getAutoLockMinutes()
        val timeoutMs = if (minutes <= 0) 0L else minutes * 60_000L
        if (clockMillis() - bgAt >= timeoutMs) {
            lockAppIfPinSet()
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val ok = security.verifyPin(pin)
        if (ok) {
            _state.value = _state.value.copy(isUnlocked = true)
        }
        return ok
    }

    fun unlockWithBiometricSuccess() {
        _state.value = _state.value.copy(isUnlocked = true)
    }

    /**
     * F01 & F12 + V2 (P1) : Premier lancement — PIN obligatoire + Argent disponible de départ
     * (ventilable entre Espèces et Mobile Money en FC et en USD).
     */
    fun completeOnboarding(
        pin: String,
        biometricEnabled: Boolean,
        initialUsdMinor: Long?,
        initialFcMinor: Long?,
        eveningReminderEnabled: Boolean,
        initialUsdMomoMinor: Long? = null,
        initialFcMomoMinor: Long? = null
    ): ValidationResult {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
            return ValidationResult.error("Code PIN obligatoire : 4 à 6 chiffres.")
        }
        security.savePin(pin)
        security.getOrCreateRecoveryCode()
        security.setBiometricEnabled(biometricEnabled)
        security.setOnboardingDone(true)

        val now = clockMillis()
        val today = todayEpochDay()
        mutateStoreSync(banner = "PLŌZA prêt · Données chiffrées localement.", forceUnlocked = true) { snap ->
            val newEntries = snap.entries.toMutableList()
            var offset = 0L
            fun addInit(amount: Long?, cur: Currency, walletId: String, label: String) {
                if (amount != null && amount > 0L) {
                    newEntries.add(
                        LedgerEntry(
                            id = UUID.randomUUID().toString(),
                            type = EntryType.INITIAL_BALANCE,
                            currency = cur,
                            amountMinor = amount,
                            signedFreeDeltaMinor = amount,
                            signedVaultDeltaMinor = 0L,
                            walletId = walletId,
                            motif = label,
                            dateEpochDay = today,
                            createdAtMillis = now + (offset++)
                        )
                    )
                }
            }
            addInit(initialFcMinor, Currency.FC, "wallet_cash_fc", "Solde initial déclaré · Espèces")
            addInit(initialFcMomoMinor, Currency.FC, "wallet_momo_fc", "Solde initial déclaré · Mobile Money")
            addInit(initialUsdMinor, Currency.USD, "wallet_cash_usd", "Solde initial déclaré · Espèces")
            addInit(initialUsdMomoMinor, Currency.USD, "wallet_momo_usd", "Solde initial déclaré · Mobile Money")

            val updatedPrefs = snap.notificationPrefs.map { pref ->
                if (pref.type == NotificationType.EVENING_CHECKIN) {
                    pref.copy(enabled = eveningReminderEnabled)
                } else pref
            }
            snap.copy(entries = newEntries, notificationPrefs = updatedPrefs)
        }
        scheduleNotificationsIfContext()
        return ValidationResult.ok()
    }

    /**
     * V2 (P1) — Déclaration directe de l'argent disponible au départ par portefeuille depuis l'Accueil.
     */
    fun declareStartingBalances(
        fcCashMinor: Long?,
        fcMomoMinor: Long?,
        usdCashMinor: Long?,
        usdMomoMinor: Long?
    ): ValidationResult {
        val items = listOf(
            Triple(fcCashMinor, Currency.FC, "wallet_cash_fc" to "Espèces"),
            Triple(fcMomoMinor, Currency.FC, "wallet_momo_fc" to "Mobile Money"),
            Triple(usdCashMinor, Currency.USD, "wallet_cash_usd" to "Espèces"),
            Triple(usdMomoMinor, Currency.USD, "wallet_momo_usd" to "Mobile Money")
        ).filter { (amt, _, _) -> amt != null && amt > 0L }

        if (items.isEmpty()) {
            return ValidationResult.error("Saisissez au moins un montant disponible supérieur à zéro.")
        }

        val today = todayEpochDay()
        val now = clockMillis()
        mutateStoreSync(banner = "Argent disponible enregistré.") { snap ->
            val created = items.mapIndexed { idx, (amt, cur, walletInfo) ->
                LedgerEntry(
                    id = UUID.randomUUID().toString(),
                    type = EntryType.INITIAL_BALANCE,
                    currency = cur,
                    amountMinor = amt!!,
                    signedFreeDeltaMinor = amt,
                    signedVaultDeltaMinor = 0L,
                    walletId = walletInfo.first,
                    motif = "Argent disponible déclaré · ${walletInfo.second}",
                    dateEpochDay = today,
                    createdAtMillis = now + idx
                )
            }
            snap.copy(entries = created + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * V2 (P1) — Création, archivage et transferts entre portefeuilles (Espèces, M-Pesa, Airtel, Orange, Banque).
     */
    fun createWallet(
        name: String,
        currency: Currency,
        kind: WalletKind,
        iconKey: String = when (kind) {
            WalletKind.CASH -> "wallet"
            WalletKind.MOBILE_MONEY -> "smartphone"
            WalletKind.BANK -> "account_balance"
            WalletKind.OTHER -> "wallet"
        }
    ): ValidationResult {
        if (name.isBlank()) return ValidationResult.error("Nom du portefeuille obligatoire.")
        val dup = _state.value.wallets.any {
            it.currency == currency && !it.isArchived && it.name.equals(name.trim(), ignoreCase = true)
        }
        if (dup) return ValidationResult.error("Ce portefeuille existe déjà en ${currency.code}.")

        val wallet = WalletAccount(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            currency = currency,
            kind = kind,
            iconKey = iconKey,
            isDefault = false,
            isArchived = false,
            createdAtMillis = clockMillis()
        )
        mutateStoreSync(banner = "Portefeuille « ${wallet.name} » (${currency.code}) créé.") { snap ->
            snap.copy(wallets = snap.wallets + wallet)
        }
        return ValidationResult.ok()
    }

    fun transferBetweenWallets(
        sourceWalletId: String,
        destinationWalletId: String,
        amountMinor: Long,
        motif: String
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        val curState = _state.value
        val src = curState.wallets.firstOrNull { it.id == sourceWalletId && !it.isArchived }
            ?: return ValidationResult.error("Portefeuille source introuvable.")
        val dst = curState.wallets.firstOrNull { it.id == destinationWalletId && !it.isArchived }
            ?: return ValidationResult.error("Portefeuille destination introuvable.")
        if (src.currency != dst.currency) {
            return ValidationResult.error("Le transfert n'est possible qu'entre portefeuilles de même devise.")
        }
        if (src.id == dst.id) {
            return ValidationResult.error("Sélectionnez deux portefeuilles différents.")
        }
        val srcBalance = PlozaLedgerEngine.computeWalletBalance(src.id, src.currency, curState.entries, curState.wallets)
        if (amountMinor > srcBalance) {
            return ValidationResult.error("Solde insuffisant dans « ${src.name} » (${MoneyFormatter.format(srcBalance, src.currency)}).")
        }
        val (outEntry, inEntry) = PlozaLedgerEngine.buildWalletToWalletTransferEntries(
            sourceWallet = src,
            destinationWallet = dst,
            amountMinor = amountMinor,
            motif = motif,
            todayEpochDay = todayEpochDay(),
            nowMillis = clockMillis()
        )
        mutateStoreSync(banner = "Transfert « ${src.name} → ${dst.name} » enregistré (0 impact dépenses).") { snap ->
            snap.copy(entries = listOf(inEntry, outEntry) + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * V3.1 — Opération réelle de change de devises (USD ↔ FC) :
     * Débite le portefeuille source en devise A et crédite le portefeuille destination en devise B
     * sans créer de fausse dépense ni de faux revenu dans les rapports.
     */
    fun exchangeCurrency(
        sourceWalletId: String,
        destinationWalletId: String,
        sourceAmountMinor: Long,
        destinationAmountMinor: Long,
        motif: String
    ): ValidationResult {
        if (sourceAmountMinor <= 0L || destinationAmountMinor <= 0L) {
            return ValidationResult.error("Les montants sorti et reçu doivent être supérieurs à zéro.")
        }
        if (sourceAmountMinor > MoneyFormatter.MAX_AMOUNT_MINOR || destinationAmountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) {
            return ValidationResult.error("Montant hors limite autorisée.")
        }
        val curState = _state.value
        val src = curState.wallets.firstOrNull { it.id == sourceWalletId && !it.isArchived }
            ?: return ValidationResult.error("Portefeuille source introuvable.")
        val dst = curState.wallets.firstOrNull { it.id == destinationWalletId && !it.isArchived }
            ?: return ValidationResult.error("Portefeuille destination introuvable.")
        if (src.currency == dst.currency) {
            return ValidationResult.error("Sélectionnez deux devises différentes (USD ↔ FC).")
        }
        val srcBal = PlozaLedgerEngine.computeWalletBalance(src.id, src.currency, curState.entries, curState.wallets)
        if (sourceAmountMinor > srcBal) {
            return ValidationResult.error(
                "Solde insuffisant dans « ${src.name} » (${MoneyFormatter.format(srcBal, src.currency)})."
            )
        }
        val (outEntry, inEntry) = PlozaLedgerEngine.buildCurrencyExchangeEntries(
            sourceWallet = src,
            destinationWallet = dst,
            sourceAmountMinor = sourceAmountMinor,
            destinationAmountMinor = destinationAmountMinor,
            motif = motif,
            todayEpochDay = todayEpochDay(),
            nowMillis = clockMillis()
        )
        mutateStoreSync(
            banner = "Change ${MoneyFormatter.format(sourceAmountMinor, src.currency)} → ${MoneyFormatter.format(destinationAmountMinor, dst.currency)} enregistré."
        ) { snap ->
            snap.copy(entries = listOf(inEntry, outEntry) + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * V3.1 CRUD — Suppression d'un portefeuille personnalisé dont le solde est nul.
     */
    fun deleteWallet(walletId: String): ValidationResult {
        val curState = _state.value
        val wallet = curState.wallets.firstOrNull { it.id == walletId }
            ?: return ValidationResult.error("Portefeuille introuvable.")
        if (wallet.isDefault) {
            return ValidationResult.error("Le portefeuille principal ne peut pas être supprimé.")
        }
        val bal = PlozaLedgerEngine.computeWalletBalance(wallet.id, wallet.currency, curState.entries, curState.wallets)
        if (bal != 0L) {
            return ValidationResult.error(
                "Transférez d'abord le solde restant (${MoneyFormatter.format(bal, wallet.currency)}) avant de supprimer ce portefeuille."
            )
        }
        mutateStoreSync(banner = "Portefeuille « ${wallet.name} » supprimé.") { snap ->
            snap.copy(wallets = snap.wallets.filterNot { it.id == walletId })
        }
        return ValidationResult.ok()
    }

    /**
     * V2 (P2) — Budgets & Enveloppes par catégorie (Hebdo / Mensuel, mono-devise RG01).
     */
    fun upsertCategoryBudget(
        categoryId: String,
        categoryName: String,
        iconKey: String,
        currency: Currency,
        limitMinor: Long,
        cycle: BudgetCycle
    ): ValidationResult {
        if (categoryName.isBlank()) return ValidationResult.error("Catégorie obligatoire.")
        if (limitMinor <= 0L) return ValidationResult.error("Plafond supérieur à zéro requis.")
        val now = clockMillis()
        mutateStoreSync(banner = "Budget « $categoryName » (${currency.code}) enregistré.") { snap ->
            val existingIdx = snap.categoryBudgets.indexOfFirst {
                it.currency == currency && it.categoryId == categoryId && it.cycle == cycle
            }
            val next = snap.categoryBudgets.toMutableList()
            if (existingIdx >= 0) {
                next[existingIdx] = next[existingIdx].copy(
                    categoryName = categoryName,
                    iconKey = iconKey,
                    limitMinor = limitMinor
                )
            } else {
                next.add(
                    CategoryBudget(
                        id = UUID.randomUUID().toString(),
                        categoryId = categoryId,
                        categoryName = categoryName,
                        currency = currency,
                        limitMinor = limitMinor,
                        cycle = cycle,
                        iconKey = iconKey,
                        createdAtMillis = now
                    )
                )
            }
            snap.copy(categoryBudgets = next)
        }
        return ValidationResult.ok()
    }

    fun deleteCategoryBudget(budgetId: String) {
        mutateStoreSync(banner = "Enveloppe budgétaire supprimée.") { snap ->
            snap.copy(categoryBudgets = snap.categoryBudgets.filterNot { it.id == budgetId })
        }
    }

    /**
     * V2 (P3) — Raccourcis / Modèles de saisie rapide 1-tap.
     */
    fun addQuickTemplate(
        label: String,
        amountMinor: Long,
        currency: Currency,
        isIncome: Boolean,
        categoryOrSourceId: String?,
        categoryOrSourceName: String,
        iconKey: String,
        walletId: String? = null
    ): ValidationResult {
        if (label.isBlank()) return ValidationResult.error("Nom du raccourci obligatoire.")
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        val tpl = QuickTemplate(
            id = UUID.randomUUID().toString(),
            label = label.trim(),
            amountMinor = amountMinor,
            currency = currency,
            isIncome = isIncome,
            categoryOrSourceId = categoryOrSourceId,
            categoryOrSourceName = categoryOrSourceName,
            iconKey = iconKey,
            walletId = walletId,
            createdAtMillis = clockMillis()
        )
        mutateStoreSync(banner = "Raccourci « ${tpl.label} » enregistré.") { snap ->
            snap.copy(quickTemplates = listOf(tpl) + snap.quickTemplates)
        }
        return ValidationResult.ok()
    }

    fun deleteQuickTemplate(templateId: String) {
        mutateStoreSync(banner = "Raccourci supprimé.") { snap ->
            snap.copy(quickTemplates = snap.quickTemplates.filterNot { it.id == templateId })
        }
    }

    /**
     * V2 (P4) — Dettes & Prêts (« On me doit » / « Je dois ») synchronisés avec les portefeuilles.
     */
    fun createDebt(
        personName: String,
        kind: DebtKind,
        currency: Currency,
        principalMinor: Long,
        motif: String,
        dueEpochDay: Long?,
        walletId: String? = null,
        impactBalanceNow: Boolean = true
    ): ValidationResult {
        if (personName.isBlank()) return ValidationResult.error("Nom de la personne obligatoire.")
        if (principalMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        val cleanMotif = motif.ifBlank {
            if (kind == DebtKind.LENT_BY_ME) "Prêt accordé à ${personName.trim()}"
            else "Emprunt auprès de ${personName.trim()}"
        }
        val curState = _state.value
        val resolvedWallet = walletId ?: defaultWalletId(currency)
        if (impactBalanceNow && kind == DebtKind.LENT_BY_ME) {
            val summary = if (currency == Currency.USD) curState.usdSummary else curState.fcSummary
            if (principalMinor > summary.freeBalanceMinor) {
                return ValidationResult.error("Solde libre ${currency.code} insuffisant pour prêter ce montant.")
            }
        }

        val now = clockMillis()
        val today = todayEpochDay()
        val debtId = UUID.randomUUID().toString()
        val debt = DebtRecord(
            id = debtId,
            personName = personName.trim(),
            kind = kind,
            currency = currency,
            principalMinor = principalMinor,
            settledMinor = 0L,
            motif = cleanMotif,
            dueEpochDay = dueEpochDay,
            status = DebtStatus.OPEN,
            walletId = resolvedWallet,
            createdAtMillis = now
        )

        mutateStoreSync(
            banner = if (kind == DebtKind.LENT_BY_ME) "Créance enregistrée (${debt.personName})."
            else "Dette enregistrée (${debt.personName})."
        ) { snap ->
            val nextEntries = if (!impactBalanceNow) {
                snap.entries
            } else {
                val entry = if (kind == DebtKind.LENT_BY_ME) {
                    LedgerEntry(
                        id = UUID.randomUUID().toString(),
                        type = EntryType.EXPENSE,
                        currency = currency,
                        amountMinor = principalMinor,
                        signedFreeDeltaMinor = -principalMinor,
                        signedVaultDeltaMinor = 0L,
                        walletId = resolvedWallet,
                        categoryOrSourceId = "cat_dette",
                        categoryOrSourceName = "Dette",
                        motif = "Prêt à ${debt.personName} · $cleanMotif",
                        dateEpochDay = today,
                        createdAtMillis = now,
                        linkedDebtId = debtId
                    )
                } else {
                    LedgerEntry(
                        id = UUID.randomUUID().toString(),
                        type = EntryType.FREE_DEPOSIT,
                        currency = currency,
                        amountMinor = principalMinor,
                        signedFreeDeltaMinor = principalMinor,
                        signedVaultDeltaMinor = 0L,
                        walletId = resolvedWallet,
                        motif = "Emprunt de ${debt.personName} · $cleanMotif",
                        dateEpochDay = today,
                        createdAtMillis = now,
                        linkedDebtId = debtId
                    )
                }
                listOf(entry) + snap.entries
            }
            snap.copy(
                debts = listOf(debt) + snap.debts,
                entries = nextEntries
            )
        }
        return ValidationResult.ok()
    }

    fun recordDebtRepayment(
        debtId: String,
        amountMinor: Long,
        walletId: String? = null
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        val curState = _state.value
        val debt = curState.debts.firstOrNull { it.id == debtId }
            ?: return ValidationResult.error("Dossier de dette introuvable.")
        if (debt.status == DebtStatus.SETTLED || debt.remainingMinor <= 0L) {
            return ValidationResult.error("Cette dette est déjà soldée.")
        }
        if (amountMinor > debt.remainingMinor) {
            return ValidationResult.error("Montant supérieur au reste dû (${MoneyFormatter.format(debt.remainingMinor, debt.currency)}).")
        }
        if (debt.kind == DebtKind.BORROWED_BY_ME) {
            val summary = if (debt.currency == Currency.USD) curState.usdSummary else curState.fcSummary
            if (amountMinor > summary.freeBalanceMinor) {
                return ValidationResult.error("Solde libre ${debt.currency.code} insuffisant pour ce remboursement.")
            }
        }

        val resolvedWallet = walletId ?: debt.walletId ?: defaultWalletId(debt.currency)
        val newSettled = debt.settledMinor + amountMinor
        val isNowSettled = newSettled >= debt.principalMinor
        val today = todayEpochDay()
        val now = clockMillis()

        mutateStoreSync(
            banner = if (isNowSettled) "Dossier « ${debt.personName} » intégralement soldé."
            else "Remboursement partiel enregistré (${debt.personName})."
        ) { snap ->
            val entry = if (debt.kind == DebtKind.LENT_BY_ME) {
                LedgerEntry(
                    id = UUID.randomUUID().toString(),
                    type = EntryType.INCOME,
                    currency = debt.currency,
                    amountMinor = amountMinor,
                    signedFreeDeltaMinor = amountMinor,
                    signedVaultDeltaMinor = 0L,
                    walletId = resolvedWallet,
                    categoryOrSourceId = "src_remboursement",
                    categoryOrSourceName = "Remboursement",
                    motif = "Remboursement reçu · ${debt.personName}",
                    dateEpochDay = today,
                    createdAtMillis = now,
                    linkedDebtId = debt.id
                )
            } else {
                LedgerEntry(
                    id = UUID.randomUUID().toString(),
                    type = EntryType.EXPENSE,
                    currency = debt.currency,
                    amountMinor = amountMinor,
                    signedFreeDeltaMinor = -amountMinor,
                    signedVaultDeltaMinor = 0L,
                    walletId = resolvedWallet,
                    categoryOrSourceId = "cat_dette",
                    categoryOrSourceName = "Dette",
                    motif = "Remboursement versé · ${debt.personName}",
                    dateEpochDay = today,
                    createdAtMillis = now,
                    linkedDebtId = debt.id
                )
            }
            val updatedDebts = snap.debts.map { d ->
                if (d.id == debt.id) {
                    d.copy(
                        settledMinor = newSettled,
                        status = if (isNowSettled) DebtStatus.SETTLED else DebtStatus.OPEN
                    )
                } else d
            }
            snap.copy(
                debts = updatedDebts,
                entries = listOf(entry) + snap.entries
            )
        }
        return ValidationResult.ok()
    }

    fun deleteDebt(debtId: String) {
        mutateStoreSync(banner = "Dossier supprimé.") { snap ->
            snap.copy(debts = snap.debts.filterNot { it.id == debtId })
        }
    }

    /**
     * V2 (P5) — Génération du contenu CSV complet sur Dispatchers.IO.
     */
    suspend fun exportCsvBytes(): Result<ByteArray> = withContext(ioDispatcher) {
        runCatching {
            flushPendingWrites()
            val snap = store.load()
            val csv = PlozaLedgerEngine.exportEntriesToCsv(
                entries = snap.entries,
                wallets = snap.wallets,
                vaults = snap.vaults,
                categories = snap.categoriesAndSources,
                language = _state.value.language
            )
            csv.toByteArray(Charsets.UTF_8)
        }
    }

    fun setAmountsMasked(masked: Boolean) {
        security.setAmountsMasked(masked)
        _state.value = _state.value.copy(amountsMasked = masked)
    }

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        security.setScreenPrivacyEnabled(enabled)
        _state.value = _state.value.copy(screenPrivacyEnabled = enabled)
    }

    fun changePin(currentPin: String, newPin: String): ValidationResult {
        if (security.hasPin() && !security.verifyPin(currentPin)) {
            return ValidationResult.error("Code PIN actuel incorrect.")
        }
        if (!security.savePin(newPin)) {
            return ValidationResult.error("Nouveau PIN : 4 à 6 chiffres requis.")
        }
        _state.value = _state.value.copy(
            hasPin = true,
            recoveryCode = security.getOrCreateRecoveryCode(),
            statusBannerMessage = "Code PIN mis à jour."
        )
        return ValidationResult.ok()
    }

    fun resetPinWithRecoveryCode(recoveryCodeInput: String, newPin: String): ValidationResult {
        if (!security.verifyRecoveryCode(recoveryCodeInput)) {
            return ValidationResult.error("Code de récupération incorrect.")
        }
        if (!security.savePin(newPin)) {
            return ValidationResult.error("Nouveau PIN : 4 à 6 chiffres requis.")
        }
        _state.value = _state.value.copy(
            hasPin = true,
            isUnlocked = true,
            recoveryCode = security.getOrCreateRecoveryCode(),
            statusBannerMessage = "Code PIN réinitialisé avec succès."
        )
        return ValidationResult.ok()
    }

    fun factoryResetAllData() {
        security.resetAllSecurity()
        val seeded = EncryptedLocalStore.createSeededSnapshot()
        synchronized(snapshotLock) {
            memorySnapshot = seeded
            publishSnapshot(seeded, unlockIfNoPin = true, banner = "Application réinitialisée.")
        }
        scope.launch {
            persistMutex.withLock {
                store.replaceAll(seeded)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        security.setLanguage(language)
        _state.value = _state.value.copy(language = language)
    }

    fun setThemeMode(mode: ThemeMode) {
        security.setThemeMode(mode)
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        security.setBiometricEnabled(enabled)
        _state.value = _state.value.copy(biometricEnabled = enabled)
    }

    fun setAutoLockMinutes(minutes: Int) {
        security.setAutoLockMinutes(minutes)
        _state.value = _state.value.copy(autoLockMinutes = minutes)
    }

    fun setIndicativeRate(enabled: Boolean, rateFcPerUsd: Double) {
        security.setIndicativeRateEnabled(enabled)
        if (rateFcPerUsd > 0.0) security.setIndicativeRateFcPerUsd(rateFcPerUsd)
        _state.value = _state.value.copy(
            indicativeRateEnabled = enabled,
            indicativeRateFcPerUsd = if (rateFcPerUsd > 0.0) rateFcPerUsd else _state.value.indicativeRateFcPerUsd
        )
    }

    fun setAdConsentGranted(granted: Boolean) {
        security.setAdConsentGranted(granted)
        _state.value = _state.value.copy(adConsentGranted = granted)
    }

    fun updateNotificationPref(pref: NotificationPref) {
        mutateStoreSync { snap ->
            snap.copy(
                notificationPrefs = snap.notificationPrefs.map {
                    if (it.type == pref.type) pref else it
                }
            )
        }
        scheduleNotificationsIfContext()
    }

    private fun scheduleNotificationsIfContext() {
        val ctx = appContext ?: return
        ReminderScheduler.scheduleAll(ctx, _state.value.notificationPrefs)
    }

    /**
     * F06 / CA-07 : Pointage 1-tap "Rien dépensé aujourd'hui".
     */
    fun recordZeroSpendToday(): ValidationResult {
        val today = todayEpochDay()
        if (_state.value.entries.any {
                it.type == EntryType.ZERO_SPEND_CHECKIN && !it.isReversed && it.dateEpochDay == today
            }
        ) {
            return ValidationResult.ok()
        }
        mutateStoreSync(banner = stringsFor(_state.value.language).eveningCheckinDone) { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.ZERO_SPEND_CHECKIN,
                currency = Currency.FC,
                amountMinor = 0L,
                signedFreeDeltaMinor = 0L,
                signedVaultDeltaMinor = 0L,
                motif = "Rien dépensé aujourd'hui",
                dateEpochDay = today,
                createdAtMillis = clockMillis()
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * F06 / RG04 / RG06 / RG12 + V2 (Portefeuille, Tags, Photo reçu, Mémo vocal, Alerte Budget) :
     * Enregistre une dépense depuis un portefeuille du Solde libre ou depuis un coffre direct.
     */
    fun addExpense(
        amountMinor: Long,
        currency: Currency,
        categoryId: String?,
        categoryName: String,
        originVaultId: String?,
        note: String?,
        dateEpochDay: Long,
        walletId: String? = null,
        tags: List<String> = emptyList(),
        receiptImagePath: String? = null,
        voiceMemoPath: String? = null
    ): ValidationResult {
        val today = todayEpochDay()
        val validation = PlozaLedgerEngine.validateExpense(amountMinor, categoryName, dateEpochDay, today)
        if (!validation.isValid) return validation

        val curState = _state.value
        if (originVaultId != null) {
            val vault = curState.vaults.firstOrNull { it.id == originVaultId && !it.isArchived }
                ?: return ValidationResult.error("Coffre d'origine introuvable ou archivé.")
            if (vault.currency != currency) {
                return ValidationResult.error("Le coffre « ${vault.name} » est en ${vault.currency.code}.")
            }
            val vaultBal = PlozaLedgerEngine.computeVaultBalance(vault.id, curState.entries)
            if (amountMinor > vaultBal) {
                return ValidationResult.error("Solde insuffisant dans le coffre « ${vault.name} ».")
            }
        } else {
            val summary = if (currency == Currency.USD) curState.usdSummary else curState.fcSummary
            if (amountMinor > summary.freeBalanceMinor && summary.vaultBalances.any { !it.vault.isArchived && it.balanceMinor > 0L }) {
                return ValidationResult.needArbitrage(
                    "Solde libre ${currency.code} insuffisant : choisissez le ou les coffres à solliciter."
                )
            }
        }

        val resolvedWallet = if (originVaultId == null) (walletId ?: defaultWalletId(currency)) else null
        val cleanTags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.distinct()
        val now = clockMillis()

        mutateStoreSync(banner = "Dépense enregistrée.") { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.EXPENSE,
                currency = currency,
                amountMinor = amountMinor,
                signedFreeDeltaMinor = if (originVaultId == null) -amountMinor else 0L,
                signedVaultDeltaMinor = if (originVaultId != null) -amountMinor else 0L,
                vaultId = originVaultId,
                walletId = resolvedWallet,
                categoryOrSourceId = categoryId,
                categoryOrSourceName = categoryName,
                motif = categoryName,
                note = note?.takeIf { it.isNotBlank() },
                dateEpochDay = dateEpochDay,
                createdAtMillis = now,
                tags = cleanTags,
                receiptImagePath = receiptImagePath,
                voiceMemoPath = voiceMemoPath
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }

        // Vérifie l'état de l'enveloppe budgétaire après saisie (alerte douce P2)
        val statuses = if (currency == Currency.USD) _state.value.usdBudgetStatuses else _state.value.fcBudgetStatuses
        val matchingBudget = statuses.firstOrNull {
            it.budget.categoryId == categoryId || it.budget.categoryName.equals(categoryName, ignoreCase = true)
        }
        if (matchingBudget != null && matchingBudget.health != BudgetHealth.SAFE) {
            val alertMsg = if (matchingBudget.health == BudgetHealth.EXCEEDED) {
                "Dépense enregistrée · Budget « ${matchingBudget.budget.categoryName} » dépassé (${matchingBudget.percentUsed} %)."
            } else {
                "Dépense enregistrée · Budget « ${matchingBudget.budget.categoryName} » à ${matchingBudget.percentUsed} % (reste ${MoneyFormatter.format(matchingBudget.remainingMinor, currency)})."
            }
            _state.value = _state.value.copy(statusBannerMessage = alertMsg)
        }

        return ValidationResult.ok()
    }

    /**
     * F06 : Modification d'une dépense ou d'un revenu dans les 7 jours via écriture inverse + nouvelle écriture (RG09).
     */
    fun modifyRecentEntry(
        original: LedgerEntry,
        newAmountMinor: Long,
        newCurrency: Currency,
        newCategoryOrSourceId: String?,
        newCategoryOrSourceName: String,
        newMotif: String,
        newVaultId: String?,
        newNote: String?,
        newDateEpochDay: Long,
        newWalletId: String? = original.walletId,
        newTags: List<String> = original.tags,
        newReceiptImagePath: String? = original.receiptImagePath,
        newVoiceMemoPath: String? = original.voiceMemoPath
    ): ValidationResult {
        val today = todayEpochDay()
        if (!PlozaLedgerEngine.canModifyEntry(original, today)) {
            return ValidationResult.error("Modification limitée aux 7 derniers jours.")
        }
        val check = if (original.type == EntryType.EXPENSE) {
            PlozaLedgerEngine.validateExpense(newAmountMinor, newCategoryOrSourceName, newDateEpochDay, today)
        } else {
            PlozaLedgerEngine.validateIncome(newAmountMinor, newMotif, newCategoryOrSourceName, newDateEpochDay, today)
        }
        if (!check.isValid) return check

        if (newVaultId != null) {
            val v = _state.value.vaults.firstOrNull { it.id == newVaultId && !it.isArchived }
                ?: return ValidationResult.error("Coffre introuvable.")
            if (v.currency != newCurrency) {
                return ValidationResult.error("Coffre en ${v.currency.code}, opération en ${newCurrency.code}.")
            }
        }

        val resolvedWallet = if (newVaultId == null) {
            newWalletId?.takeIf { id -> _state.value.wallets.any { it.id == id && it.currency == newCurrency } }
                ?: defaultWalletId(newCurrency)
        } else null
        val cleanTags = newTags.map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.distinct()

        val now = clockMillis()
        val replacementId = UUID.randomUUID().toString()
        val reversal = PlozaLedgerEngine.buildReversalEntry(original, now, today)
        val replacement = if (original.type == EntryType.EXPENSE) {
            LedgerEntry(
                id = replacementId,
                type = EntryType.EXPENSE,
                currency = newCurrency,
                amountMinor = newAmountMinor,
                signedFreeDeltaMinor = if (newVaultId == null) -newAmountMinor else 0L,
                signedVaultDeltaMinor = if (newVaultId != null) -newAmountMinor else 0L,
                vaultId = newVaultId,
                walletId = resolvedWallet,
                categoryOrSourceId = newCategoryOrSourceId,
                categoryOrSourceName = newCategoryOrSourceName,
                motif = newCategoryOrSourceName,
                note = newNote?.takeIf { it.isNotBlank() },
                dateEpochDay = newDateEpochDay,
                createdAtMillis = now + 1L,
                tags = cleanTags,
                receiptImagePath = newReceiptImagePath,
                voiceMemoPath = newVoiceMemoPath
            )
        } else {
            LedgerEntry(
                id = replacementId,
                type = EntryType.INCOME,
                currency = newCurrency,
                amountMinor = newAmountMinor,
                signedFreeDeltaMinor = if (newVaultId == null) newAmountMinor else 0L,
                signedVaultDeltaMinor = if (newVaultId != null) newAmountMinor else 0L,
                vaultId = newVaultId,
                walletId = resolvedWallet,
                categoryOrSourceId = newCategoryOrSourceId,
                categoryOrSourceName = newCategoryOrSourceName,
                motif = newMotif.trim(),
                note = newNote?.takeIf { it.isNotBlank() },
                dateEpochDay = newDateEpochDay,
                createdAtMillis = now + 1L,
                tags = cleanTags,
                receiptImagePath = newReceiptImagePath,
                voiceMemoPath = newVoiceMemoPath
            )
        }

        mutateStoreSync(banner = "Saisie modifiée.") { snap ->
            val updatedOld = snap.entries.map {
                if (it.id == original.id) it.copy(isReversed = true, replacedByEntryId = replacementId) else it
            }
            snap.copy(entries = listOf(replacement, reversal) + updatedOld)
        }
        // Nettoyage sur disque si l'ancien mémo vocal ou reçu a été supprimé/remplacé et n'est plus référencé
        cleanupOrphanedMediaPath(original.voiceMemoPath, newVoiceMemoPath)
        cleanupOrphanedMediaPath(original.receiptImagePath, newReceiptImagePath)
        return ValidationResult.ok()
    }

    private fun cleanupOrphanedMediaPath(oldPath: String?, newPath: String?) {
        if (oldPath.isNullOrBlank() || oldPath == newPath) return
        val stillUsed = _state.value.entries.any {
            !it.isReversed && (it.voiceMemoPath == oldPath || it.receiptImagePath == oldPath)
        }
        if (!stillUsed) {
            scope.launch {
                runCatching { File(oldPath).takeIf { it.exists() }?.delete() }
            }
        }
    }

    /**
     * F06 : Saisie groupée (plusieurs dépenses validées en une transaction atomique).
     */
    fun addBatchExpenses(items: List<BatchExpenseDraft>): ValidationResult {
        if (items.isEmpty()) return ValidationResult.error("Aucune dépense dans le lot.")
        val today = todayEpochDay()
        val curState = _state.value

        val runningVaults = curState.vaults.associate {
            it.id to PlozaLedgerEngine.computeVaultBalance(it.id, curState.entries)
        }.toMutableMap()
        val runningFree = mutableMapOf(
            Currency.USD to curState.usdSummary.freeBalanceMinor,
            Currency.FC to curState.fcSummary.freeBalanceMinor
        )

        items.forEachIndexed { idx, draft ->
            val v = PlozaLedgerEngine.validateExpense(draft.amountMinor, draft.categoryName, draft.dateEpochDay, today)
            if (!v.isValid) return ValidationResult.error("Ligne ${idx + 1} : ${v.errorMessage}")
            if (draft.originVaultId != null) {
                val vault = curState.vaults.firstOrNull { it.id == draft.originVaultId && !it.isArchived }
                    ?: return ValidationResult.error("Ligne ${idx + 1} : coffre introuvable.")
                if (vault.currency != draft.currency) {
                    return ValidationResult.error("Ligne ${idx + 1} : devise du coffre incompatible.")
                }
                val avail = runningVaults[vault.id] ?: 0L
                if (draft.amountMinor > avail) {
                    return ValidationResult.error("Ligne ${idx + 1} : solde insuffisant dans « ${vault.name} ».")
                }
                runningVaults[vault.id] = avail - draft.amountMinor
            } else {
                val freeAvail = runningFree[draft.currency] ?: 0L
                val hasFundedVaults = curState.vaults.any {
                    it.currency == draft.currency && !it.isArchived && (runningVaults[it.id] ?: 0L) > 0L
                }
                if (draft.amountMinor > freeAvail && hasFundedVaults) {
                    return ValidationResult.needArbitrage(
                        "Solde libre ${draft.currency.code} dépassé sur le lot : arbitrage coffre(s) requis."
                    )
                }
                runningFree[draft.currency] = freeAvail - draft.amountMinor
            }
        }

        val now = clockMillis()
        mutateStoreSync(banner = "${items.size} dépense(s) enregistrée(s).") { snap ->
            val created = items.mapIndexed { idx, draft ->
                val resolvedWallet = if (draft.originVaultId == null) {
                    draft.walletId ?: defaultWalletId(draft.currency, snap.wallets)
                } else null
                LedgerEntry(
                    id = UUID.randomUUID().toString(),
                    type = EntryType.EXPENSE,
                    currency = draft.currency,
                    amountMinor = draft.amountMinor,
                    signedFreeDeltaMinor = if (draft.originVaultId == null) -draft.amountMinor else 0L,
                    signedVaultDeltaMinor = if (draft.originVaultId != null) -draft.amountMinor else 0L,
                    vaultId = draft.originVaultId,
                    walletId = resolvedWallet,
                    categoryOrSourceId = draft.categoryId,
                    categoryOrSourceName = draft.categoryName,
                    motif = draft.categoryName,
                    note = draft.note?.takeIf { it.isNotBlank() },
                    dateEpochDay = draft.dateEpochDay,
                    createdAtMillis = now + idx,
                    tags = draft.tags
                )
            }
            snap.copy(entries = created + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * F05 / RG03 / RG12 + V2 (Portefeuille de réception, Tags, Pièces jointes) : Revenu.
     */
    fun addIncome(
        amountMinor: Long,
        currency: Currency,
        motif: String,
        sourceId: String?,
        sourceName: String,
        destinationVaultId: String?,
        dateEpochDay: Long,
        walletId: String? = null,
        tags: List<String> = emptyList(),
        receiptImagePath: String? = null,
        voiceMemoPath: String? = null
    ): ValidationResult {
        val today = todayEpochDay()
        val validation = PlozaLedgerEngine.validateIncome(amountMinor, motif, sourceName, dateEpochDay, today)
        if (!validation.isValid) return validation

        var destVault: Vault? = null
        var prevVaultBal = 0L
        if (destinationVaultId != null) {
            destVault = _state.value.vaults.firstOrNull { it.id == destinationVaultId && !it.isArchived }
                ?: return ValidationResult.error("Coffre de destination introuvable.")
            if (destVault.currency != currency) {
                return ValidationResult.error("Le coffre « ${destVault.name} » est en ${destVault.currency.code}.")
            }
            prevVaultBal = PlozaLedgerEngine.computeVaultBalance(destVault.id, _state.value.entries)
        }

        val resolvedWallet = if (destinationVaultId == null) (walletId ?: defaultWalletId(currency)) else null
        val cleanTags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.distinct()

        mutateStoreSync(banner = "Revenu enregistré.") { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.INCOME,
                currency = currency,
                amountMinor = amountMinor,
                signedFreeDeltaMinor = if (destinationVaultId == null) amountMinor else 0L,
                signedVaultDeltaMinor = if (destinationVaultId != null) amountMinor else 0L,
                vaultId = destinationVaultId,
                walletId = resolvedWallet,
                categoryOrSourceId = sourceId,
                categoryOrSourceName = sourceName,
                motif = motif.trim(),
                dateEpochDay = dateEpochDay,
                createdAtMillis = clockMillis(),
                tags = cleanTags,
                receiptImagePath = receiptImagePath,
                voiceMemoPath = voiceMemoPath
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }
        if (destVault != null) maybeNotifyGoalReached(destVault, prevVaultBal)
        return ValidationResult.ok()
    }

    /**
     * F03 : Dépôt ou retrait direct du solde libre (motif obligatoire, portefeuille sélectionnable).
     */
    fun recordFreeBalanceAction(
        currency: Currency,
        amountMinor: Long,
        isDeposit: Boolean,
        motif: String,
        walletId: String? = null
    ): ValidationResult {
        val v = PlozaLedgerEngine.validateMotivatedAction(amountMinor, motif)
        if (!v.isValid) return v
        if (!isDeposit) {
            val summary = if (currency == Currency.USD) _state.value.usdSummary else _state.value.fcSummary
            if (amountMinor > summary.freeBalanceMinor) {
                return if (summary.vaultBalances.any { !it.vault.isArchived && it.balanceMinor > 0L }) {
                    ValidationResult.needArbitrage(
                        "Montant supérieur au solde libre : utilisez le retrait global avec désignation des coffres."
                    )
                } else {
                    ValidationResult.error("Solde libre insuffisant.")
                }
            }
        }
        val resolvedWallet = walletId ?: defaultWalletId(currency)
        mutateStoreSync(
            banner = if (isDeposit) "Dépôt solde libre enregistré." else "Retrait solde libre enregistré."
        ) { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = if (isDeposit) EntryType.FREE_DEPOSIT else EntryType.FREE_WITHDRAWAL,
                currency = currency,
                amountMinor = amountMinor,
                signedFreeDeltaMinor = if (isDeposit) amountMinor else -amountMinor,
                signedVaultDeltaMinor = 0L,
                walletId = resolvedWallet,
                motif = motif.trim(),
                dateEpochDay = todayEpochDay(),
                createdAtMillis = clockMillis()
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }
        return ValidationResult.ok()
    }

    /**
     * F04.1 / F04.2 + V3 : Création d'un coffre avec support du calendrier libre (jusqu'à 10 ans)
     * et des règles avancées (multi-occurrences/jour, jours de semaine, occurrences mensuelles ciblées).
     */
    fun createVault(
        name: String,
        currency: Currency,
        targetMinor: Long?,
        deadlineEpochDay: Long?,
        rhythm: DepositRhythm,
        iconKey: String = "savings",
        scheduleRule: ScheduleRule? = null,
        startEpochDay: Long = todayEpochDay()
    ): ValidationResult {
        if (name.isBlank()) return ValidationResult.error("Nom du coffre obligatoire.")
        if (targetMinor != null && targetMinor > MoneyFormatter.MAX_AMOUNT_MINOR) {
            return ValidationResult.error("Montant cible hors limite autorisée.")
        }
        val today = todayEpochDay()
        val effectiveStart = startEpochDay.coerceAtLeast(today)
        if (deadlineEpochDay != null && deadlineEpochDay < effectiveStart) {
            return ValidationResult.error("La date cible doit être postérieure à la date de début.")
        }
        val lang = _state.value.language
        val normRule = scheduleRule?.let { PlozaScheduleEngine.normalizeRule(it, effectiveStart) }
        val draftVault = Vault(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            currency = currency,
            targetMinor = targetMinor?.takeIf { it > 0L },
            deadlineEpochDay = deadlineEpochDay,
            rhythm = rhythm,
            iconKey = iconKey,
            isArchived = false,
            createdAtMillis = clockMillis(),
            scheduleRule = normRule
        )
        val (totalCount, milestones) = PlozaScheduleEngine.buildMilestonesForVault(draftVault, effectiveStart, lang)
        val vault = draftVault.copy(totalPlannedOccurrences = totalCount.takeIf { it > 0 })
        mutateStoreSync(banner = "Coffre « ${vault.name} » créé.") { snap ->
            snap.copy(
                vaults = listOf(vault) + snap.vaults,
                milestones = snap.milestones + milestones
            )
        }
        return ValidationResult.ok()
    }

    fun updateVault(
        vault: Vault,
        newName: String,
        newTargetMinor: Long?,
        newDeadlineEpochDay: Long?,
        newRhythm: DepositRhythm,
        newScheduleRule: ScheduleRule? = vault.scheduleRule
    ): ValidationResult {
        if (newName.isBlank()) return ValidationResult.error("Nom du coffre obligatoire.")
        if (newTargetMinor != null && newTargetMinor > MoneyFormatter.MAX_AMOUNT_MINOR) {
            return ValidationResult.error("Montant cible hors limite autorisée.")
        }
        val today = todayEpochDay()
        val lang = _state.value.language
        val normRule = newScheduleRule?.let { PlozaScheduleEngine.normalizeRule(it, today) }
        val baseUpdated = vault.copy(
            name = newName.trim(),
            targetMinor = newTargetMinor?.takeIf { it > 0L },
            deadlineEpochDay = newDeadlineEpochDay,
            rhythm = newRhythm,
            scheduleRule = normRule
        )

        mutateStoreSync(banner = "Coffre « ${baseUpdated.name} » mis à jour.") { snap ->
            val scheduleChanged =
                baseUpdated.rhythm != vault.rhythm ||
                    baseUpdated.scheduleRule != vault.scheduleRule ||
                    baseUpdated.deadlineEpochDay != vault.deadlineEpochDay ||
                    baseUpdated.targetMinor != vault.targetMinor

            if (!scheduleChanged) {
                snap.copy(vaults = snap.vaults.map { if (it.id == vault.id) baseUpdated else it })
            } else {
                val kept = snap.milestones.filter {
                    it.vaultId != vault.id || it.status != MilestoneStatus.UPCOMING
                }
                val keptForVault = kept.count { it.vaultId == vault.id }
                val currentBal = PlozaLedgerEngine.computeVaultBalance(vault.id, snap.entries)
                val remainingTarget = ((baseUpdated.targetMinor ?: 0L) - currentBal).coerceAtLeast(0L)
                val (genTotal, rawRegenerated) = if (remainingTarget > 0L && baseUpdated.deadlineEpochDay != null && baseUpdated.deadlineEpochDay >= today) {
                    PlozaScheduleEngine.buildMilestonesForVault(
                        vault = baseUpdated.copy(targetMinor = remainingTarget),
                        startEpochDay = today,
                        language = lang
                    )
                } else (0 to emptyList())

                val prefix = stringsFor(lang).rhythmLabel(baseUpdated.rhythm)
                val regenerated = rawRegenerated.mapIndexed { idx, ms ->
                    val seq = keptForVault + idx + 1
                    val label = if ((baseUpdated.scheduleRule?.occurrencesPerDay ?: 1) > 1) {
                        "Dépôt $seq (${ms.occurrenceInDay}/${baseUpdated.scheduleRule?.occurrencesPerDay})"
                    } else "$prefix $seq"
                    ms.copy(sequenceIndex = seq, label = label)
                }
                val finalVault = baseUpdated.copy(
                    totalPlannedOccurrences = (keptForVault + genTotal).takeIf { it > 0 }
                )
                snap.copy(
                    vaults = snap.vaults.map { if (it.id == vault.id) finalVault else it },
                    milestones = kept + regenerated
                )
            }
        }
        return ValidationResult.ok()
    }

    /**
     * F04.3 / RG07 / CA-05 : Cocher une échéance = déclarer le dépôt réel dans le coffre.
     */
    fun checkVaultMilestone(
        vault: Vault,
        milestone: VaultMilestone,
        actualAmountMinor: Long
    ): ValidationResult {
        if (actualAmountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        val prevBalance = PlozaLedgerEngine.computeVaultBalance(vault.id, _state.value.entries)
        val today = todayEpochDay()
        val now = clockMillis()
        val lang = _state.value.language

        mutateStoreSync(banner = "Dépôt « ${milestone.label} » validé.") { snap ->
            val updatedMilestones = snap.milestones.map { ms ->
                if (ms.id == milestone.id) {
                    ms.copy(
                        actualAmountMinor = actualAmountMinor,
                        checkedAtEpochDay = today,
                        status = MilestoneStatus.CHECKED
                    )
                } else ms
            }
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.VAULT_DEPOSIT,
                currency = vault.currency,
                amountMinor = actualAmountMinor,
                signedFreeDeltaMinor = 0L,
                signedVaultDeltaMinor = actualAmountMinor,
                vaultId = vault.id,
                linkedMilestoneId = milestone.id,
                motif = "Dépôt rythmé · ${milestone.label}",
                dateEpochDay = today,
                createdAtMillis = now
            )
            val nextEntries = listOf(entry) + snap.entries
            val vaultNewBal = PlozaLedgerEngine.computeVaultBalance(vault.id, nextEntries)
            val remainingTarget = ((vault.targetMinor ?: 0L) - vaultNewBal).coerceAtLeast(0L)
            val vaultMs = updatedMilestones.filter { it.vaultId == vault.id }
            val replenished = PlozaScheduleEngine.replenishMilestonesWindowIfNeeded(
                vault = vault,
                existingVaultMilestones = vaultMs,
                remainingTargetMinor = remainingTarget,
                language = lang
            )
            snap.copy(
                milestones = updatedMilestones + replenished,
                entries = nextEntries
            )
        }
        maybeNotifyGoalReached(vault, prevBalance)
        return ValidationResult.ok()
    }

    /**
     * F04.3 / RG05 : Dépôt hors rythme libre dans un coffre.
     */
    fun depositToVault(
        vault: Vault,
        amountMinor: Long,
        fromFreeBalance: Boolean,
        motif: String
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (fromFreeBalance) {
            val summary = if (vault.currency == Currency.USD) _state.value.usdSummary else _state.value.fcSummary
            if (amountMinor > summary.freeBalanceMinor) {
                return ValidationResult.error("Solde libre ${vault.currency.code} insuffisant pour ce transfert.")
            }
        }
        val prevBalance = PlozaLedgerEngine.computeVaultBalance(vault.id, _state.value.entries)
        val resolvedWallet = if (fromFreeBalance) defaultWalletId(vault.currency) else null
        mutateStoreSync(banner = "Dépôt ajouté à « ${vault.name} ».") { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.VAULT_DEPOSIT,
                currency = vault.currency,
                amountMinor = amountMinor,
                signedFreeDeltaMinor = if (fromFreeBalance) -amountMinor else 0L,
                signedVaultDeltaMinor = amountMinor,
                vaultId = vault.id,
                walletId = resolvedWallet,
                motif = motif.ifBlank {
                    if (fromFreeBalance) "Transfert Solde libre → ${vault.name}" else "Dépôt libre · ${vault.name}"
                },
                dateEpochDay = todayEpochDay(),
                createdAtMillis = clockMillis()
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }
        maybeNotifyGoalReached(vault, prevBalance)
        return ValidationResult.ok()
    }

    /**
     * RG05 : Transfert interne coffre ↔ coffre (même devise, solde général inchangé).
     */
    fun transferBetweenVaults(
        sourceVault: Vault,
        destinationVault: Vault,
        amountMinor: Long,
        motif: String
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (sourceVault.currency != destinationVault.currency) {
            return ValidationResult.error("Les deux coffres doivent être dans la même devise.")
        }
        if (sourceVault.id == destinationVault.id) {
            return ValidationResult.error("Sélectionnez un coffre de destination différent.")
        }
        val avail = PlozaLedgerEngine.computeVaultBalance(sourceVault.id, _state.value.entries)
        if (amountMinor > avail) {
            return ValidationResult.error("Solde insuffisant dans « ${sourceVault.name} ».")
        }
        val prevDestBal = PlozaLedgerEngine.computeVaultBalance(destinationVault.id, _state.value.entries)
        val (outEntry, inEntry) = PlozaLedgerEngine.buildVaultToVaultTransferEntries(
            sourceVault = sourceVault,
            destinationVault = destinationVault,
            amountMinor = amountMinor,
            motif = motif,
            todayEpochDay = todayEpochDay(),
            nowMillis = clockMillis()
        )
        mutateStoreSync(banner = "Transfert « ${sourceVault.name} → ${destinationVault.name} » enregistré.") { snap ->
            snap.copy(entries = listOf(inEntry, outEntry) + snap.entries)
        }
        maybeNotifyGoalReached(destinationVault, prevDestBal)
        return ValidationResult.ok()
    }

    /**
     * F04.5 / F04.7 / RG04 / RG05 / RG12 : Retrait d'un coffre vers le solde libre ou sortie définitive.
     */
    fun withdrawFromVault(
        vault: Vault,
        amountMinor: Long,
        toFreeBalance: Boolean,
        motif: String
    ): ValidationResult {
        val v = PlozaLedgerEngine.validateMotivatedAction(amountMinor, motif)
        if (!v.isValid) return v
        val current = PlozaLedgerEngine.computeVaultBalance(vault.id, _state.value.entries)
        if (amountMinor > current) {
            return ValidationResult.error("Montant supérieur au solde disponible du coffre.")
        }
        val resolvedWallet = if (toFreeBalance) defaultWalletId(vault.currency) else null
        mutateStoreSync(banner = "Retrait enregistré depuis « ${vault.name} ».") { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = if (toFreeBalance) EntryType.VAULT_WITHDRAWAL_TO_FREE else EntryType.VAULT_WITHDRAWAL_OUT,
                currency = vault.currency,
                amountMinor = amountMinor,
                signedFreeDeltaMinor = if (toFreeBalance) amountMinor else 0L,
                signedVaultDeltaMinor = -amountMinor,
                vaultId = vault.id,
                walletId = resolvedWallet,
                motif = motif.trim(),
                dateEpochDay = todayEpochDay(),
                createdAtMillis = clockMillis()
            )
            snap.copy(entries = listOf(entry) + snap.entries)
        }
        return ValidationResult.ok()
    }

    fun setVaultArchived(vault: Vault, archived: Boolean) {
        mutateStoreSync(
            banner = if (archived) "Coffre « ${vault.name} » archivé." else "Coffre « ${vault.name} » réactivé."
        ) { snap ->
            snap.copy(
                vaults = snap.vaults.map { if (it.id == vault.id) it.copy(isArchived = archived) else it }
            )
        }
    }

    /**
     * V3.1 CRUD — Suppression d'un coffre (avec transfert optionnel du solde restant vers le Solde libre).
     */
    fun deleteVault(vault: Vault, transferRemainingToFree: Boolean = false): ValidationResult {
        val currentBal = PlozaLedgerEngine.computeVaultBalance(vault.id, _state.value.entries)
        if (currentBal > 0L && !transferRemainingToFree) {
            return ValidationResult.error(
                "Ce coffre contient encore ${MoneyFormatter.format(currentBal, vault.currency)}. Transférez le solde vers le Solde libre pour le supprimer."
            )
        }
        val today = todayEpochDay()
        val now = clockMillis()
        val targetWalletId = defaultWalletId(vault.currency)

        mutateStoreSync(banner = "Coffre « ${vault.name} » supprimé.") { snap ->
            val transferEntry = if (currentBal > 0L) {
                LedgerEntry(
                    id = UUID.randomUUID().toString(),
                    type = EntryType.VAULT_WITHDRAWAL_TO_FREE,
                    currency = vault.currency,
                    amountMinor = currentBal,
                    signedFreeDeltaMinor = currentBal,
                    signedVaultDeltaMinor = -currentBal,
                    vaultId = vault.id,
                    walletId = targetWalletId,
                    motif = "Clôture coffre · ${vault.name}",
                    dateEpochDay = today,
                    createdAtMillis = now
                )
            } else null

            snap.copy(
                entries = if (transferEntry != null) listOf(transferEntry) + snap.entries else snap.entries,
                vaults = snap.vaults.filterNot { it.id == vault.id },
                milestones = snap.milestones.filterNot { it.vaultId == vault.id }
            )
        }
        return ValidationResult.ok()
    }

    private fun maybeNotifyGoalReached(vault: Vault, previousBalanceMinor: Long) {
        val ctx = appContext ?: return
        val target = vault.targetMinor ?: return
        if (target <= 0L) return
        val newBalance = PlozaLedgerEngine.computeVaultBalance(vault.id, _state.value.entries)
        val enabled = _state.value.notificationPrefs.firstOrNull {
            it.type == NotificationType.GOAL_REACHED
        }?.enabled ?: true
        if (enabled && previousBalanceMinor < target && newBalance >= target) {
            ReminderReceiver.notifyGoalReached(ctx, vault.name, _state.value.language)
        }
    }

    /**
     * F04.6 / F06 / RG06 / CA-04 : Exécute un retrait global OU une dépense arbitrée.
     */
    fun executeArbitratedWithdrawal(
        currency: Currency,
        requestedAmountMinor: Long,
        vaultAllocationsMinor: Map<String, Long>,
        motif: String,
        asExpenseCategoryId: String? = null,
        asExpenseCategoryName: String? = null,
        note: String? = null,
        plannedExpenseToConfirmId: String? = null
    ): ValidationResult {
        val summary = if (currency == Currency.USD) _state.value.usdSummary else _state.value.fcSummary
        val validation = PlozaLedgerEngine.validateArbitrage(
            requestedAmountMinor = requestedAmountMinor,
            currency = currency,
            balanceSummary = summary,
            vaultAllocationsMinor = vaultAllocationsMinor,
            motif = motif
        )
        if (!validation.isValid) return validation

        val (fromFree, _) = PlozaLedgerEngine.computeWithdrawalSplit(
            requestedAmountMinor,
            summary.freeBalanceMinor
        )
        val now = clockMillis()
        val today = todayEpochDay()
        val isExpense = !asExpenseCategoryName.isNullOrBlank()
        val resolvedWallet = defaultWalletId(currency)

        mutateStoreSync(
            banner = if (isExpense) "Dépense arbitrée enregistrée." else "Retrait global journalisé."
        ) { snap ->
            val created = mutableListOf<LedgerEntry>()
            if (fromFree > 0L) {
                created.add(
                    LedgerEntry(
                        id = UUID.randomUUID().toString(),
                        type = if (isExpense) EntryType.EXPENSE else EntryType.FREE_WITHDRAWAL,
                        currency = currency,
                        amountMinor = fromFree,
                        signedFreeDeltaMinor = -fromFree,
                        signedVaultDeltaMinor = 0L,
                        walletId = resolvedWallet,
                        categoryOrSourceId = asExpenseCategoryId,
                        categoryOrSourceName = asExpenseCategoryName,
                        motif = motif.trim(),
                        note = note ?: "Part Solde libre (arbitrage RG06)",
                        dateEpochDay = today,
                        createdAtMillis = now
                    )
                )
            }
            var offset = 1L
            vaultAllocationsMinor.filterValues { it > 0L }.forEach { (vaultId, alloc) ->
                created.add(
                    LedgerEntry(
                        id = UUID.randomUUID().toString(),
                        type = if (isExpense) EntryType.EXPENSE else EntryType.VAULT_WITHDRAWAL_OUT,
                        currency = currency,
                        amountMinor = alloc,
                        signedFreeDeltaMinor = 0L,
                        signedVaultDeltaMinor = -alloc,
                        vaultId = vaultId,
                        categoryOrSourceId = asExpenseCategoryId,
                        categoryOrSourceName = asExpenseCategoryName,
                        motif = motif.trim(),
                        note = note ?: "Complément coffre (arbitrage RG06)",
                        dateEpochDay = today,
                        createdAtMillis = now + offset
                    )
                )
                offset++
            }

            val updatedPlanned = if (plannedExpenseToConfirmId != null) {
                advanceOrConfirmPlannedList(snap.plannedExpenses, plannedExpenseToConfirmId, today, now)
            } else snap.plannedExpenses

            snap.copy(entries = created + snap.entries, plannedExpenses = updatedPlanned)
        }
        return ValidationResult.ok()
    }

    /**
     * RG09 : Annulation par écriture inverse journalisée (jamais de suppression pure).
     */
    fun reverseEntry(entry: LedgerEntry): ValidationResult {
        if (entry.isReversed || entry.type == EntryType.REVERSAL) {
            return ValidationResult.error("Cette écriture est déjà annulée.")
        }
        val today = todayEpochDay()
        val now = clockMillis()
        val reversal = PlozaLedgerEngine.buildReversalEntry(entry, now, today)

        mutateStoreSync(banner = "Écriture annulée.") { snap ->
            val updatedEntries = snap.entries.map {
                if (it.id == entry.id) it.copy(isReversed = true) else it
            }
            val updatedMilestones = if (entry.linkedMilestoneId != null) {
                snap.milestones.map { ms ->
                    if (ms.id == entry.linkedMilestoneId) {
                        val resetStatus = if (ms.dueEpochDay < today) MilestoneStatus.MISSED else MilestoneStatus.UPCOMING
                        ms.copy(actualAmountMinor = null, checkedAtEpochDay = null, status = resetStatus)
                    } else ms
                }
            } else snap.milestones

            snap.copy(
                entries = listOf(reversal) + updatedEntries,
                milestones = updatedMilestones
            )
        }
        return ValidationResult.ok()
    }

    /**
     * F07 / RG10 : Planification — zéro impact sur aucun solde avant confirmation.
     */
    fun addPlannedExpense(
        label: String,
        amountMinor: Long,
        currency: Currency,
        dueEpochDay: Long,
        categoryId: String?,
        categoryName: String,
        recurrence: Recurrence,
        linkedVaultId: String?,
        scheduleRule: ScheduleRule? = null
    ): ValidationResult {
        if (label.isBlank()) return ValidationResult.error("Libellé obligatoire.")
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (amountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) return ValidationResult.error("Montant hors limite autorisée.")
        if (linkedVaultId != null) {
            val v = _state.value.vaults.firstOrNull { it.id == linkedVaultId && !it.isArchived }
                ?: return ValidationResult.error("Coffre lié introuvable.")
            if (v.currency != currency) {
                return ValidationResult.error("Le coffre lié est dans une autre devise.")
            }
        }
        val anchorDom = if (recurrence == Recurrence.MONTHLY || scheduleRule?.anchorDayOfMonth != null) {
            scheduleRule?.anchorDayOfMonth ?: runCatching { LocalDate.ofEpochDay(dueEpochDay).dayOfMonth }.getOrNull()
        } else null
        val normRule = scheduleRule?.let { PlozaScheduleEngine.normalizeRule(it, dueEpochDay) }
        val item = PlannedExpense(
            id = UUID.randomUUID().toString(),
            label = label.trim(),
            amountMinor = amountMinor,
            currency = currency,
            dueEpochDay = dueEpochDay,
            categoryId = categoryId,
            categoryName = categoryName,
            recurrence = recurrence,
            linkedVaultId = linkedVaultId,
            status = PlannedStatus.PENDING,
            createdAtMillis = clockMillis(),
            scheduleRule = normRule,
            anchorDayOfMonth = anchorDom
        )
        mutateStoreSync(banner = "Dépense planifiée ajoutée.") { snap ->
            snap.copy(plannedExpenses = (snap.plannedExpenses + item).sortedBy { it.dueEpochDay })
        }
        return ValidationResult.ok()
    }

    /**
     * F07 / RG10 : Confirmer une dépense planifiée crée une dépense réelle datée du jour de confirmation.
     */
    fun confirmPlannedExpense(item: PlannedExpense): ValidationResult {
        val curState = _state.value
        if (item.linkedVaultId != null) {
            val vault = curState.vaults.firstOrNull { it.id == item.linkedVaultId && !it.isArchived }
                ?: return ValidationResult.error("Coffre lié introuvable ou archivé.")
            if (vault.currency != item.currency) {
                return ValidationResult.error("Coffre lié en ${vault.currency.code}.")
            }
            val bal = PlozaLedgerEngine.computeVaultBalance(vault.id, curState.entries)
            if (item.amountMinor > bal) {
                return ValidationResult.error("Solde insuffisant dans le coffre « ${vault.name} ».")
            }
        } else {
            val summary = if (item.currency == Currency.USD) curState.usdSummary else curState.fcSummary
            if (item.amountMinor > summary.freeBalanceMinor && summary.vaultBalances.any { !it.vault.isArchived && it.balanceMinor > 0L }) {
                return ValidationResult.needArbitrage(
                    "Solde libre ${item.currency.code} insuffisant pour confirmer « ${item.label} » : arbitrage coffre(s) requis."
                )
            }
        }

        val today = todayEpochDay()
        val now = clockMillis()
        val resolvedWallet = if (item.linkedVaultId == null) defaultWalletId(item.currency) else null
        mutateStoreSync(banner = "« ${item.label} » confirmée et comptabilisée.") { snap ->
            val expense = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.EXPENSE,
                currency = item.currency,
                amountMinor = item.amountMinor,
                signedFreeDeltaMinor = if (item.linkedVaultId == null) -item.amountMinor else 0L,
                signedVaultDeltaMinor = if (item.linkedVaultId != null) -item.amountMinor else 0L,
                vaultId = item.linkedVaultId,
                walletId = resolvedWallet,
                categoryOrSourceId = item.categoryId,
                categoryOrSourceName = item.categoryName,
                motif = item.label,
                note = "Planification confirmée",
                dateEpochDay = today,
                createdAtMillis = now
            )
            val nextPlanned = advanceOrConfirmPlannedList(snap.plannedExpenses, item.id, today, now)
            snap.copy(entries = listOf(expense) + snap.entries, plannedExpenses = nextPlanned)
        }
        return ValidationResult.ok()
    }

    private fun advanceOrConfirmPlannedList(
        list: List<PlannedExpense>,
        confirmedId: String,
        today: Long,
        now: Long
    ): List<PlannedExpense> {
        val target = list.firstOrNull { it.id == confirmedId } ?: return list
        val updated = list.map {
            if (it.id == confirmedId) it.copy(status = PlannedStatus.CONFIRMED, confirmedAtEpochDay = today) else it
        }.toMutableList()

        val baseEpoch = maxOf(today, target.dueEpochDay)
        val nextDue = PlozaScheduleEngine.nextPlannedOccurrenceAfter(
            referenceEpochDay = baseEpoch,
            recurrence = target.recurrence,
            scheduleRule = target.scheduleRule,
            anchorDayOfMonth = target.anchorDayOfMonth
        )
        if (nextDue != null) {
            updated.add(
                target.copy(
                    id = UUID.randomUUID().toString(),
                    dueEpochDay = nextDue,
                    status = PlannedStatus.PENDING,
                    confirmedAtEpochDay = null,
                    createdAtMillis = now + 1L
                )
            )
        }
        return updated.sortedBy { it.dueEpochDay }
    }

    fun postponePlannedExpense(item: PlannedExpense, days: Long = 1L) {
        mutateStoreSync(banner = "Échéance reportée de +$days j.") { snap ->
            snap.copy(
                plannedExpenses = snap.plannedExpenses.map {
                    if (it.id == item.id) it.copy(dueEpochDay = it.dueEpochDay + days) else it
                }.sortedBy { it.dueEpochDay }
            )
        }
    }

    /**
     * V3.1 CRUD — Suppression définitive d'une écriture sans impact solde (annulée, pointage zéro)
     * ou purge consolidée de l'historique ancien à solde strictement constant (portefeuilles + coffres).
     */
    fun deleteCleanedHistoryEntry(entry: LedgerEntry): ValidationResult {
        val removableDirectly = entry.type == EntryType.ZERO_SPEND_CHECKIN ||
            entry.isReversed ||
            entry.type == EntryType.REVERSAL
        if (!removableDirectly) {
            return ValidationResult.error("Annulez d'abord cette écriture avant de la supprimer définitivement.")
        }
        val mediaToClean = mutableListOf<String>()
        mutateStoreSync(banner = "Écriture supprimée du journal.") { snap ->
            val idsToDrop = mutableSetOf(entry.id)
            if (entry.type == EntryType.REVERSAL && entry.reversedEntryId != null) {
                idsToDrop.add(entry.reversedEntryId)
            } else if (entry.isReversed) {
                snap.entries.filter { it.reversedEntryId == entry.id }.forEach { idsToDrop.add(it.id) }
            }
            snap.entries.filter { it.id in idsToDrop }.forEach { e ->
                e.voiceMemoPath?.let(mediaToClean::add)
                e.receiptImagePath?.let(mediaToClean::add)
            }
            snap.copy(entries = snap.entries.filterNot { it.id in idsToDrop })
        }
        mediaToClean.forEach { cleanupOrphanedMediaPath(it, null) }
        return ValidationResult.ok()
    }

    fun purgeHistoryBefore(cutoffEpochDay: Long): ValidationResult {
        val snapNow = synchronized(snapshotLock) { memorySnapshot } ?: return ValidationResult.error("Journal vide.")
        val toPurge = snapNow.entries.filter { it.dateEpochDay < cutoffEpochDay }
        if (toPurge.isEmpty()) {
            return ValidationResult.error("Aucune écriture antérieure à cette période.")
        }

        val mediaToClean = mutableListOf<String>()
        val now = clockMillis()
        val carryDay = cutoffEpochDay - 1L

        mutateStoreSync(banner = "${toPurge.size} écriture(s) ancienne(s) nettoyée(s) · Soldes conservés.") { snap ->
            val oldEntries = snap.entries.filter { it.dateEpochDay < cutoffEpochDay }
            val keptEntries = snap.entries.filter { it.dateEpochDay >= cutoffEpochDay }

            oldEntries.forEach { e ->
                e.voiceMemoPath?.let(mediaToClean::add)
                e.receiptImagePath?.let(mediaToClean::add)
            }

            // Calcul exact des soldes de report par (devise, portefeuille) et par (devise, coffre)
            val walletCarry = mutableMapOf<Pair<Currency, String?>, Long>()
            val vaultCarry = mutableMapOf<Pair<Currency, String>, Long>()

            oldEntries.forEach { e ->
                if (e.signedFreeDeltaMinor != 0L) {
                    val key = e.currency to (e.walletId ?: defaultWalletId(e.currency, snap.wallets))
                    walletCarry[key] = (walletCarry[key] ?: 0L) + e.signedFreeDeltaMinor
                }
                if (e.signedVaultDeltaMinor != 0L && e.vaultId != null) {
                    val key = e.currency to e.vaultId
                    vaultCarry[key] = (vaultCarry[key] ?: 0L) + e.signedVaultDeltaMinor
                }
            }

            var offset = 0L
            val consolidated = mutableListOf<LedgerEntry>()
            walletCarry.forEach { (key, delta) ->
                if (delta != 0L) {
                    val (cur, wId) = key
                    consolidated.add(
                        LedgerEntry(
                            id = UUID.randomUUID().toString(),
                            type = EntryType.INITIAL_BALANCE,
                            currency = cur,
                            amountMinor = kotlin.math.abs(delta),
                            signedFreeDeltaMinor = delta,
                            signedVaultDeltaMinor = 0L,
                            walletId = wId,
                            motif = "Report consolidé",
                            dateEpochDay = carryDay,
                            createdAtMillis = now + (offset++)
                        )
                    )
                }
            }
            vaultCarry.forEach { (key, delta) ->
                if (delta != 0L) {
                    val (cur, vId) = key
                    consolidated.add(
                        LedgerEntry(
                            id = UUID.randomUUID().toString(),
                            type = EntryType.VAULT_DEPOSIT,
                            currency = cur,
                            amountMinor = kotlin.math.abs(delta),
                            signedFreeDeltaMinor = 0L,
                            signedVaultDeltaMinor = delta,
                            vaultId = vId,
                            motif = "Report consolidé · Coffre",
                            dateEpochDay = carryDay,
                            createdAtMillis = now + (offset++)
                        )
                    )
                }
            }

            snap.copy(entries = keptEntries + consolidated)
        }
        mediaToClean.forEach { cleanupOrphanedMediaPath(it, null) }
        return ValidationResult.ok()
    }

    fun cancelPlannedExpense(item: PlannedExpense) {
        mutateStoreSync(banner = "Planification annulée (conservée dans l'historique).") { snap ->
            snap.copy(
                plannedExpenses = snap.plannedExpenses.map {
                    if (it.id == item.id) it.copy(status = PlannedStatus.CANCELLED) else it
                }
            )
        }
    }

    fun deletePlannedExpense(item: PlannedExpense) {
        mutateStoreSync(banner = "Dépense planifiée « ${item.label} » supprimée.") { snap ->
            snap.copy(plannedExpenses = snap.plannedExpenses.filterNot { it.id == item.id })
        }
    }

    /**
     * F08 : Enregistre un contrôle Détective aligné (écart = 0).
     */
    fun recordAlignedReconciliation(currency: Currency) {
        val today = todayEpochDay()
        mutateStoreSync(banner = "Contrôle Détective ${currency.code} validé (écart 0).") { snap ->
            if (currency == Currency.USD) snap.copy(lastReconciliationEpochDayUsd = today)
            else snap.copy(lastReconciliationEpochDayFc = today)
        }
    }

    /**
     * F08 / RG11 / CA-06 : Résolution d'un écart Détective par ajustement motivé.
     */
    fun resolveDiscrepancyWithAdjustment(
        currency: Currency,
        theoreticalMinor: Long,
        declaredRealMinor: Long,
        motif: String
    ): ValidationResult {
        val diff = PlozaLedgerEngine.computeDiscrepancy(theoreticalMinor, declaredRealMinor)
        val v = PlozaLedgerEngine.validateReconciliationResolution(
            diff,
            ResolutionPath.MOTIVATED_ADJUSTMENT,
            motif
        )
        if (!v.isValid) return v

        val now = clockMillis()
        val today = todayEpochDay()
        val resolvedWallet = defaultWalletId(currency)
        mutateStoreSync(banner = "Ajustement Détective journalisé et visible dans les rapports.") { snap ->
            val entry = LedgerEntry(
                id = UUID.randomUUID().toString(),
                type = EntryType.RECONCILIATION_ADJUSTMENT,
                currency = currency,
                amountMinor = kotlin.math.abs(diff),
                signedFreeDeltaMinor = diff,
                signedVaultDeltaMinor = 0L,
                walletId = resolvedWallet,
                motif = motif.trim(),
                note = "Ajustement Détective",
                dateEpochDay = today,
                createdAtMillis = now
            )
            val record = ReconciliationRecord(
                id = UUID.randomUUID().toString(),
                currency = currency,
                theoreticalMinor = theoreticalMinor,
                declaredRealMinor = declaredRealMinor,
                discrepancyMinor = diff,
                resolutionPath = ResolutionPath.MOTIVATED_ADJUSTMENT,
                motif = motif.trim(),
                dateEpochDay = today,
                createdAtMillis = now
            )
            snap.copy(
                entries = listOf(entry) + snap.entries,
                reconciliations = listOf(record) + snap.reconciliations,
                lastReconciliationEpochDayUsd = if (currency == Currency.USD) today else snap.lastReconciliationEpochDayUsd,
                lastReconciliationEpochDayFc = if (currency == Currency.FC) today else snap.lastReconciliationEpochDayFc
            )
        }
        return ValidationResult.ok()
    }

    /**
     * F11 : CRUD & Masquage Catégories / Sources.
     */
    fun addCategoryOrSource(
        kind: ItemKind,
        name: String,
        iconKey: String = if (kind == ItemKind.EXPENSE_CATEGORY) "category" else "work"
    ): ValidationResult {
        if (name.isBlank()) return ValidationResult.error("Nom obligatoire.")
        val exists = _state.value.categoriesAndSources.any {
            it.kind == kind && it.name.equals(name.trim(), ignoreCase = true)
        }
        if (exists) return ValidationResult.error("Cet élément existe déjà.")

        val item = CategoryOrSource(
            id = UUID.randomUUID().toString(),
            kind = kind,
            name = name.trim(),
            iconKey = iconKey,
            isHidden = false,
            isCustom = true
        )
        mutateStoreSync(banner = "« ${item.name} » créé.") { snap ->
            snap.copy(categoriesAndSources = snap.categoriesAndSources + item)
        }
        return ValidationResult.ok()
    }

    fun toggleHideCategoryOrSource(item: CategoryOrSource) {
        mutateStoreSync { snap ->
            snap.copy(
                categoriesAndSources = snap.categoriesAndSources.map {
                    if (it.id == item.id) it.copy(isHidden = !it.isHidden) else it
                }
            )
        }
    }

    fun deleteUnusedCategoryOrSource(item: CategoryOrSource): ValidationResult {
        if (item.usageCount > 0) {
            return ValidationResult.error("Élément déjà utilisé : masquez-le plutôt afin de préserver l'historique.")
        }
        mutateStoreSync(banner = "« ${item.name} » supprimé.") { snap ->
            snap.copy(categoriesAndSources = snap.categoriesAndSources.filterNot { it.id == item.id })
        }
        return ValidationResult.ok()
    }

    /**
     * F12 : Export / Import manuel d'un vrai fichier chiffré (.plz) sur Dispatchers.IO.
     */
    suspend fun exportEncryptedBackupBytes(password: String): Result<ByteArray> =
        withContext(ioDispatcher) {
            runCatching {
                flushPendingWrites()
                val snap = store.load()
                val json = store.serializePlainJson(snap)
                val encrypted = security.encryptBackupBytes(json, password)
                val today = todayEpochDay()
                security.setLastBackupEpochDay(today)
                _state.value = _state.value.copy(
                    lastBackupEpochDay = today,
                    isBackupReminderDue = false
                )
                encrypted
            }
        }

    suspend fun importEncryptedBackupBytes(encryptedBytes: ByteArray, password: String): Result<Unit> =
        withContext(ioDispatcher) {
            runCatching {
                val plainJson = security.decryptBackupBytes(encryptedBytes, password)
                val restored = store.deserializePlainJson(plainJson)
                persistMutex.withLock {
                    store.replaceAll(restored)
                }
                synchronized(snapshotLock) {
                    memorySnapshot = restored
                    publishSnapshot(restored, banner = "Fichier de sauvegarde restauré avec succès.")
                }
                scheduleNotificationsIfContext()
            }
        }

    companion object {
        @Volatile
        private var instance: PlozaRepository? = null

        fun getInstance(context: Context): PlozaRepository =
            instance ?: synchronized(this) {
                val appCtx = context.applicationContext
                instance ?: PlozaRepository(
                    appContext = appCtx,
                    store = EncryptedLocalStore(appCtx),
                    security = SecurityManager(appCtx)
                ).also { instance = it }
            }
    }
}
