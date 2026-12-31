package com.ploza.app

import com.ploza.app.data.BackupCryptoCodec
import com.ploza.app.data.InMemoryVaultStore
import com.ploza.app.data.PlozaRepository
import com.ploza.app.data.SecurityPreferences
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.BatchExpenseDraft
import com.ploza.app.domain.BudgetCycle
import com.ploza.app.domain.BudgetHealth
import com.ploza.app.domain.Currency
import com.ploza.app.domain.DebtKind
import com.ploza.app.domain.DebtStatus
import com.ploza.app.domain.DepositRhythm
import com.ploza.app.domain.DurationUnit
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaScheduleEngine
import com.ploza.app.domain.Recurrence
import com.ploza.app.domain.ReportPeriod
import com.ploza.app.domain.ResolutionPath
import com.ploza.app.domain.ScheduleFrequency
import com.ploza.app.domain.ScheduleRule
import com.ploza.app.domain.ThemeMode
import com.ploza.app.domain.Vault
import com.ploza.app.domain.VaultMilestone
import com.ploza.app.domain.WalletKind
import com.ploza.app.domain.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlozaLedgerEngineTest {

    private class FakeSecurityPreferences : SecurityPreferences {
        private var onboarding = false
        private var savedPin: String? = null
        private var bio = false
        private var autoLock = 2
        private var lang = AppLanguage.FR
        private var theme = ThemeMode.SYSTEM
        private var rateEnabled = false
        private var rate = 2850.0
        private var adConsent = false
        private var recovery = "PLZ-TEST-2026"
        private var lastBackup: Long? = null

        override fun isOnboardingDone(): Boolean = onboarding
        override fun setOnboardingDone(done: Boolean) { onboarding = done }
        override fun hasPin(): Boolean = savedPin != null
        override fun savePin(pin: String): Boolean {
            if (pin.length !in 4..6 || !pin.all { it.isDigit() }) return false
            savedPin = pin
            return true
        }
        override fun verifyPin(pin: String): Boolean = savedPin != null && savedPin == pin
        override fun isBiometricEnabled(): Boolean = bio
        override fun setBiometricEnabled(enabled: Boolean) { bio = enabled }
        override fun getAutoLockMinutes(): Int = autoLock
        override fun setAutoLockMinutes(minutes: Int) { autoLock = minutes }
        override fun getLanguage(): AppLanguage = lang
        override fun setLanguage(lang: AppLanguage) { this.lang = lang }
        override fun getThemeMode(): ThemeMode = theme
        override fun setThemeMode(mode: ThemeMode) { theme = mode }
        override fun isIndicativeRateEnabled(): Boolean = rateEnabled
        override fun setIndicativeRateEnabled(enabled: Boolean) { rateEnabled = enabled }
        override fun getIndicativeRateFcPerUsd(): Double = rate
        override fun setIndicativeRateFcPerUsd(rate: Double) { this.rate = rate }
        override fun isAdConsentGranted(): Boolean = adConsent
        override fun setAdConsentGranted(granted: Boolean) { adConsent = granted }
        override fun getOrCreateRecoveryCode(): String = recovery
        override fun verifyRecoveryCode(code: String): Boolean = code.trim().equals(recovery, ignoreCase = true)
        override fun getLastBackupEpochDay(): Long? = lastBackup
        override fun setLastBackupEpochDay(epochDay: Long) { lastBackup = epochDay }
        override fun resetAllSecurity() { savedPin = null; onboarding = false }
        override fun encryptBackupBytes(plainJson: String, password: String): ByteArray =
            BackupCryptoCodec.encrypt(plainJson, password)
        override fun decryptBackupBytes(payloadBytes: ByteArray, password: String): String =
            BackupCryptoCodec.decrypt(payloadBytes, password)
    }

    @Test
    fun rg01_rg02_usdAndFcAreStrictlySeparated() {
        val carVault = Vault(
            id = "v_car",
            name = "Voiture",
            currency = Currency.USD,
            targetMinor = 100_000L,
            deadlineEpochDay = null,
            rhythm = DepositRhythm.MONTHLY,
            iconKey = "directions_car",
            isArchived = false,
            createdAtMillis = 1L
        )
        val rentVault = Vault(
            id = "v_rent",
            name = "Loyer",
            currency = Currency.FC,
            targetMinor = 20_000_000L,
            deadlineEpochDay = null,
            rhythm = DepositRhythm.MONTHLY,
            iconKey = "home",
            isArchived = false,
            createdAtMillis = 1L
        )
        val entries = listOf(
            LedgerEntry("e1", EntryType.INITIAL_BALANCE, Currency.USD, 10_000L, 10_000L, 0L, dateEpochDay = 100L, createdAtMillis = 1L),
            LedgerEntry("e2", EntryType.VAULT_DEPOSIT, Currency.USD, 50_000L, 0L, 50_000L, vaultId = "v_car", dateEpochDay = 100L, createdAtMillis = 2L),
            LedgerEntry("e3", EntryType.INITIAL_BALANCE, Currency.FC, 4_500_000L, 4_500_000L, 0L, dateEpochDay = 100L, createdAtMillis = 3L),
            LedgerEntry("e4", EntryType.VAULT_DEPOSIT, Currency.FC, 14_000_000L, 0L, 14_000_000L, vaultId = "v_rent", dateEpochDay = 100L, createdAtMillis = 4L)
        )

        val usd = PlozaLedgerEngine.computeBalance(Currency.USD, entries, listOf(carVault, rentVault))
        val fc = PlozaLedgerEngine.computeBalance(Currency.FC, entries, listOf(carVault, rentVault))

        assertEquals(60_000L, usd.generalBalanceMinor)
        assertEquals(10_000L, usd.freeBalanceMinor)
        assertEquals(50_000L, usd.reservedBalanceMinor)

        assertEquals(18_500_000L, fc.generalBalanceMinor)
        assertEquals(4_500_000L, fc.freeBalanceMinor)
        assertEquals(14_000_000L, fc.reservedBalanceMinor)
    }

    @Test
    fun rg05_internalTransferAndVaultToVaultKeepGeneralBalanceUnchanged() {
        val v1 = Vault("v1", "Cantine", Currency.USD, 30_000L, null, DepositRhythm.WEEKLY, "restaurant", false, 1L)
        val v2 = Vault("v2", "Urgence", Currency.USD, 50_000L, null, DepositRhythm.WEEKLY, "shield", false, 2L)
        val (outEntry, inEntry) = PlozaLedgerEngine.buildVaultToVaultTransferEntries(
            sourceVault = v1,
            destinationVault = v2,
            amountMinor = 8_000L,
            motif = "Réallocation",
            todayEpochDay = 10L,
            nowMillis = 100L
        )
        val entries = listOf(
            LedgerEntry("e1", EntryType.INCOME, Currency.USD, 50_000L, 50_000L, 0L, motif = "Salaire", categoryOrSourceName = "Travail", dateEpochDay = 10L, createdAtMillis = 1L),
            LedgerEntry("e2", EntryType.VAULT_DEPOSIT, Currency.USD, 20_000L, -20_000L, 20_000L, vaultId = "v1", motif = "Transfert", dateEpochDay = 10L, createdAtMillis = 2L),
            outEntry,
            inEntry
        )
        val summary = PlozaLedgerEngine.computeBalance(Currency.USD, entries, listOf(v1, v2))
        assertEquals(50_000L, summary.generalBalanceMinor)
        assertEquals(30_000L, summary.freeBalanceMinor)
        assertEquals(20_000L, summary.reservedBalanceMinor)
        assertEquals(12_000L, PlozaLedgerEngine.computeVaultBalance("v1", entries))
        assertEquals(8_000L, PlozaLedgerEngine.computeVaultBalance("v2", entries))
    }

    @Test
    fun rg06_ca04_withdrawalArbitrageEnforced() {
        val car = Vault("v_car", "Voiture", Currency.USD, 200_000L, null, DepositRhythm.MONTHLY, "directions_car", false, 1L)
        val food = Vault("v_food", "Cantine", Currency.USD, 60_000L, null, DepositRhythm.MONTHLY, "restaurant", false, 1L)
        val entries = listOf(
            LedgerEntry("e1", EntryType.INITIAL_BALANCE, Currency.USD, 10_000L, 10_000L, 0L, dateEpochDay = 10L, createdAtMillis = 1L),
            LedgerEntry("e2", EntryType.VAULT_DEPOSIT, Currency.USD, 160_000L, 0L, 160_000L, vaultId = "v_car", dateEpochDay = 10L, createdAtMillis = 2L),
            LedgerEntry("e3", EntryType.VAULT_DEPOSIT, Currency.USD, 50_000L, 0L, 50_000L, vaultId = "v_food", dateEpochDay = 10L, createdAtMillis = 3L)
        )
        val summary = PlozaLedgerEngine.computeBalance(Currency.USD, entries, listOf(car, food))
        val (fromFree, fromVaults) = PlozaLedgerEngine.computeWithdrawalSplit(200_000L, summary.freeBalanceMinor)
        assertEquals(10_000L, fromFree)
        assertEquals(190_000L, fromVaults)

        val missingAlloc = PlozaLedgerEngine.validateArbitrage(200_000L, Currency.USD, summary, emptyMap(), "Urgence")
        assertFalse(missingAlloc.isValid)

        val validAlloc = PlozaLedgerEngine.validateArbitrage(
            200_000L,
            Currency.USD,
            summary,
            mapOf("v_car" to 150_000L, "v_food" to 40_000L),
            "Urgence familiale"
        )
        assertTrue(validAlloc.isValid)
    }

    @Test
    fun rg07_rg08_missedMilestoneRecalculatesRhythmAndHandlesOverflow() {
        val vault = Vault("v_phone", "Téléphone", Currency.FC, 4_000_000L, 104L, DepositRhythm.DAILY, "phone_android", false, 1L)
        val milestones = listOf(
            VaultMilestone("m1", "v_phone", 1, "Jour 1", 100L, 1_000_000L, null, null, MilestoneStatus.MISSED),
            VaultMilestone("m2", "v_phone", 2, "Jour 2", 102L, 1_000_000L, null, null, MilestoneStatus.UPCOMING),
            VaultMilestone("m3", "v_phone", 3, "Jour 3", 103L, 1_000_000L, null, null, MilestoneStatus.UPCOMING),
            VaultMilestone("m4", "v_phone", 4, "Jour 4", 104L, 1_000_000L, null, null, MilestoneStatus.UPCOMING)
        )
        val progress = PlozaLedgerEngine.computeVaultProgress(vault, 1_000_000L, milestones, todayEpochDay = 101L)
        assertEquals(1, progress.missedCount)
        assertEquals(3, progress.remainingCount)
        assertEquals(1_000_000L, progress.recalculatedPerRhythmMinor)

        val overflowProgress = PlozaLedgerEngine.computeVaultProgress(vault, 4_500_000L, milestones, todayEpochDay = 101L)
        assertTrue(overflowProgress.isGoalReached)
        assertEquals(500_000L, overflowProgress.overflowMinor)
        assertEquals(113, overflowProgress.percentage)
    }

    @Test
    fun rg09_reversalEntryCancelsDeltaExactly() {
        val original = LedgerEntry(
            id = "e_orig",
            type = EntryType.EXPENSE,
            currency = Currency.USD,
            amountMinor = 2_500L,
            signedFreeDeltaMinor = -2_500L,
            signedVaultDeltaMinor = 0L,
            categoryOrSourceName = "Nourriture",
            dateEpochDay = 100L,
            createdAtMillis = 1L
        )
        val reversal = PlozaLedgerEngine.buildReversalEntry(original, nowMillis = 2L, todayEpochDay = 100L)
        val summary = PlozaLedgerEngine.computeBalance(Currency.USD, listOf(original, reversal), emptyList())
        assertEquals(0L, summary.generalBalanceMinor)
        assertEquals(original.id, reversal.reversedEntryId)
    }

    @Test
    fun rg11_rg12_validationsAndDetectiveDiscrepancy() {
        val diff = PlozaLedgerEngine.computeDiscrepancy(theoreticalMinor = 18_500_000L, declaredRealMinor = 15_000_000L)
        assertEquals(-3_500_000L, diff)
        assertFalse(PlozaLedgerEngine.validateReconciliationResolution(diff, ResolutionPath.MOTIVATED_ADJUSTMENT, "").isValid)
        assertTrue(PlozaLedgerEngine.validateReconciliationResolution(diff, ResolutionPath.MOTIVATED_ADJUSTMENT, "Perte").isValid)

        assertFalse(PlozaLedgerEngine.validateIncome(1000L, "", "Travail", 100L, 100L).isValid)
        assertFalse(PlozaLedgerEngine.validateExpense(1000L, "Nourriture", 90L, 100L).isValid)
        assertTrue(PlozaLedgerEngine.validateExpense(1000L, "Nourriture", 93L, 100L).isValid)
    }

    @Test
    fun f09_f11_reportAndLocalizationSupportFrEnSw() {
        val entries = listOf(
            LedgerEntry("i1", EntryType.INCOME, Currency.FC, 20_000_000L, 20_000_000L, 0L, motif = "Vente", categoryOrSourceName = "Vente", dateEpochDay = 100L, createdAtMillis = 1L),
            LedgerEntry("e1", EntryType.EXPENSE, Currency.FC, 8_000_000L, -8_000_000L, 0L, categoryOrSourceName = "Nourriture", dateEpochDay = 100L, createdAtMillis = 2L)
        )
        AppLanguage.entries.forEach { lang ->
            val strings = stringsFor(lang)
            assertTrue(strings.freeBalance.isNotBlank())
            val report = PlozaLedgerEngine.generateReport(
                currency = Currency.FC,
                period = ReportPeriod.WEEKLY,
                entries = entries,
                vaults = emptyList(),
                milestones = emptyList(),
                reconciliations = emptyList(),
                todayEpochDay = 100L,
                language = lang
            )
            assertEquals(8_000_000L, report.totalExpensesMinor)
            assertEquals(20_000_000L, report.totalIncomeMinor)
            assertEquals(1, report.top3ExpenseCategories.size)
            assertTrue(report.singleRecommendation.isNotBlank())
        }
        assertEquals("185 000 FC", MoneyFormatter.format(18_500_000L, Currency.FC))
        assertEquals("12,50 USD", MoneyFormatter.format(1_250L, Currency.USD))
    }

    @Test
    fun f12_encryptedPlzCodecRoundtripAndWrongPasswordRejection() {
        val plain = """{"schemaVersion":2,"entries":[]}"""
        val encrypted = BackupCryptoCodec.encrypt(plain, "PlozaSecret2026")
        assertTrue(String(encrypted, Charsets.UTF_8).startsWith("PLZ2:"))

        val decrypted = BackupCryptoCodec.decrypt(encrypted, "PlozaSecret2026")
        assertEquals(plain, decrypted)

        val wrongPw = runCatching { BackupCryptoCodec.decrypt(encrypted, "WrongPass") }
        assertTrue(wrongPw.isFailure)
    }

    @Test
    fun repository_endToEndFlows_onboardingVaultsArbitrageEditAndBackup() = runBlocking {
        var currentDay = 20_000L
        var currentMillis = 1_000_000L
        val store = InMemoryVaultStore()
        val sec = FakeSecurityPreferences()
        val repo = PlozaRepository(
            appContext = null,
            store = store,
            security = sec,
            ioDispatcher = Dispatchers.Unconfined,
            clockEpochDay = { currentDay },
            clockMillis = { currentMillis++ }
        )
        repo.awaitInitialized()

        // F01 & F12 : PIN obligatoire au premier lancement
        assertFalse(repo.completeOnboarding("12", false, null, null, true).isValid)
        assertTrue(repo.completeOnboarding("2580", false, 10_000L, 50_000_00L, true).isValid)
        assertEquals(10_000L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(5_000_000L, repo.state.value.fcSummary.freeBalanceMinor)

        // F04 : Création coffre + case à cocher manuelle (CA-05)
        assertTrue(repo.createVault("Téléphone", Currency.USD, 40_000L, currentDay + 4L, DepositRhythm.DAILY, "phone_android").isValid)
        val phoneVault = repo.state.value.vaults.first { it.name == "Téléphone" }
        val firstMilestone = repo.state.value.milestones.first { it.vaultId == phoneVault.id && it.sequenceIndex == 1 }
        assertTrue(repo.checkVaultMilestone(phoneVault, firstMilestone, 10_000L).isValid)
        assertEquals(20_000L, repo.state.value.usdSummary.generalBalanceMinor)
        assertEquals(10_000L, repo.state.value.usdSummary.reservedBalanceMinor)

        // F06 & RG06 : Dépense supérieure au solde libre exige arbitrage
        val needArb = repo.addExpense(15_000L, Currency.USD, "cat_autre", "Autre", null, null, currentDay)
        assertFalse(needArb.isValid)
        assertTrue(needArb.requiresArbitrage)

        val arbOk = repo.executeArbitratedWithdrawal(
            currency = Currency.USD,
            requestedAmountMinor = 15_000L,
            vaultAllocationsMinor = mapOf(phoneVault.id to 5_000L),
            motif = "Réparation",
            asExpenseCategoryId = "cat_autre",
            asExpenseCategoryName = "Autre"
        )
        assertTrue(arbOk.isValid)
        assertEquals(0L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(5_000L, repo.state.value.usdSummary.reservedBalanceMinor)

        // F06 & RG09 : Modification d'une dépense récente (≤ 7 j) crée écriture inverse + nouvelle écriture
        assertTrue(repo.addExpense(1_000_000L, Currency.FC, "cat_nourriture", "Nourriture", null, "Midi", currentDay).isValid)
        val expToEdit = repo.state.value.entries.first { it.type == EntryType.EXPENSE && it.currency == Currency.FC }
        assertTrue(
            repo.modifyRecentEntry(
                original = expToEdit,
                newAmountMinor = 1_500_000L,
                newCurrency = Currency.FC,
                newCategoryOrSourceId = "cat_nourriture",
                newCategoryOrSourceName = "Nourriture",
                newMotif = "Nourriture",
                newVaultId = null,
                newNote = "Midi + eau",
                newDateEpochDay = currentDay
            ).isValid
        )
        assertEquals(3_500_000L, repo.state.value.fcSummary.freeBalanceMinor)
        assertTrue(repo.state.value.entries.any { it.type == EntryType.REVERSAL && it.reversedEntryId == expToEdit.id })

        // F11 : Catégorie utilisée ne peut pas être supprimée
        val usedCat = repo.state.value.categoriesAndSources.first { it.id == "cat_nourriture" }
        assertTrue(usedCat.usageCount > 0)
        assertFalse(repo.deleteUnusedCategoryOrSource(usedCat).isValid)

        // F06 : Lot de dépenses groupées
        val batchRes = repo.addBatchExpenses(
            listOf(
                BatchExpenseDraft(200_000L, Currency.FC, "cat_transport", "Transport", null, null, currentDay),
                BatchExpenseDraft(300_000L, Currency.FC, "cat_communication", "Communication", null, null, currentDay)
            )
        )
        assertTrue(batchRes.isValid)
        assertEquals(3_000_000L, repo.state.value.fcSummary.freeBalanceMinor)

        // F07 & RG10 : Planification sans impact avant confirmation + récurrence
        assertTrue(
            repo.addPlannedExpense(
                label = "Forfait data",
                amountMinor = 500_000L,
                currency = Currency.FC,
                dueEpochDay = currentDay,
                categoryId = "cat_communication",
                categoryName = "Communication",
                recurrence = Recurrence.WEEKLY,
                linkedVaultId = null
            ).isValid
        )
        assertEquals(3_000_000L, repo.state.value.fcSummary.freeBalanceMinor)
        val planned = repo.state.value.plannedExpenses.first()
        assertTrue(repo.confirmPlannedExpense(planned).isValid)
        assertEquals(2_500_000L, repo.state.value.fcSummary.freeBalanceMinor)
        // Une nouvelle échéance hebdomadaire a été générée à J+7
        assertNotNull(repo.state.value.plannedExpenses.firstOrNull { it.dueEpochDay == currentDay + 7L })

        // F12 : Export et restauration chiffrée .plz
        val exported = repo.exportEncryptedBackupBytes("BackupKey99").getOrThrow()
        assertTrue(repo.recordFreeBalanceAction(Currency.FC, 100_000L, true, "Test temporaire").isValid)
        assertEquals(2_600_000L, repo.state.value.fcSummary.freeBalanceMinor)

        repo.importEncryptedBackupBytes(exported, "BackupKey99").getOrThrow()
        assertEquals(2_500_000L, repo.state.value.fcSummary.freeBalanceMinor)
    }

    @Test
    fun v2_walletsTransferBudgetsCalculatorDebtsCalendarAndCsv() = runBlocking {
        // P3 : Calculatrice intégrée au pavé numérique
        assertEquals(450_000L, MoneyFormatter.parseToMinor("2500 + 2000"))
        assertEquals(550_000L, MoneyFormatter.parseToMinor("2 500 + 1 500 × 2"))
        assertEquals(175_050L, MoneyFormatter.parseToMinor("2000 − 249,50"))

        val fixedDate = LocalDate.of(2026, 12, 15)
        val currentDay = fixedDate.toEpochDay()
        var currentMillis = 5_000_000L
        val store = InMemoryVaultStore()
        val sec = FakeSecurityPreferences()
        val repo = PlozaRepository(
            appContext = null,
            store = store,
            security = sec,
            ioDispatcher = Dispatchers.Unconfined,
            clockEpochDay = { currentDay },
            clockMillis = { currentMillis++ }
        )
        repo.awaitInitialized()

        // P1 : Onboarding avec ventilation Espèces + Mobile Money (FC et USD séparés)
        assertTrue(
            repo.completeOnboarding(
                pin = "1234",
                biometricEnabled = false,
                initialUsdMinor = 5_000L,      // 50 USD Espèces
                initialFcMinor = 10_000_00L,   // 100 000 FC Espèces
                eveningReminderEnabled = true,
                initialUsdMomoMinor = 15_000L, // 150 USD Mobile Money
                initialFcMomoMinor = 20_000_00L // 200 000 FC Mobile Money
            ).isValid
        )
        assertEquals(30_000_00L, repo.state.value.fcSummary.freeBalanceMinor)
        assertEquals(20_000L, repo.state.value.usdSummary.freeBalanceMinor)

        val fcWallets = repo.state.value.fcSummary.walletBalances.associate { it.wallet.id to it.balanceMinor }
        assertEquals(10_000_00L, fcWallets["wallet_cash_fc"])
        assertEquals(20_000_00L, fcWallets["wallet_momo_fc"])

        // P1 : Transfert Mobile Money -> Espèces (ne modifie pas le Solde libre ni les dépenses)
        assertTrue(
            repo.transferBetweenWallets(
                sourceWalletId = "wallet_momo_fc",
                destinationWalletId = "wallet_cash_fc",
                amountMinor = 5_000_00L,
                motif = "Cash-out M-Pesa"
            ).isValid
        )
        assertEquals(30_000_00L, repo.state.value.fcSummary.freeBalanceMinor)
        val afterTransfer = repo.state.value.fcSummary.walletBalances.associate { it.wallet.id to it.balanceMinor }
        assertEquals(15_000_00L, afterTransfer["wallet_cash_fc"])
        assertEquals(15_000_00L, afterTransfer["wallet_momo_fc"])

        // Création d'un portefeuille personnalisé
        assertTrue(repo.createWallet("Airtel Money", Currency.FC, WalletKind.MOBILE_MONEY).isValid)

        // P2 : Enveloppe budgétaire mensuelle sur Nourriture (100 000 FC)
        assertTrue(
            repo.upsertCategoryBudget(
                categoryId = "cat_nourriture",
                categoryName = "Nourriture",
                iconKey = "restaurant",
                currency = Currency.FC,
                limitMinor = 10_000_00L,
                cycle = BudgetCycle.MONTHLY
            ).isValid
        )
        assertTrue(
            repo.addExpense(
                amountMinor = 8_500_00L,
                currency = Currency.FC,
                categoryId = "cat_nourriture",
                categoryName = "Nourriture",
                originVaultId = null,
                note = "Courses marché",
                dateEpochDay = currentDay,
                walletId = "wallet_cash_fc",
                tags = listOf("famille", "courses")
            ).isValid
        )
        val foodBudget = repo.state.value.fcBudgetStatuses.first { it.budget.categoryId == "cat_nourriture" }
        assertEquals(85, foodBudget.percentUsed)
        assertEquals(BudgetHealth.WARNING, foodBudget.health)
        assertEquals(1_500_00L, foodBudget.remainingMinor)

        // P3 : Raccourci 1-tap
        assertTrue(
            repo.addQuickTemplate(
                label = "Taxi matin",
                amountMinor = 250_00L,
                currency = Currency.FC,
                isIncome = false,
                categoryOrSourceId = "cat_transport",
                categoryOrSourceName = "Transport",
                iconKey = "directions_bus",
                walletId = "wallet_cash_fc"
            ).isValid
        )
        assertEquals(1, repo.state.value.quickTemplates.size)

        // P4 : Dettes & Prêts (je prête 40 USD depuis Mobile Money USD, puis on me rembourse 40 USD)
        assertTrue(
            repo.createDebt(
                personName = "Patrick",
                kind = DebtKind.LENT_BY_ME,
                currency = Currency.USD,
                principalMinor = 4_000L,
                motif = "Dépannage",
                dueEpochDay = currentDay + 7L,
                walletId = "wallet_momo_usd",
                impactBalanceNow = true
            ).isValid
        )
        assertEquals(16_000L, repo.state.value.usdSummary.freeBalanceMinor)
        val debt = repo.state.value.debts.first()
        assertEquals(DebtStatus.OPEN, debt.status)

        assertTrue(repo.recordDebtRepayment(debt.id, 4_000L, "wallet_momo_usd").isValid)
        assertEquals(20_000L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(DebtStatus.SETTLED, repo.state.value.debts.first().status)

        // P5 : Vue Calendrier mensuelle & Export CSV UTF-8 BOM
        val cal = PlozaLedgerEngine.computeMonthlyCalendar(
            currency = Currency.FC,
            yearMonth = YearMonth.from(fixedDate),
            entries = repo.state.value.entries
        )
        val daySummary = cal[currentDay]
        assertNotNull(daySummary)
        assertEquals(30_000_00L, daySummary!!.incomeMinor)
        assertEquals(8_500_00L, daySummary.expenseMinor)

        val csvBytes = repo.exportCsvBytes().getOrThrow()
        val csvText = String(csvBytes, Charsets.UTF_8)
        assertTrue(csvText.startsWith("\uFEFFDate,Currency,Type"))
        assertTrue(csvText.contains("#famille"))
    }

    @Test
    fun v3_flexibleSchedules_tenYearHorizon_multiPerDay_weekdays_leapYears_andSchemaV4() = runBlocking {
        // 1. Horizon libre 5 ans et 10 ans sans troncature à 120 échéances
        val start2027 = LocalDate.of(2027, 1, 1).toEpochDay()
        val fiveYearsEnd = PlozaScheduleEngine.computeDeadlineEpochDay(start2027, 5, DurationUnit.YEARS)
        val tenYearsEnd = PlozaScheduleEngine.computeDeadlineEpochDay(start2027, 10, DurationUnit.YEARS)
        assertEquals(LocalDate.of(2032, 1, 1).toEpochDay(), fiveYearsEnd)
        assertEquals(LocalDate.of(2037, 1, 1).toEpochDay(), tenYearsEnd)

        val dailyRule = ScheduleRule(frequency = ScheduleFrequency.DAILY, occurrencesPerDay = 1)
        val fiveYearDailyCount = PlozaScheduleEngine.countTotalOccurrences(start2027, fiveYearsEnd, dailyRule)
        // 2027..2031 inclut 2028 bissextile => 365*4 + 366 = 1826 jours exacts (> 120 !)
        assertEquals(1826, fiveYearDailyCount)

        // 2. Multi-occurrences par jour : 3 dépôts / jour pendant 10 jours = 30 occurrences exactes
        val threePerDayRule = ScheduleRule(frequency = ScheduleFrequency.DAILY, occurrencesPerDay = 3)
        val tenDaysEnd = PlozaScheduleEngine.computeDeadlineEpochDay(start2027, 10, DurationUnit.DAYS)
        val (total3x, slots3x) = PlozaScheduleEngine.generateOccurrenceSlots(start2027, tenDaysEnd, threePerDayRule)
        assertEquals(30, total3x)
        assertEquals(30, slots3x.size)
        assertEquals(listOf(1, 2, 3), slots3x.take(3).map { it.occurrenceInDay })

        // 3. Uniquement Lundis (1) et Mardis (2) sur 2 semaines
        val monTueRule = ScheduleRule(
            frequency = ScheduleFrequency.WEEKLY_DAYS,
            daysOfWeek = listOf(1, 2)
        )
        val twoWeeksEnd = PlozaScheduleEngine.computeDeadlineEpochDay(start2027, 2, DurationUnit.WEEKS)
        val monTueDays = PlozaScheduleEngine.generateEligibleEpochDays(start2027, twoWeeksEnd, monTueRule)
        assertEquals(4, monTueDays.size)
        assertTrue(monTueDays.all { LocalDate.ofEpochDay(it).dayOfWeek.value in setOf(1, 2) })

        // 4. Les 4 premiers samedis du mois (sur 3 mois = 12 occurrences, tous des samedis)
        val fourSaturdaysRule = ScheduleRule(
            frequency = ScheduleFrequency.MONTHLY_WEEKDAYS,
            daysOfWeek = listOf(6),
            monthlyWeekOrdinals = listOf(1, 2, 3, 4)
        )
        val threeMonthsEnd = LocalDate.of(2027, 3, 31).toEpochDay()
        val satDays = PlozaScheduleEngine.generateEligibleEpochDays(start2027, threeMonthsEnd, fourSaturdaysRule)
        assertEquals(12, satDays.size)
        assertTrue(satDays.all { LocalDate.ofEpochDay(it).dayOfWeek.value == 6 })

        // 5. Fins de mois (31) et années bissextiles (2028) sans dérive vers le 28
        val jan31NonLeap = LocalDate.of(2027, 1, 31).toEpochDay()
        val feb2027 = PlozaScheduleEngine.nextPlannedOccurrenceAfter(jan31NonLeap, Recurrence.MONTHLY, anchorDayOfMonth = 31)
        assertEquals(LocalDate.of(2027, 2, 28).toEpochDay(), feb2027)
        val mar2027 = PlozaScheduleEngine.nextPlannedOccurrenceAfter(feb2027!!, Recurrence.MONTHLY, anchorDayOfMonth = 31)
        assertEquals(LocalDate.of(2027, 3, 31).toEpochDay(), mar2027)
        val apr2027 = PlozaScheduleEngine.nextPlannedOccurrenceAfter(mar2027!!, Recurrence.MONTHLY, anchorDayOfMonth = 31)
        assertEquals(LocalDate.of(2027, 4, 30).toEpochDay(), apr2027)

        val jan31Leap = LocalDate.of(2028, 1, 31).toEpochDay()
        val feb2028 = PlozaScheduleEngine.nextPlannedOccurrenceAfter(jan31Leap, Recurrence.MONTHLY, anchorDayOfMonth = 31)
        assertEquals(LocalDate.of(2028, 2, 29).toEpochDay(), feb2028)

        // 6. Intégration Repository : Coffre 5 ans + Dépense planifiée le 31 + Grands montants FC sans flottant
        var currentDay = jan31NonLeap
        var nowMs = 9_000_000L
        val store = InMemoryVaultStore()
        val sec = FakeSecurityPreferences()
        val repo = PlozaRepository(
            appContext = null,
            store = store,
            security = sec,
            ioDispatcher = Dispatchers.Unconfined,
            clockEpochDay = { currentDay },
            clockMillis = { nowMs++ }
        )
        repo.awaitInitialized()

        // 500 000 000 FC (50_000_000_000L minor units) sans overflow et conversion indicative BigDecimal exacte
        val halfBillionFcMinor = 50_000_000_000L
        assertTrue(repo.declareStartingBalances(halfBillionFcMinor, null, null, null).isValid)
        assertEquals(halfBillionFcMinor, repo.state.value.fcSummary.freeBalanceMinor)
        assertEquals(17_543_860L, MoneyFormatter.convertIndicative(halfBillionFcMinor, 2850.0, Currency.FC))

        // Garde-fou contre les saisies impossibles (> 100 milliards d'unités)
        assertEquals(null, MoneyFormatter.parseToMinor("999999999999999"))

        // Coffre 5 ans quotidien : totalPlannedOccurrences == 1826, fenêtre glissante de 400 matérialisée
        val end5Y = PlozaScheduleEngine.computeDeadlineEpochDay(currentDay, 5, DurationUnit.YEARS)
        assertTrue(
            repo.createVault(
                name = "Terrain 5 ans",
                currency = Currency.FC,
                targetMinor = 1_826_000_00L, // Exactement 1 000 FC / jour sur 1826 jours
                deadlineEpochDay = end5Y,
                rhythm = DepositRhythm.DAILY,
                iconKey = "home",
                scheduleRule = dailyRule
            ).isValid
        )
        val landVault = repo.state.value.vaults.first { it.name == "Terrain 5 ans" }
        assertEquals(1826, landVault.totalPlannedOccurrences)
        val landMs = repo.state.value.milestones.filter { it.vaultId == landVault.id }
        assertEquals(PlozaScheduleEngine.MATERIALIZED_MILESTONES_WINDOW, landMs.size)
        assertEquals(1_000_00L, landMs.first().plannedAmountMinor)

        val progress5Y = PlozaLedgerEngine.computeVaultProgress(landVault, 0L, landMs, currentDay)
        assertEquals(1826, progress5Y.remainingCount)
        assertEquals(1_000_00L, progress5Y.recalculatedPerRhythmMinor)

        // Dépense planifiée mensuelle ancrée le 31 janvier -> confirmée le 28 février -> prochaine le 31 mars
        assertTrue(
            repo.addPlannedExpense(
                label = "Loyer mensuel fin de mois",
                amountMinor = 50_000_00L,
                currency = Currency.FC,
                dueEpochDay = jan31NonLeap,
                categoryId = "cat_logement",
                categoryName = "Logement",
                recurrence = Recurrence.MONTHLY,
                linkedVaultId = null
            ).isValid
        )
        currentDay = LocalDate.of(2027, 2, 28).toEpochDay()
        val janPlanned = repo.state.value.plannedExpenses.first()
        assertEquals(31, janPlanned.anchorDayOfMonth)
        assertTrue(repo.confirmPlannedExpense(janPlanned).isValid)
        val nextPending = repo.state.value.plannedExpenses.first { it.status == com.ploza.app.domain.PlannedStatus.PENDING }
        assertEquals(LocalDate.of(2027, 3, 31).toEpochDay(), nextPending.dueEpochDay)

        // 7. Migration transparente d'un snapshot JSON legacy V2 -> V4 avec déduplication d'IDs
        val legacyV2Json = """
            {
              "schemaVersion": 2,
              "entries": [
                {"id":"dup1","type":"INCOME","currency":"FC","amountMinor":10000,"signedFreeDeltaMinor":10000,"signedVaultDeltaMinor":0,"dateEpochDay":20000,"createdAtMillis":1},
                {"id":"dup1","type":"INCOME","currency":"FC","amountMinor":10000,"signedFreeDeltaMinor":10000,"signedVaultDeltaMinor":0,"dateEpochDay":20000,"createdAtMillis":1}
              ],
              "plannedExpenses": [
                {"id":"p31","label":"Abonnement","amountMinor":5000,"currency":"USD","dueEpochDay":$jan31NonLeap,"categoryName":"Communication","recurrence":"MONTHLY","status":"PENDING","createdAtMillis":2}
              ]
            }
        """.trimIndent()
        val migrated = store.deserializePlainJson(legacyV2Json)
        assertEquals(4, migrated.schemaVersion)
        assertEquals(1, migrated.entries.size)
        assertEquals(31, migrated.plannedExpenses.first().anchorDayOfMonth)
        assertTrue(migrated.wallets.isNotEmpty())
        assertEquals(9, migrated.notificationPrefs.size)

        // 8. Vérification qu'aucun code interne RGxx / Fxx ne pollue les messages d'erreur utilisateur
        val errCheck = PlozaLedgerEngine.validateIncome(1000L, "", "Travail", currentDay, currentDay)
        assertFalse(errCheck.isValid)
        assertFalse(errCheck.errorMessage!!.contains("RG"))
    }

    @Test
    fun v3_1_currencyExchange_fullCrud_historyPurgeAndPinRecovery() = runBlocking {
        var currentDay = LocalDate.of(2026, 6, 1).toEpochDay()
        var nowMs = 15_000_000L
        val store = InMemoryVaultStore()
        val sec = FakeSecurityPreferences()
        val repo = PlozaRepository(
            appContext = null,
            store = store,
            security = sec,
            ioDispatcher = Dispatchers.Unconfined,
            clockEpochDay = { currentDay },
            clockMillis = { nowMs++ }
        )
        repo.awaitInitialized()
        assertTrue(repo.completeOnboarding("1234", false, 20_000L, 10_000_00L, true).isValid)

        // 1. Change réel 100 USD -> 285 000 FC sans fausser les dépenses ni les revenus
        assertTrue(
            repo.exchangeCurrency(
                sourceWalletId = "wallet_cash_usd",
                destinationWalletId = "wallet_cash_fc",
                sourceAmountMinor = 10_000L,       // 100 USD
                destinationAmountMinor = 28_500_00L, // 285 000 FC
                motif = "Cambiste centre-ville"
            ).isValid
        )
        assertEquals(10_000L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(38_500_00L, repo.state.value.fcSummary.freeBalanceMinor)

        val usdReport = PlozaLedgerEngine.generateReport(
            currency = Currency.USD,
            period = ReportPeriod.MONTHLY,
            entries = repo.state.value.entries,
            vaults = repo.state.value.vaults,
            milestones = repo.state.value.milestones,
            reconciliations = emptyList(),
            todayEpochDay = currentDay
        )
        assertEquals(0L, usdReport.totalExpensesMinor)
        val fcReport = PlozaLedgerEngine.generateReport(
            currency = Currency.FC,
            period = ReportPeriod.MONTHLY,
            entries = repo.state.value.entries,
            vaults = repo.state.value.vaults,
            milestones = repo.state.value.milestones,
            reconciliations = emptyList(),
            todayEpochDay = currentDay
        )
        assertEquals(0L, fcReport.totalExpensesMinor)
        assertEquals(10_000_00L, fcReport.totalIncomeMinor) // Uniquement le solde initial, pas le change !

        // 2. CRUD Portefeuille : création + suppression (bloquée si solde != 0, autorisée si 0)
        assertTrue(repo.createWallet("Orange Money", Currency.FC, WalletKind.MOBILE_MONEY).isValid)
        val orange = repo.state.value.wallets.first { it.name == "Orange Money" }
        assertTrue(repo.deleteWallet(orange.id).isValid)
        assertTrue(repo.state.value.wallets.none { it.id == orange.id })

        // 3. CRUD Coffre : création + dépôt + suppression avec transfert automatique vers Solde libre
        assertTrue(repo.createVault("Vacances", Currency.USD, 10_000L, currentDay + 30L, DepositRhythm.WEEKLY).isValid)
        val vacVault = repo.state.value.vaults.first { it.name == "Vacances" }
        assertTrue(repo.depositToVault(vacVault, 4_000L, fromFreeBalance = true, motif = "Épargne").isValid)
        assertEquals(6_000L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(4_000L, repo.state.value.usdSummary.reservedBalanceMinor)

        assertFalse(repo.deleteVault(vacVault, transferRemainingToFree = false).isValid)
        assertTrue(repo.deleteVault(vacVault, transferRemainingToFree = true).isValid)
        assertTrue(repo.state.value.vaults.none { it.id == vacVault.id })
        assertEquals(10_000L, repo.state.value.usdSummary.freeBalanceMinor)
        assertEquals(0L, repo.state.value.usdSummary.reservedBalanceMinor)

        // 4. CRUD Planification & Dette
        assertTrue(repo.addPlannedExpense("Internet", 3_000_00L, Currency.FC, currentDay + 5L, "cat_communication", "Communication", Recurrence.MONTHLY, null).isValid)
        val planned = repo.state.value.plannedExpenses.first()
        repo.deletePlannedExpense(planned)
        assertTrue(repo.state.value.plannedExpenses.isEmpty())

        assertTrue(repo.createDebt("Marc", DebtKind.LENT_BY_ME, Currency.USD, 2_000L, "Avance", null, "wallet_cash_usd", false).isValid)
        val debt = repo.state.value.debts.first()
        repo.deleteDebt(debt.id)
        assertTrue(repo.state.value.debts.isEmpty())

        // 5. Purge consolidée d'historique ancien (> 30 j) à solde strictement constant
        assertTrue(repo.addExpense(5_000_00L, Currency.FC, "cat_nourriture", "Nourriture", null, "Ancien repas", currentDay).isValid)
        assertTrue(repo.addExpense(1_000_00L, Currency.FC, "cat_transport", "Transport", null, "Ancien bus", currentDay).isValid)
        val fcBeforePurge = repo.state.value.fcSummary.generalBalanceMinor
        val usdBeforePurge = repo.state.value.usdSummary.generalBalanceMinor

        currentDay += 120L // 4 mois plus tard
        assertTrue(repo.addExpense(2_500_00L, Currency.FC, "cat_nourriture", "Nourriture", null, "Repas récent", currentDay).isValid)
        val fcExpected = fcBeforePurge - 2_500_00L
        assertEquals(fcExpected, repo.state.value.fcSummary.generalBalanceMinor)

        assertTrue(repo.purgeHistoryBefore(currentDay - 30L).isValid)
        // Les soldes doivent rester rigoureusement identiques au centime près
        assertEquals(fcExpected, repo.state.value.fcSummary.generalBalanceMinor)
        assertEquals(usdBeforePurge, repo.state.value.usdSummary.generalBalanceMinor)
        assertTrue(repo.state.value.entries.any { it.motif == "Report consolidé" })

        // 6. Rappel sauvegarde 30j & récupération PIN via code de secours
        assertTrue(repo.exportEncryptedBackupBytes("SecretV3").isSuccess)
        assertFalse(repo.state.value.isBackupReminderDue)

        repo.lockAppIfPinSet()
        assertFalse(repo.state.value.isUnlocked)
        assertFalse(repo.resetPinWithRecoveryCode("WRONG-CODE", "9999").isValid)
        assertTrue(repo.resetPinWithRecoveryCode("PLZ-TEST-2026", "9999").isValid)
        assertTrue(repo.state.value.isUnlocked)
        assertTrue(repo.unlockWithPin("9999"))
    }

    @Test
    fun v3_2_selectiveScreenshotDefault_and_freeVaultDurationAndCalendar() = runBlocking {
        val today = LocalDate.of(2026, 12, 31).toEpochDay()
        var nowMs = 20_000_000L
        val store = InMemoryVaultStore()
        val sec = FakeSecurityPreferences()
        val repo = PlozaRepository(
            appContext = null,
            store = store,
            security = sec,
            ioDispatcher = Dispatchers.Unconfined,
            clockEpochDay = { today },
            clockMillis = { nowMs++ }
        )
        repo.awaitInitialized()

        // 1. Par défaut, la restriction globale de captures d'écran est désactivée (autorisée sur les écrans d'argent)
        assertFalse(repo.state.value.screenPrivacyEnabled)

        // 2. Durée libre de 5 mois et 7 mois avec date de début personnalisée
        val deadline5m = PlozaScheduleEngine.computeDeadlineEpochDay(today, 5, DurationUnit.MONTHS)
        assertEquals(LocalDate.of(2027, 5, 31).toEpochDay(), deadline5m)

        val deadline7m = PlozaScheduleEngine.computeDeadlineEpochDay(today, 7, DurationUnit.MONTHS)
        assertEquals(LocalDate.of(2027, 7, 31).toEpochDay(), deadline7m)

        val customStart = LocalDate.of(2027, 1, 10).toEpochDay()
        val customEnd = PlozaScheduleEngine.computeDeadlineEpochDay(customStart, 7, DurationUnit.MONTHS)
        assertEquals(LocalDate.of(2027, 8, 10).toEpochDay(), customEnd)

        val biWeeklyRule = ScheduleRule(
            frequency = ScheduleFrequency.WEEKLY_DAYS,
            interval = 2,
            occurrencesPerDay = 1,
            daysOfWeek = listOf(2, 5) // Mardi & Vendredi toutes les 2 semaines
        )
        assertTrue(
            repo.createVault(
                name = "Caisse 7 mois",
                currency = Currency.FC,
                targetMinor = 700_000_00L,
                deadlineEpochDay = customEnd,
                rhythm = DepositRhythm.WEEKLY,
                iconKey = "savings",
                scheduleRule = biWeeklyRule,
                startEpochDay = customStart
            ).isValid
        )
        val created = repo.state.value.vaults.first { it.name == "Caisse 7 mois" }
        val vaultMilestones = repo.state.value.milestones.filter { it.vaultId == created.id }
        assertTrue(vaultMilestones.isNotEmpty())
        assertTrue(vaultMilestones.all { it.dueEpochDay in customStart..customEnd })
        assertEquals(700_000_00L, vaultMilestones.sumOf { it.plannedAmountMinor })

        // 3. Date cible antérieure à la date de début -> refusée proprement
        assertFalse(
            repo.createVault(
                name = "Invalide",
                currency = Currency.USD,
                targetMinor = 10_000L,
                deadlineEpochDay = customStart - 1L,
                rhythm = DepositRhythm.MONTHLY,
                startEpochDay = customStart
            ).isValid
        )
    }
}
