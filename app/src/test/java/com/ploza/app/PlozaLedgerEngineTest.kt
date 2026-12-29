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
import com.ploza.app.domain.EntryType
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MilestoneStatus
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.Recurrence
import com.ploza.app.domain.ReportPeriod
import com.ploza.app.domain.ResolutionPath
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
}
