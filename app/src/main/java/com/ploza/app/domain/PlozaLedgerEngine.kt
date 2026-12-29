package com.ploza.app.domain

import java.math.BigInteger
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Moteur métier pur Kotlin implémentant strictement RG01 à RG14, F02 à F09 + extensions V2
 * (Portefeuilles Cash/Mobile Money, Budgets & Enveloppes, Dettes, Calendrier, Export CSV).
 * Zéro dépendance Android : 100 % testable unitairement sur JVM.
 */
object PlozaLedgerEngine {

    const val RETROACTIVE_MAX_DAYS = 7L

    /**
     * Calcul exact d'un pourcentage entier arrondi au plus proche, sans flottant (Double/Float) ni risque d'overflow Long.
     */
    fun percentRounded(partMinor: Long, totalMinor: Long): Int {
        if (partMinor <= 0L || totalMinor <= 0L) return 0
        val num = BigInteger.valueOf(partMinor)
            .multiply(BigInteger.valueOf(100L))
            .add(BigInteger.valueOf(totalMinor / 2L))
        return num.divide(BigInteger.valueOf(totalMinor)).toInt().coerceAtLeast(0)
    }

    /**
     * RG01 : Calcul strictement mono-devise.
     * RG02 : Solde général = Solde libre + Σ coffres, et Solde libre = Σ portefeuilles de la devise.
     */
    fun computeBalance(
        currency: Currency,
        entries: List<LedgerEntry>,
        vaults: List<Vault>,
        wallets: List<WalletAccount> = emptyList()
    ): CurrencyBalanceSummary {
        val currencyEntries = entries.filter { it.currency == currency }
        val freeBalance = currencyEntries.sumOf { it.signedFreeDeltaMinor }

        val vaultTotals = mutableMapOf<String, Long>()
        for (entry in currencyEntries) {
            val vId = entry.vaultId ?: continue
            vaultTotals[vId] = (vaultTotals[vId] ?: 0L) + entry.signedVaultDeltaMinor
        }

        val visibleVaults = vaults.filter { v ->
            v.currency == currency && (!v.isArchived || (vaultTotals[v.id] ?: 0L) != 0L)
        }
        val vaultBalances = visibleVaults.map { vault ->
            VaultBalanceItem(vault = vault, balanceMinor = vaultTotals[vault.id] ?: 0L)
        }
        val reservedTotal = currencyEntries.sumOf { it.signedVaultDeltaMinor }
        val generalTotal = freeBalance + reservedTotal

        // V2 : Répartition du Solde libre par portefeuille (Espèces, Mobile Money, Banque...)
        val currencyWallets = wallets.filter { it.currency == currency }
        val walletBalances = if (currencyWallets.isEmpty()) {
            emptyList()
        } else {
            val fallbackWalletId = (currencyWallets.firstOrNull { it.isDefault && !it.isArchived }
                ?: currencyWallets.firstOrNull { !it.isArchived }
                ?: currencyWallets.first()).id
            val knownWalletIds = currencyWallets.map { it.id }.toSet()
            val walletTotals = mutableMapOf<String, Long>()
            for (entry in currencyEntries) {
                if (entry.signedFreeDeltaMinor == 0L) continue
                val targetId = entry.walletId?.takeIf { it in knownWalletIds } ?: fallbackWalletId
                walletTotals[targetId] = (walletTotals[targetId] ?: 0L) + entry.signedFreeDeltaMinor
            }
            currencyWallets
                .filter { w -> !w.isArchived || (walletTotals[w.id] ?: 0L) != 0L }
                .map { w -> WalletBalanceItem(wallet = w, balanceMinor = walletTotals[w.id] ?: 0L) }
        }

        return CurrencyBalanceSummary(
            currency = currency,
            generalBalanceMinor = generalTotal,
            freeBalanceMinor = freeBalance,
            reservedBalanceMinor = reservedTotal,
            vaultBalances = vaultBalances,
            walletBalances = walletBalances
        )
    }

    fun computeVaultBalance(vaultId: String, entries: List<LedgerEntry>): Long =
        entries.filter { it.vaultId == vaultId }.sumOf { it.signedVaultDeltaMinor }

    fun computeWalletBalance(
        walletId: String,
        currency: Currency,
        entries: List<LedgerEntry>,
        wallets: List<WalletAccount>
    ): Long = computeBalance(currency, entries, emptyList(), wallets)
        .walletBalances
        .firstOrNull { it.wallet.id == walletId }
        ?.balanceMinor ?: 0L

    fun buildCurrencyExchangeEntries(
        sourceWallet: WalletAccount,
        destinationWallet: WalletAccount,
        sourceAmountMinor: Long,
        destinationAmountMinor: Long,
        motif: String,
        todayEpochDay: Long,
        nowMillis: Long
    ): Pair<LedgerEntry, LedgerEntry> {
        require(sourceWallet.currency != destinationWallet.currency) {
            "Le change exige deux devises différentes (USD ↔ FC)."
        }
        require(sourceAmountMinor > 0L && destinationAmountMinor > 0L) {
            "Les montants sorti et reçu doivent être supérieurs à zéro."
        }
        val cleanMotif = motif.ifBlank {
            "Change ${MoneyFormatter.format(sourceAmountMinor, sourceWallet.currency)} → ${MoneyFormatter.format(destinationAmountMinor, destinationWallet.currency)}"
        }
        val outEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.CURRENCY_EXCHANGE,
            currency = sourceWallet.currency,
            amountMinor = sourceAmountMinor,
            signedFreeDeltaMinor = -sourceAmountMinor,
            signedVaultDeltaMinor = 0L,
            walletId = sourceWallet.id,
            transferPeerWalletId = destinationWallet.id,
            motif = cleanMotif,
            note = "Reçu : ${MoneyFormatter.format(destinationAmountMinor, destinationWallet.currency)} (${destinationWallet.name})",
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis
        )
        val inEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.CURRENCY_EXCHANGE,
            currency = destinationWallet.currency,
            amountMinor = destinationAmountMinor,
            signedFreeDeltaMinor = destinationAmountMinor,
            signedVaultDeltaMinor = 0L,
            walletId = destinationWallet.id,
            transferPeerWalletId = sourceWallet.id,
            motif = cleanMotif,
            note = "Sorti : ${MoneyFormatter.format(sourceAmountMinor, sourceWallet.currency)} (${sourceWallet.name})",
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis + 1L
        )
        return outEntry to inEntry
    }

    /**
     * V2 (P1) — Transfert interne entre deux portefeuilles de la même devise (ex. Mobile Money → Espèces).
     * Le Solde libre total et le Solde général restent strictement inchangés (0 fausse dépense / 0 faux revenu).
     */
    fun buildWalletToWalletTransferEntries(
        sourceWallet: WalletAccount,
        destinationWallet: WalletAccount,
        amountMinor: Long,
        motif: String,
        todayEpochDay: Long,
        nowMillis: Long
    ): Pair<LedgerEntry, LedgerEntry> {
        require(sourceWallet.currency == destinationWallet.currency) { "RG01 : Devises différentes interdites." }
        require(sourceWallet.id != destinationWallet.id) { "Les deux portefeuilles doivent être distincts." }
        require(amountMinor > 0L) { "Montant > 0 requis." }
        val cleanMotif = motif.ifBlank { "Transfert ${sourceWallet.name} → ${destinationWallet.name}" }
        val outEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.WALLET_TRANSFER,
            currency = sourceWallet.currency,
            amountMinor = amountMinor,
            signedFreeDeltaMinor = -amountMinor,
            signedVaultDeltaMinor = 0L,
            walletId = sourceWallet.id,
            transferPeerWalletId = destinationWallet.id,
            motif = cleanMotif,
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis
        )
        val inEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.WALLET_TRANSFER,
            currency = destinationWallet.currency,
            amountMinor = amountMinor,
            signedFreeDeltaMinor = amountMinor,
            signedVaultDeltaMinor = 0L,
            walletId = destinationWallet.id,
            transferPeerWalletId = sourceWallet.id,
            motif = cleanMotif,
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis + 1L
        )
        return outEntry to inEntry
    }

    /**
     * V2 (P2) — Calcul en temps réel de la consommation des enveloppes budgétaires par catégorie.
     */
    fun computeBudgetStatuses(
        currency: Currency,
        budgets: List<CategoryBudget>,
        entries: List<LedgerEntry>,
        todayEpochDay: Long
    ): List<CategoryBudgetStatus> {
        val todayDate = LocalDate.ofEpochDay(todayEpochDay)
        val weekStart = todayDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val weekEnd = weekStart + 6L
        val monthStart = todayDate.withDayOfMonth(1).toEpochDay()
        val monthEnd = YearMonth.from(todayDate).atEndOfMonth().toEpochDay()

        val activeExpenses = entries.filter {
            it.currency == currency &&
                !it.isReversed &&
                it.type == EntryType.EXPENSE
        }

        return budgets
            .filter { it.currency == currency && it.limitMinor > 0L }
            .map { b ->
                val (startDay, endDay) = when (b.cycle) {
                    BudgetCycle.WEEKLY -> weekStart to weekEnd
                    BudgetCycle.MONTHLY -> monthStart to monthEnd
                }
                val spent = activeExpenses
                    .filter { e ->
                        e.dateEpochDay in startDay..endDay &&
                            (e.categoryOrSourceId == b.categoryId ||
                                e.categoryOrSourceName.equals(b.categoryName, ignoreCase = true))
                    }
                    .sumOf { it.amountMinor }

                val remaining = b.limitMinor - spent
                val pct = percentRounded(spent, b.limitMinor)
                val daysLeft = (endDay - todayEpochDay + 1L).toInt().coerceAtLeast(1)
                val dailyAllowance = if (remaining > 0L) remaining / daysLeft else 0L
                val health = when {
                    spent > b.limitMinor -> BudgetHealth.EXCEEDED
                    pct >= 80 -> BudgetHealth.WARNING
                    else -> BudgetHealth.SAFE
                }
                CategoryBudgetStatus(
                    budget = b,
                    spentMinor = spent,
                    remainingMinor = remaining,
                    percentUsed = pct,
                    dailyAllowanceMinor = dailyAllowance,
                    daysRemainingInCycle = daysLeft,
                    health = health
                )
            }
            .sortedByDescending { it.percentUsed }
    }

    /**
     * V2 (P5) — Agrégation calendrier jour par jour sur un mois donné (mono-devise RG01).
     */
    fun computeMonthlyCalendar(
        currency: Currency,
        yearMonth: YearMonth,
        entries: List<LedgerEntry>
    ): Map<Long, DailyCashFlowPoint> {
        val start = yearMonth.atDay(1).toEpochDay()
        val end = yearMonth.atEndOfMonth().toEpochDay()
        val active = entries.filter {
            it.currency == currency &&
                !it.isReversed &&
                it.type != EntryType.REVERSAL &&
                it.dateEpochDay in start..end
        }
        return active.groupBy { it.dateEpochDay }.mapValues { (day, dayEntries) ->
            val inc = dayEntries.filter {
                it.type == EntryType.INCOME || it.type == EntryType.FREE_DEPOSIT || it.type == EntryType.INITIAL_BALANCE
            }.sumOf { it.amountMinor }
            val exp = dayEntries.filter {
                it.type == EntryType.EXPENSE || it.type == EntryType.FREE_WITHDRAWAL || it.type == EntryType.VAULT_WITHDRAWAL_OUT
            }.sumOf { it.amountMinor }
            DailyCashFlowPoint(
                epochDay = day,
                incomeMinor = inc,
                expenseMinor = exp,
                entriesCount = dayEntries.size
            )
        }
    }

    /**
     * V2 (P5) — Export CSV universel UTF-8 avec BOM (\uFEFF) compatible Excel & Google Sheets.
     */
    fun exportEntriesToCsv(
        entries: List<LedgerEntry>,
        wallets: List<WalletAccount>,
        vaults: List<Vault>,
        categories: List<CategoryOrSource>,
        language: AppLanguage = AppLanguage.FR
    ): String {
        val strings = stringsFor(language)
        val walletMap = wallets.associateBy { it.id }
        val vaultMap = vaults.associateBy { it.id }
        val catMap = categories.associateBy { it.id }

        fun csvCell(raw: String?): String {
            val v = raw.orEmpty().replace("\"", "\"\"")
            return "\"$v\""
        }

        val sb = StringBuilder("\uFEFF")
        sb.appendLine("Date,Currency,Type,Amount,SignedFreeDelta,SignedVaultDelta,Wallet,Vault,CategoryOrSource,Motif,Note,Tags,Status")
        entries
            .sortedWith(compareByDescending<LedgerEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .forEach { e ->
                val dateIso = LocalDate.ofEpochDay(e.dateEpochDay).toString()
                val walletName = e.walletId?.let { walletMap[it] }?.let(strings::localizedWalletName).orEmpty()
                val vaultName = e.vaultId?.let { vaultMap[it]?.name }.orEmpty()
                val catName = e.categoryOrSourceId?.let { catMap[it] }?.let(strings::localizedCatalogName)
                    ?: e.categoryOrSourceName.orEmpty()
                val tagsJoined = e.tags.joinToString(" ") { "#$it" }
                val status = if (e.isReversed) "REVERSED" else "ACTIVE"
                sb.appendLine(
                    listOf(
                        csvCell(dateIso),
                        csvCell(e.currency.code),
                        csvCell(e.type.name),
                        csvCell(MoneyFormatter.formatDecimalPlain(e.amountMinor)),
                        csvCell(MoneyFormatter.formatDecimalPlain(e.signedFreeDeltaMinor)),
                        csvCell(MoneyFormatter.formatDecimalPlain(e.signedVaultDeltaMinor)),
                        csvCell(walletName),
                        csvCell(vaultName),
                        csvCell(catName),
                        csvCell(e.motif),
                        csvCell(e.note),
                        csvCell(tagsJoined),
                        csvCell(status)
                    ).joinToString(",")
                )
            }
        return sb.toString()
    }

    /**
     * F04.6 / RG06 / CA-04 : Un retrait ou une dépense > solde libre prélève d'abord tout le solde libre positif,
     * puis exige la désignation du complément sur un ou plusieurs coffres de la même devise.
     */
    fun computeWithdrawalSplit(amountMinor: Long, freeBalanceMinor: Long): Pair<Long, Long> {
        val safeFree = max(0L, freeBalanceMinor)
        if (amountMinor <= safeFree) return amountMinor to 0L
        return safeFree to (amountMinor - safeFree)
    }

    /**
     * RG06 / CA-04 / RG12 : Validation complète de l'arbitrage multi-coffres.
     */
    fun validateArbitrage(
        requestedAmountMinor: Long,
        currency: Currency,
        balanceSummary: CurrencyBalanceSummary,
        vaultAllocationsMinor: Map<String, Long>,
        motif: String
    ): ValidationResult {
        if (requestedAmountMinor <= 0L) {
            return ValidationResult.error("Montant supérieur à zéro requis.")
        }
        if (requestedAmountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) {
            return ValidationResult.error("Montant hors limite autorisée.")
        }
        if (motif.isBlank()) {
            return ValidationResult.error("Veuillez indiquer un motif.")
        }
        if (requestedAmountMinor > max(0L, balanceSummary.generalBalanceMinor)) {
            return ValidationResult.error(
                "Montant supérieur au solde général disponible (${MoneyFormatter.format(max(0L, balanceSummary.generalBalanceMinor), currency)})."
            )
        }
        val (_, requiredFromVaults) = computeWithdrawalSplit(
            requestedAmountMinor,
            balanceSummary.freeBalanceMinor
        )
        if (requiredFromVaults > 0L) {
            val activeVaultBalances = balanceSummary.vaultBalances
                .filter { !it.vault.isArchived }
                .associate { it.vault.id to max(0L, it.balanceMinor) }

            var allocatedSum = 0L
            for ((vaultId, alloc) in vaultAllocationsMinor) {
                if (alloc < 0L) return ValidationResult.error("Allocation négative impossible.")
                if (alloc == 0L) continue
                val available = activeVaultBalances[vaultId]
                    ?: return ValidationResult.error("Coffre invalide ou d'une autre devise.")
                if (alloc > available) {
                    return ValidationResult.error("Allocation supérieure au solde disponible du coffre.")
                }
                allocatedSum += alloc
            }
            if (allocatedSum != requiredFromVaults) {
                val missing = requiredFromVaults - allocatedSum
                val label = if (missing > 0L) {
                    "Reste à désigner depuis les coffres : ${MoneyFormatter.format(missing, currency)}."
                } else {
                    "Allocation excédentaire de ${MoneyFormatter.format(-missing, currency)}."
                }
                return ValidationResult.error(label)
            }
        }
        return ValidationResult.ok()
    }

    /**
     * RG05 : Construit les deux écritures atomiques d'un transfert interne coffre A → coffre B.
     * Le solde général reste strictement inchangé (-amount sur A, +amount sur B).
     */
    fun buildVaultToVaultTransferEntries(
        sourceVault: Vault,
        destinationVault: Vault,
        amountMinor: Long,
        motif: String,
        todayEpochDay: Long,
        nowMillis: Long
    ): Pair<LedgerEntry, LedgerEntry> {
        require(sourceVault.currency == destinationVault.currency) { "RG01 : Devises différentes interdites." }
        require(sourceVault.id != destinationVault.id) { "Les deux coffres doivent être distincts." }
        require(amountMinor > 0L) { "Montant > 0 requis." }
        val cleanMotif = motif.ifBlank { "Transfert ${sourceVault.name} → ${destinationVault.name}" }
        val outEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.VAULT_TRANSFER,
            currency = sourceVault.currency,
            amountMinor = amountMinor,
            signedFreeDeltaMinor = 0L,
            signedVaultDeltaMinor = -amountMinor,
            vaultId = sourceVault.id,
            transferPeerVaultId = destinationVault.id,
            motif = cleanMotif,
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis
        )
        val inEntry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            type = EntryType.VAULT_TRANSFER,
            currency = destinationVault.currency,
            amountMinor = amountMinor,
            signedFreeDeltaMinor = 0L,
            signedVaultDeltaMinor = amountMinor,
            vaultId = destinationVault.id,
            transferPeerVaultId = sourceVault.id,
            motif = cleanMotif,
            dateEpochDay = todayEpochDay,
            createdAtMillis = nowMillis + 1L
        )
        return outEntry to inEntry
    }

    /**
     * F04.2 / F04.3 + V3 : Génère les échéances manuelles à cocher via PlozaScheduleEngine
     * (sans plafond bloquant à 120 échéances et sans flottants).
     */
    fun generateInitialMilestones(
        vault: Vault,
        startEpochDay: Long,
        language: AppLanguage = AppLanguage.FR
    ): List<VaultMilestone> =
        PlozaScheduleEngine.buildMilestonesForVault(vault, startEpochDay, language).second

    fun previewRequiredRhythmMinor(
        targetMinor: Long?,
        deadlineEpochDay: Long?,
        startEpochDay: Long,
        rhythm: DepositRhythm,
        scheduleRule: ScheduleRule? = null
    ): Long? {
        if (targetMinor == null || targetMinor <= 0L || deadlineEpochDay == null) return null
        val periods = if (scheduleRule != null) {
            PlozaScheduleEngine.countTotalOccurrences(startEpochDay, deadlineEpochDay, scheduleRule).toLong()
        } else if (rhythm == DepositRhythm.MONTHLY) {
            PlozaScheduleEngine.countTotalOccurrences(
                startEpochDay,
                deadlineEpochDay,
                PlozaScheduleEngine.defaultRuleForRhythm(DepositRhythm.MONTHLY, startEpochDay)
            ).toLong()
        } else {
            val totalDays = max(1L, deadlineEpochDay - startEpochDay)
            max(1L, PlozaScheduleEngine.ceilDivPositive(totalDays, rhythm.stepDays))
        }
        return PlozaScheduleEngine.ceilDivPositive(targetMinor, periods.coerceAtLeast(1L))
    }

    /**
     * F04.2, F04.4, F04.7, F04.8, RG08 + V3 :
     * Progression %, débordement > 100 %, détection des échéances manquées,
     * recalcul exact sans flottant sur la totalité de l'horizon (jusqu'à 10 ans), et projection d'atteinte.
     */
    fun computeVaultProgress(
        vault: Vault,
        currentMinor: Long,
        milestones: List<VaultMilestone>,
        todayEpochDay: Long
    ): VaultProgressSummary {
        val vaultMilestones = milestones
            .filter { it.vaultId == vault.id }
            .sortedBy { it.sequenceIndex }

        val effectiveMilestones = vaultMilestones.map { ms ->
            if (ms.status == MilestoneStatus.UPCOMING && ms.dueEpochDay < todayEpochDay) {
                ms.copy(status = MilestoneStatus.MISSED)
            } else {
                ms
            }
        }
        val checked = effectiveMilestones.filter { it.status == MilestoneStatus.CHECKED }
        val missed = effectiveMilestones.filter { it.status == MilestoneStatus.MISSED }
        val upcomingMaterialized = effectiveMilestones.filter { it.status == MilestoneStatus.UPCOMING }

        val totalPlanned = max(effectiveMilestones.size, vault.totalPlannedOccurrences ?: effectiveMilestones.size)
        val unmaterializedFuture = max(0, totalPlanned - effectiveMilestones.size)
        val totalRemainingCount = upcomingMaterialized.size + unmaterializedFuture

        val target = vault.targetMinor
        val percentage = if (target != null && target > 0L) {
            percentRounded(currentMinor, target)
        } else {
            0
        }
        val isGoalReached = target != null && target > 0L && currentMinor >= target
        val overflowMinor = if (target != null && currentMinor > target) currentMinor - target else 0L

        val plannedPerRhythm = effectiveMilestones.firstOrNull()?.plannedAmountMinor
            ?: previewRequiredRhythmMinor(target, vault.deadlineEpochDay, todayEpochDay, vault.rhythm, vault.scheduleRule)
            ?: 0L

        val actualAvg = if (checked.isNotEmpty()) {
            checked.sumOf { it.actualAmountMinor ?: it.plannedAmountMinor } / checked.size.toLong()
        } else {
            0L
        }

        val remainingPeriods = max(1, totalRemainingCount).toLong()
        val remainingAmount = if (target != null) max(0L, target - currentMinor) else 0L
        val recalculated = if (remainingAmount > 0L && target != null) {
            if (missed.isNotEmpty() || totalRemainingCount > 0) {
                PlozaScheduleEngine.ceilDivPositive(remainingAmount, remainingPeriods)
            } else {
                remainingAmount
            }
        } else {
            0L
        }

        val stepDays = PlozaScheduleEngine.averageStepDays(vault.scheduleRule, vault.rhythm)
        val projectedDay = when {
            isGoalReached -> todayEpochDay
            target == null || target <= 0L -> null
            actualAvg > 0L -> {
                val periodsNeeded = PlozaScheduleEngine.ceilDivPositive(remainingAmount, actualAvg)
                todayEpochDay + periodsNeeded * stepDays
            }
            vault.deadlineEpochDay != null -> vault.deadlineEpochDay
            else -> null
        }

        return VaultProgressSummary(
            vault = vault,
            currentMinor = currentMinor,
            percentage = percentage,
            isGoalReached = isGoalReached,
            overflowMinor = overflowMinor,
            plannedPerRhythmMinor = plannedPerRhythm,
            actualAveragePerRhythmMinor = actualAvg,
            recalculatedPerRhythmMinor = recalculated,
            missedCount = missed.size,
            remainingCount = totalRemainingCount,
            checkedCount = checked.size,
            projectedCompletionEpochDay = projectedDay
        )
    }

    /**
     * RG09 : L'annulation crée une écriture inverse journalisée, jamais une suppression pure.
     */
    fun buildReversalEntry(
        original: LedgerEntry,
        nowMillis: Long,
        todayEpochDay: Long
    ): LedgerEntry = LedgerEntry(
        id = UUID.randomUUID().toString(),
        type = EntryType.REVERSAL,
        currency = original.currency,
        amountMinor = original.amountMinor,
        signedFreeDeltaMinor = -original.signedFreeDeltaMinor,
        signedVaultDeltaMinor = -original.signedVaultDeltaMinor,
        vaultId = original.vaultId,
        walletId = original.walletId,
        categoryOrSourceId = original.categoryOrSourceId,
        categoryOrSourceName = original.categoryOrSourceName,
        motif = "Annulation : ${original.motif ?: original.categoryOrSourceName ?: original.type.name}",
        note = "Écriture inverse (${original.id.take(8)})",
        dateEpochDay = todayEpochDay,
        createdAtMillis = nowMillis,
        reversedEntryId = original.id
    )

    /**
     * F06 : Une dépense ou un revenu est modifiable dans les 7 jours suivant sa date.
     */
    fun canModifyEntry(entry: LedgerEntry, todayEpochDay: Long): Boolean {
        if (entry.isReversed || entry.type == EntryType.REVERSAL) return false
        if (entry.type != EntryType.EXPENSE && entry.type != EntryType.INCOME) return false
        return (todayEpochDay - entry.dateEpochDay) in 0L..RETROACTIVE_MAX_DAYS
    }

    fun isRetroactiveDateValid(entryEpochDay: Long, todayEpochDay: Long): Boolean {
        val diff = todayEpochDay - entryEpochDay
        return diff in 0L..RETROACTIVE_MAX_DAYS
    }

    /**
     * RG12 / F05 : Revenu exige montant > 0 + motif + source + date <= 7 jours rétroactifs.
     */
    fun validateIncome(
        amountMinor: Long,
        motif: String,
        sourceName: String,
        dateEpochDay: Long,
        todayEpochDay: Long
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (amountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) return ValidationResult.error("Montant hors limite autorisée.")
        if (motif.isBlank()) return ValidationResult.error("Veuillez indiquer un motif pour ce revenu.")
        if (sourceName.isBlank()) return ValidationResult.error("Veuillez sélectionner une source de revenu.")
        if (!isRetroactiveDateValid(dateEpochDay, todayEpochDay)) {
            return ValidationResult.error("La date est limitée aux 7 derniers jours.")
        }
        return ValidationResult.ok()
    }

    /**
     * RG12 / F06 : Dépense exige montant > 0 + catégorie + date <= 7 jours rétroactifs.
     */
    fun validateExpense(
        amountMinor: Long,
        categoryName: String,
        dateEpochDay: Long,
        todayEpochDay: Long
    ): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (amountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) return ValidationResult.error("Montant hors limite autorisée.")
        if (categoryName.isBlank()) return ValidationResult.error("Veuillez choisir une catégorie de dépense.")
        if (!isRetroactiveDateValid(dateEpochDay, todayEpochDay)) {
            return ValidationResult.error("La date est limitée aux 7 derniers jours.")
        }
        return ValidationResult.ok()
    }

    fun validateMotivatedAction(amountMinor: Long, motif: String): ValidationResult {
        if (amountMinor <= 0L) return ValidationResult.error("Montant supérieur à zéro requis.")
        if (amountMinor > MoneyFormatter.MAX_AMOUNT_MINOR) return ValidationResult.error("Montant hors limite autorisée.")
        if (motif.isBlank()) return ValidationResult.error("Veuillez indiquer un motif.")
        return ValidationResult.ok()
    }

    /**
     * F08 / RG11 : Écart signé = réel − théorique.
     */
    fun computeDiscrepancy(theoreticalMinor: Long, declaredRealMinor: Long): Long =
        declaredRealMinor - theoreticalMinor

    fun validateReconciliationResolution(
        discrepancyMinor: Long,
        path: ResolutionPath,
        motif: String
    ): ValidationResult {
        if (discrepancyMinor == 0L) {
            return ValidationResult.error("Aucun écart à résoudre.")
        }
        if (path == ResolutionPath.MOTIVATED_ADJUSTMENT && motif.isBlank()) {
            return ValidationResult.error("Veuillez indiquer un motif pour cet ajustement.")
        }
        return ValidationResult.ok()
    }

    /**
     * F09 : Rapports complets (Hebdo, Mensuel, Annuel, Période libre, Calendrier, Coffres),
     * strictement séparés par devise (RG01).
     */
    fun generateReport(
        currency: Currency,
        period: ReportPeriod,
        entries: List<LedgerEntry>,
        vaults: List<Vault>,
        milestones: List<VaultMilestone>,
        reconciliations: List<ReconciliationRecord>,
        categoriesCatalog: List<CategoryOrSource> = emptyList(),
        todayEpochDay: Long,
        customStartEpochDay: Long? = null,
        customEndEpochDay: Long? = null,
        language: AppLanguage = AppLanguage.FR
    ): CurrencyReport {
        val endDay = if (period == ReportPeriod.CUSTOM && customEndEpochDay != null) {
            customEndEpochDay
        } else {
            todayEpochDay
        }
        val startDay = when (period) {
            ReportPeriod.WEEKLY -> todayEpochDay - 6L
            ReportPeriod.MONTHLY, ReportPeriod.CALENDAR -> LocalDate.ofEpochDay(todayEpochDay).withDayOfMonth(1).toEpochDay()
            ReportPeriod.ANNUAL -> todayEpochDay - 364L
            ReportPeriod.CUSTOM -> (customStartEpochDay ?: (todayEpochDay - 29L)).coerceAtMost(endDay)
            ReportPeriod.VAULTS -> Long.MIN_VALUE
        }

        val iconLookup = categoriesCatalog.associate { it.id to it.iconKey }
        val nameIconLookup = categoriesCatalog.associate { it.name.lowercase() to it.iconKey }
        val strings = stringsFor(language)

        val activeEntries = entries.filter {
            it.currency == currency &&
                !it.isReversed &&
                it.type != EntryType.REVERSAL &&
                it.dateEpochDay in startDay..endDay
        }

        val expenseEntries = activeEntries.filter {
            it.type == EntryType.EXPENSE ||
                it.type == EntryType.VAULT_WITHDRAWAL_OUT ||
                it.type == EntryType.FREE_WITHDRAWAL
        }
        val incomeEntries = activeEntries.filter {
            it.type == EntryType.INCOME || it.type == EntryType.FREE_DEPOSIT || it.type == EntryType.INITIAL_BALANCE
        }
        val savedEntries = activeEntries.filter {
            (it.type == EntryType.VAULT_DEPOSIT && it.signedVaultDeltaMinor > 0L) ||
                (it.type == EntryType.INCOME && it.signedVaultDeltaMinor > 0L)
        }

        val totalExpenses = expenseEntries.sumOf { it.amountMinor }
        val totalIncome = incomeEntries.sumOf { it.amountMinor }
        val totalSaved = savedEntries.sumOf { it.signedVaultDeltaMinor }
        val savingsRate = if (totalIncome > 0L) {
            percentRounded(totalSaved, totalIncome).coerceIn(0, 100)
        } else {
            0
        }

        val categoryGroups = expenseEntries
            .groupBy { it.categoryOrSourceId ?: "name:${it.categoryOrSourceName ?: "Autre"}" }
            .map { (_, list) ->
                val sample = list.first()
                val catalogItem = categoriesCatalog.firstOrNull { it.id == sample.categoryOrSourceId }
                val displayName = catalogItem?.let(strings::localizedCatalogName)
                    ?: sample.categoryOrSourceName
                    ?: sample.motif
                    ?: "Autre"
                val iconKey = sample.categoryOrSourceId?.let { iconLookup[it] }
                    ?: nameIconLookup[displayName.lowercase()]
                    ?: "category"
                val sum = list.sumOf { it.amountMinor }
                val pct = if (totalExpenses > 0L) {
                    percentRounded(sum, totalExpenses)
                } else 0
                CategoryBreakdown(
                    id = sample.categoryOrSourceId,
                    name = displayName,
                    iconKey = iconKey,
                    amountMinor = sum,
                    percent = pct
                )
            }
            .sortedByDescending { it.amountMinor }

        val sourceGroups = incomeEntries
            .groupBy { it.categoryOrSourceId ?: "name:${it.categoryOrSourceName ?: "Autre"}" }
            .map { (_, list) ->
                val sample = list.first()
                val catalogItem = categoriesCatalog.firstOrNull { it.id == sample.categoryOrSourceId }
                val displayName = catalogItem?.let(strings::localizedCatalogName)
                    ?: sample.categoryOrSourceName
                    ?: sample.motif
                    ?: "Autre"
                val iconKey = sample.categoryOrSourceId?.let { iconLookup[it] }
                    ?: nameIconLookup[displayName.lowercase()]
                    ?: "work"
                val sum = list.sumOf { it.amountMinor }
                val pct = if (totalIncome > 0L) {
                    percentRounded(sum, totalIncome)
                } else 0
                CategoryBreakdown(
                    id = sample.categoryOrSourceId,
                    name = displayName,
                    iconKey = iconKey,
                    amountMinor = sum,
                    percent = pct
                )
            }
            .sortedByDescending { it.amountMinor }

        val currencyVaults = vaults.filter { it.currency == currency && !it.isArchived }
        val vaultPeriodSavings = currencyVaults.map { v ->
            val savedInPeriod = savedEntries
                .filter { it.vaultId == v.id }
                .sumOf { it.signedVaultDeltaMinor }
            VaultPeriodSaving(
                vaultId = v.id,
                vaultName = v.name,
                savedInPeriodMinor = savedInPeriod,
                currentBalanceMinor = computeVaultBalance(v.id, entries)
            )
        }.sortedByDescending { it.savedInPeriodMinor }

        val locale = when (language) {
            AppLanguage.FR -> Locale.FRENCH
            AppLanguage.EN -> Locale.ENGLISH
            AppLanguage.SW -> Locale.forLanguageTag("sw")
        }
        val monthFormatter = DateTimeFormatter.ofPattern("MMM yy", locale)
        val endMonth = YearMonth.from(LocalDate.ofEpochDay(endDay))
        val monthsBack = when (period) {
            ReportPeriod.ANNUAL -> 5
            ReportPeriod.CUSTOM -> {
                val startMonth = YearMonth.from(LocalDate.ofEpochDay(startDay.coerceAtLeast(0L)))
                val diffMonths = (endMonth.year - startMonth.year) * 12 + (endMonth.monthValue - startMonth.monthValue)
                diffMonths.coerceIn(1, 11)
            }
            else -> 3
        }
        val allActiveCurrencyEntries = entries.filter {
            it.currency == currency && !it.isReversed && it.type != EntryType.REVERSAL
        }
        val monthlyTrends = (monthsBack downTo 0).map { offset ->
            val ym = endMonth.minusMonths(offset.toLong())
            val mStart = ym.atDay(1).toEpochDay()
            val mEnd = ym.atEndOfMonth().toEpochDay()
            val mEntries = allActiveCurrencyEntries.filter { it.dateEpochDay in mStart..mEnd }
            val mIncome = mEntries.filter {
                it.type == EntryType.INCOME || it.type == EntryType.FREE_DEPOSIT || it.type == EntryType.INITIAL_BALANCE
            }.sumOf { it.amountMinor }
            val mExpense = mEntries.filter {
                it.type == EntryType.EXPENSE || it.type == EntryType.VAULT_WITHDRAWAL_OUT || it.type == EntryType.FREE_WITHDRAWAL
            }.sumOf { it.amountMinor }
            val mSaved = mEntries.filter {
                (it.type == EntryType.VAULT_DEPOSIT || it.type == EntryType.INCOME) && it.signedVaultDeltaMinor > 0L
            }.sumOf { it.signedVaultDeltaMinor }
            MonthlyTrendPoint(
                yearMonthKey = ym.toString(),
                label = ym.atDay(1).format(monthFormatter),
                incomeMinor = mIncome,
                expenseMinor = mExpense,
                savedMinor = mSaved
            )
        }

        val periodReconciliations = reconciliations.filter {
            it.currency == currency &&
                it.dateEpochDay in startDay..endDay &&
                it.resolutionPath == ResolutionPath.MOTIVATED_ADJUSTMENT
        }
        val totalAdjustments = periodReconciliations.sumOf { it.discrepancyMinor }

        val vaultSummaries = currencyVaults.map { vault ->
            computeVaultProgress(
                vault = vault,
                currentMinor = computeVaultBalance(vault.id, entries),
                milestones = milestones,
                todayEpochDay = todayEpochDay
            )
        }

        val topCat = categoryGroups.firstOrNull()
        val missedVault = vaultSummaries.firstOrNull { it.missedCount > 0 }
        val recommendation = buildLocalizedRecommendation(
            language = language,
            currency = currency,
            missedVault = missedVault,
            topCat = topCat,
            totalExpenses = totalExpenses,
            totalIncome = totalIncome,
            savingsRate = savingsRate,
            adjustmentCount = periodReconciliations.size,
            strings = strings
        )

        return CurrencyReport(
            currency = currency,
            period = period,
            startEpochDay = startDay,
            endEpochDay = endDay,
            totalExpensesMinor = totalExpenses,
            totalIncomeMinor = totalIncome,
            totalSavedMinor = totalSaved,
            savingsRatePercent = savingsRate,
            totalAdjustmentsMinor = totalAdjustments,
            adjustmentCount = periodReconciliations.size,
            expenseCategories = categoryGroups,
            top3ExpenseCategories = categoryGroups.take(3),
            incomeSources = sourceGroups,
            vaultPeriodSavings = vaultPeriodSavings,
            monthlyTrends = monthlyTrends,
            reconciliationsInPeriod = periodReconciliations,
            vaultSummaries = vaultSummaries,
            singleRecommendation = recommendation,
            netCashFlowMinor = totalIncome - totalExpenses
        )
    }

    private fun buildLocalizedRecommendation(
        language: AppLanguage,
        currency: Currency,
        missedVault: VaultProgressSummary?,
        topCat: CategoryBreakdown?,
        totalExpenses: Long,
        totalIncome: Long,
        savingsRate: Int,
        adjustmentCount: Int,
        strings: PlozaStrings
    ): String = when (language) {
        AppLanguage.FR -> when {
            missedVault != null ->
                "Coffre « ${missedVault.vault.name} » : ${missedVault.missedCount} échéance(s) manquée(s). Rythme recalculé : ${MoneyFormatter.format(missedVault.recalculatedPerRhythmMinor, currency)} / ${strings.rhythmUnit(missedVault.vault.rhythm)}."
            topCat != null && totalExpenses > 0L && topCat.percent >= 35 ->
                "${topCat.name} représente ${topCat.percent} % des sorties ${currency.code}. Créer une enveloppe budget ou un coffre dédié aide à lisser ce poste."
            totalIncome > 0L && savingsRate < 15 ->
                "Taux d'épargne ${currency.code} : $savingsRate %. Un coffre à petit rythme hebdomadaire renforce la réserve."
            adjustmentCount > 0 ->
                "$adjustmentCount ajustement(s) Détective en ${currency.code}. Un pointage quotidien à 20h réduit les fuites non déclarées."
            else ->
                "Flux ${currency.code} réguliers sur la période. Maintenir le pointage du soir et le rythme des coffres."
        }
        AppLanguage.EN -> when {
            missedVault != null ->
                "Vault '${missedVault.vault.name}': ${missedVault.missedCount} missed milestone(s). Recalculated rhythm: ${MoneyFormatter.format(missedVault.recalculatedPerRhythmMinor, currency)} / ${strings.rhythmUnit(missedVault.vault.rhythm)}."
            topCat != null && totalExpenses > 0L && topCat.percent >= 35 ->
                "${topCat.name} accounts for ${topCat.percent}% of ${currency.code} spending. A category budget or dedicated vault can smooth this expense."
            totalIncome > 0L && savingsRate < 15 ->
                "${currency.code} savings rate: $savingsRate%. A small weekly vault milestone builds steady reserves."
            adjustmentCount > 0 ->
                "$adjustmentCount Detective adjustment(s) in ${currency.code}. Daily evening check-ins help prevent untracked leaks."
            else ->
                "${currency.code} flows remain balanced over this period. Keep up the daily check-in rhythm."
        }
        AppLanguage.SW -> when {
            missedVault != null ->
                "Hazina '${missedVault.vault.name}': awamu ${missedVault.missedCount} zimekosekana. Mdundo mpya: ${MoneyFormatter.format(missedVault.recalculatedPerRhythmMinor, currency)} / ${strings.rhythmUnit(missedVault.vault.rhythm)}."
            topCat != null && totalExpenses > 0L && topCat.percent >= 35 ->
                "${topCat.name} inachukua ${topCat.percent}% ya matumizi ya ${currency.code}. Bajeti au hazina maalum inaweza kusaidia kupanga gharama hii."
            totalIncome > 0L && savingsRate < 15 ->
                "Kiwango cha akiba ${currency.code}: $savingsRate%. Mdundo mdogo wa kila wiki kwenye hazina huimarisha akiba."
            adjustmentCount > 0 ->
                "Marekebisho $adjustmentCount ya Mpelelezi kwa ${currency.code}. Ukaguzi wa kila jioni hupunguza upotevu."
            else ->
                "Mtiririko wa ${currency.code} uko sawa katika kipindi hiki. Endelea na ukaguzi wa kila jioni."
        }
    }
}
