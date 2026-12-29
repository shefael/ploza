package com.ploza.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * RG01 / F02 : Deux devises suivies et affichées séparément, jamais additionnées.
 * FC = Franc Congolais (CDF), USD = Dollar Américain.
 */
enum class Currency(val code: String, val isoCode: String) {
    USD("USD", "USD"),
    FC("FC", "CDF");

    companion object {
        fun fromCode(code: String): Currency =
            entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) || it.isoCode.equals(code, ignoreCase = true)
            } ?: FC
    }
}

enum class AppLanguage(val code: String, val shortLabel: String, val displayName: String) {
    FR("fr", "FR", "Français"),
    EN("en", "EN", "English"),
    SW("sw", "SW", "Kiswahili");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FR
    }
}

enum class ThemeMode(val code: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromCode(code: String): ThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: LIGHT
    }
}

/**
 * V2 — Types de portefeuilles réels où réside l'argent disponible (Solde libre).
 */
enum class WalletKind {
    CASH,
    MOBILE_MONEY,
    BANK,
    OTHER;

    companion object {
        fun fromName(name: String): WalletKind =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CASH
    }
}

/**
 * V2 — Portefeuille réel mono-devise (Espèces, M-Pesa, Airtel Money, Orange Money, Banque).
 * La somme des soldes des portefeuilles d'une devise est toujours égale au Solde libre de cette devise (RG02).
 */
data class WalletAccount(
    val id: String,
    val name: String,
    val currency: Currency,
    val kind: WalletKind = WalletKind.CASH,
    val iconKey: String = "wallet",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = 1L
)

data class WalletBalanceItem(
    val wallet: WalletAccount,
    val balanceMinor: Long
)

/**
 * Types d'écritures journalisées (RG03, RG04, RG05, RG09, RG11 + V2 WALLET_TRANSFER).
 */
enum class EntryType {
    INITIAL_BALANCE,
    INCOME,
    EXPENSE,
    ZERO_SPEND_CHECKIN,
    FREE_DEPOSIT,
    FREE_WITHDRAWAL,
    WALLET_TRANSFER,
    CURRENCY_EXCHANGE,
    VAULT_DEPOSIT,
    VAULT_TRANSFER,
    VAULT_WITHDRAWAL_TO_FREE,
    VAULT_WITHDRAWAL_OUT,
    RECONCILIATION_ADJUSTMENT,
    REVERSAL
}

/**
 * Écriture comptable déclarative immuable (RG09 : jamais de suppression pure).
 * Tous les montants sont en unités mineures (Long, 100L = 1,00 unité).
 */
data class LedgerEntry(
    val id: String,
    val type: EntryType,
    val currency: Currency,
    val amountMinor: Long,
    val signedFreeDeltaMinor: Long,
    val signedVaultDeltaMinor: Long,
    val vaultId: String? = null,
    val linkedMilestoneId: String? = null,
    val transferPeerVaultId: String? = null,
    val categoryOrSourceId: String? = null,
    val categoryOrSourceName: String? = null,
    val motif: String? = null,
    val note: String? = null,
    val dateEpochDay: Long,
    val createdAtMillis: Long,
    val reversedEntryId: String? = null,
    val replacedByEntryId: String? = null,
    val isReversed: Boolean = false,
    // Extensions V2 rétrocompatibles :
    val walletId: String? = null,
    val transferPeerWalletId: String? = null,
    val tags: List<String> = emptyList(),
    val receiptImagePath: String? = null,
    val voiceMemoPath: String? = null,
    val linkedDebtId: String? = null
)

enum class DepositRhythm(val stepDays: Long) {
    DAILY(1L),
    WEEKLY(7L),
    MONTHLY(30L);

    companion object {
        fun fromName(name: String): DepositRhythm =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: WEEKLY
    }
}

enum class DurationUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS
}

enum class ScheduleFrequency {
    DAILY,
    WEEKLY_DAYS,
    MONTHLY_DATE,
    MONTHLY_WEEKDAYS
}

/**
 * V3 — Règle calendaire avancée sérialisable JSON (sans type java.time direct pour compatibilité R8/Gson).
 */
data class ScheduleRule(
    val frequency: ScheduleFrequency = ScheduleFrequency.WEEKLY_DAYS,
    val interval: Int = 1,
    val occurrencesPerDay: Int = 1,
    val daysOfWeek: List<Int> = emptyList(),
    val anchorDayOfMonth: Int? = null,
    val monthlyWeekOrdinals: List<Int> = emptyList()
)

data class Vault(
    val id: String,
    val name: String,
    val currency: Currency,
    val targetMinor: Long? = null,
    val deadlineEpochDay: Long? = null,
    val rhythm: DepositRhythm = DepositRhythm.WEEKLY,
    val iconKey: String = "savings",
    val isArchived: Boolean = false,
    val createdAtMillis: Long,
    val scheduleRule: ScheduleRule? = null,
    val totalPlannedOccurrences: Int? = null
)

enum class MilestoneStatus {
    UPCOMING,
    CHECKED,
    MISSED;

    companion object {
        fun fromName(name: String): MilestoneStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: UPCOMING
    }
}

data class VaultMilestone(
    val id: String,
    val vaultId: String,
    val sequenceIndex: Int,
    val label: String,
    val dueEpochDay: Long,
    val plannedAmountMinor: Long,
    val actualAmountMinor: Long? = null,
    val checkedAtEpochDay: Long? = null,
    val status: MilestoneStatus = MilestoneStatus.UPCOMING,
    val occurrenceInDay: Int = 1
)

enum class Recurrence {
    ONCE,
    WEEKLY,
    MONTHLY;

    companion object {
        fun fromName(name: String): Recurrence =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ONCE
    }
}

enum class PlannedStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    companion object {
        fun fromName(name: String): PlannedStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PENDING
    }
}

data class PlannedExpense(
    val id: String,
    val label: String,
    val amountMinor: Long,
    val currency: Currency,
    val dueEpochDay: Long,
    val categoryId: String? = null,
    val categoryName: String,
    val recurrence: Recurrence = Recurrence.ONCE,
    val linkedVaultId: String? = null,
    val status: PlannedStatus = PlannedStatus.PENDING,
    val confirmedAtEpochDay: Long? = null,
    val createdAtMillis: Long,
    val scheduleRule: ScheduleRule? = null,
    val anchorDayOfMonth: Int? = null
)

enum class ItemKind {
    EXPENSE_CATEGORY,
    INCOME_SOURCE;

    companion object {
        fun fromName(name: String): ItemKind =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: EXPENSE_CATEGORY
    }
}

data class CategoryOrSource(
    val id: String,
    val kind: ItemKind,
    val name: String,
    val iconKey: String = "category",
    val isHidden: Boolean = false,
    val isCustom: Boolean = false,
    val usageCount: Int = 0
)

/**
 * V2 (P2) — Enveloppes & Plafonds budgétaires par catégorie (Hebdomadaire ou Mensuel, mono-devise).
 */
enum class BudgetCycle {
    WEEKLY,
    MONTHLY;

    companion object {
        fun fromName(name: String): BudgetCycle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MONTHLY
    }
}

enum class BudgetHealth { SAFE, WARNING, EXCEEDED }

data class CategoryBudget(
    val id: String,
    val categoryId: String,
    val categoryName: String,
    val currency: Currency,
    val limitMinor: Long,
    val cycle: BudgetCycle = BudgetCycle.MONTHLY,
    val iconKey: String = "category",
    val createdAtMillis: Long = 1L
)

data class CategoryBudgetStatus(
    val budget: CategoryBudget,
    val spentMinor: Long,
    val remainingMinor: Long,
    val percentUsed: Int,
    val dailyAllowanceMinor: Long,
    val daysRemainingInCycle: Int,
    val health: BudgetHealth
)

/**
 * V2 (P3) — Raccourcis / Modèles de saisie rapide 1-tap.
 */
data class QuickTemplate(
    val id: String,
    val label: String,
    val amountMinor: Long,
    val currency: Currency,
    val isIncome: Boolean = false,
    val categoryOrSourceId: String? = null,
    val categoryOrSourceName: String,
    val iconKey: String = "bolt",
    val walletId: String? = null,
    val createdAtMillis: Long = 1L
)

/**
 * V2 (P4) — Suivi déclaratif des Dettes & Prêts (« On me doit » / « Je dois »).
 */
enum class DebtKind { LENT_BY_ME, BORROWED_BY_ME }
enum class DebtStatus { OPEN, SETTLED }

data class DebtRecord(
    val id: String,
    val personName: String,
    val kind: DebtKind,
    val currency: Currency,
    val principalMinor: Long,
    val settledMinor: Long = 0L,
    val motif: String,
    val dueEpochDay: Long? = null,
    val status: DebtStatus = DebtStatus.OPEN,
    val walletId: String? = null,
    val createdAtMillis: Long = 1L
) {
    val remainingMinor: Long get() = (principalMinor - settledMinor).coerceAtLeast(0L)
}

enum class ResolutionPath {
    FORGOTTEN_EXPENSE,
    FORGOTTEN_INCOME,
    MOTIVATED_ADJUSTMENT,
    ENTRY_CORRECTION;

    companion object {
        fun fromName(name: String): ResolutionPath =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MOTIVATED_ADJUSTMENT
    }
}

data class ReconciliationRecord(
    val id: String,
    val currency: Currency,
    val theoreticalMinor: Long,
    val declaredRealMinor: Long,
    val discrepancyMinor: Long,
    val resolutionPath: ResolutionPath,
    val motif: String,
    val dateEpochDay: Long,
    val createdAtMillis: Long
)

/**
 * F10 — Les 9 événements de notifications locales configurables.
 */
enum class NotificationType(
    val defaultEnabled: Boolean,
    val defaultHour: Int,
    val defaultMinute: Int,
    val isConfigurableTime: Boolean = true
) {
    EVENING_CHECKIN(true, 20, 0, true),
    PLANNING_DUE(true, 9, 0, true),
    VAULT_RHYTHM(true, 9, 0, true),
    VAULT_MISSED(true, 9, 0, true),
    VAULT_SOON_J7(true, 9, 0, true),
    GOAL_REACHED(true, 9, 0, false),
    WEEKLY_RECONCILIATION(true, 18, 0, true),
    RECONCILIATION_MISSED(true, 10, 0, true),
    WEEKLY_REPORT(true, 19, 0, true);

    companion object {
        fun fromName(name: String): NotificationType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: EVENING_CHECKIN
    }
}

data class NotificationPref(
    val type: NotificationType,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int
)

enum class ReportPeriod {
    WEEKLY,
    MONTHLY,
    ANNUAL,
    CUSTOM,
    CALENDAR,
    VAULTS
}

data class DailyCashFlowPoint(
    val epochDay: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val entriesCount: Int
)

data class VaultBalanceItem(
    val vault: Vault,
    val balanceMinor: Long
)

data class CurrencyBalanceSummary(
    val currency: Currency,
    val generalBalanceMinor: Long,
    val freeBalanceMinor: Long,
    val reservedBalanceMinor: Long,
    val vaultBalances: List<VaultBalanceItem>,
    val walletBalances: List<WalletBalanceItem> = emptyList()
)

data class VaultProgressSummary(
    val vault: Vault,
    val currentMinor: Long,
    val percentage: Int,
    val isGoalReached: Boolean,
    val overflowMinor: Long,
    val plannedPerRhythmMinor: Long,
    val actualAveragePerRhythmMinor: Long,
    val recalculatedPerRhythmMinor: Long,
    val missedCount: Int,
    val remainingCount: Int,
    val checkedCount: Int,
    val projectedCompletionEpochDay: Long?
)

data class CategoryBreakdown(
    val id: String?,
    val name: String,
    val iconKey: String,
    val amountMinor: Long,
    val percent: Int
)

data class VaultPeriodSaving(
    val vaultId: String,
    val vaultName: String,
    val savedInPeriodMinor: Long,
    val currentBalanceMinor: Long
)

data class MonthlyTrendPoint(
    val yearMonthKey: String,
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val savedMinor: Long
)

data class CurrencyReport(
    val currency: Currency,
    val period: ReportPeriod,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val totalExpensesMinor: Long,
    val totalIncomeMinor: Long,
    val totalSavedMinor: Long,
    val savingsRatePercent: Int,
    val totalAdjustmentsMinor: Long,
    val adjustmentCount: Int,
    val expenseCategories: List<CategoryBreakdown>,
    val top3ExpenseCategories: List<CategoryBreakdown>,
    val incomeSources: List<CategoryBreakdown>,
    val vaultPeriodSavings: List<VaultPeriodSaving>,
    val monthlyTrends: List<MonthlyTrendPoint>,
    val reconciliationsInPeriod: List<ReconciliationRecord>,
    val vaultSummaries: List<VaultProgressSummary>,
    val singleRecommendation: String,
    val netCashFlowMinor: Long = totalIncomeMinor - totalExpensesMinor
)

data class BatchExpenseDraft(
    val amountMinor: Long,
    val currency: Currency,
    val categoryId: String?,
    val categoryName: String,
    val originVaultId: String?,
    val note: String?,
    val dateEpochDay: Long,
    val walletId: String? = null,
    val tags: List<String> = emptyList()
)

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val requiresArbitrage: Boolean = false
) {
    companion object {
        fun ok(): ValidationResult = ValidationResult(true, null, false)
        fun error(message: String): ValidationResult = ValidationResult(false, message, false)
        fun needArbitrage(message: String): ValidationResult = ValidationResult(false, message, true)
    }
}

/**
 * Snapshot complet persisté localement et chiffré (AES-256-GCM).
 */
data class PlozaVaultSnapshot(
    val schemaVersion: Int = 4,
    val entries: List<LedgerEntry> = emptyList(),
    val vaults: List<Vault> = emptyList(),
    val milestones: List<VaultMilestone> = emptyList(),
    val plannedExpenses: List<PlannedExpense> = emptyList(),
    val categoriesAndSources: List<CategoryOrSource> = emptyList(),
    val reconciliations: List<ReconciliationRecord> = emptyList(),
    val notificationPrefs: List<NotificationPref> = emptyList(),
    val lastReconciliationEpochDayUsd: Long? = null,
    val lastReconciliationEpochDayFc: Long? = null,
    val wallets: List<WalletAccount> = emptyList(),
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val quickTemplates: List<QuickTemplate> = emptyList(),
    val debts: List<DebtRecord> = emptyList()
)

object DefaultCatalog {
    fun defaultWallets(): List<WalletAccount> = listOf(
        WalletAccount(
            id = "wallet_cash_fc",
            name = "Espèces",
            currency = Currency.FC,
            kind = WalletKind.CASH,
            iconKey = "wallet",
            isDefault = true
        ),
        WalletAccount(
            id = "wallet_momo_fc",
            name = "Mobile Money",
            currency = Currency.FC,
            kind = WalletKind.MOBILE_MONEY,
            iconKey = "smartphone",
            isDefault = false
        ),
        WalletAccount(
            id = "wallet_cash_usd",
            name = "Espèces",
            currency = Currency.USD,
            kind = WalletKind.CASH,
            iconKey = "wallet",
            isDefault = true
        ),
        WalletAccount(
            id = "wallet_momo_usd",
            name = "Mobile Money",
            currency = Currency.USD,
            kind = WalletKind.MOBILE_MONEY,
            iconKey = "smartphone",
            isDefault = false
        )
    )

    fun expenseCategories(): List<CategoryOrSource> = listOf(
        CategoryOrSource("cat_nourriture", ItemKind.EXPENSE_CATEGORY, "Nourriture", "restaurant"),
        CategoryOrSource("cat_transport", ItemKind.EXPENSE_CATEGORY, "Transport", "directions_bus"),
        CategoryOrSource("cat_logement", ItemKind.EXPENSE_CATEGORY, "Logement", "home"),
        CategoryOrSource("cat_communication", ItemKind.EXPENSE_CATEGORY, "Communication", "smartphone"),
        CategoryOrSource("cat_sante", ItemKind.EXPENSE_CATEGORY, "Santé", "medical_services"),
        CategoryOrSource("cat_famille", ItemKind.EXPENSE_CATEGORY, "Famille", "groups"),
        CategoryOrSource("cat_loisirs", ItemKind.EXPENSE_CATEGORY, "Loisirs", "sports_esports"),
        CategoryOrSource("cat_dette", ItemKind.EXPENSE_CATEGORY, "Dette", "receipt_long"),
        CategoryOrSource("cat_autre", ItemKind.EXPENSE_CATEGORY, "Autre", "category")
    )

    fun incomeSources(): List<CategoryOrSource> = listOf(
        CategoryOrSource("src_travail", ItemKind.INCOME_SOURCE, "Travail", "work"),
        CategoryOrSource("src_petit_contrat", ItemKind.INCOME_SOURCE, "Petit contrat", "assignment"),
        CategoryOrSource("src_freelance", ItemKind.INCOME_SOURCE, "Freelance", "laptop"),
        CategoryOrSource("src_parents", ItemKind.INCOME_SOURCE, "Parents", "family_restroom"),
        CategoryOrSource("src_vente", ItemKind.INCOME_SOURCE, "Vente", "storefront"),
        CategoryOrSource("src_cadeau", ItemKind.INCOME_SOURCE, "Cadeau", "card_giftcard"),
        CategoryOrSource("src_remboursement", ItemKind.INCOME_SOURCE, "Remboursement", "replay"),
        CategoryOrSource("src_autre", ItemKind.INCOME_SOURCE, "Autre", "more_horiz")
    )

    fun allCategoriesAndSources(): List<CategoryOrSource> = expenseCategories() + incomeSources()

    fun notificationPrefs(): List<NotificationPref> = NotificationType.entries.map {
        NotificationPref(
            type = it,
            enabled = it.defaultEnabled,
            hour = it.defaultHour,
            minute = it.defaultMinute
        )
    }
}

object MoneyFormatter {
    /**
     * Plafond de sécurité anti-overflow Long (100 milliards d'unités majeures = 10^13 unités mineures).
     */
    const val MAX_AMOUNT_MINOR: Long = 10_000_000_000_000L

    fun formatMasked(currency: Currency): String = "•••• ${currency.code}"

    fun convertIndicative(amountMinor: Long, rateFcPerUsd: Double, from: Currency): Long {
        if (amountMinor == 0L || rateFcPerUsd <= 0.0) return 0L
        val amtBd = BigDecimal.valueOf(amountMinor)
        val rateBd = BigDecimal.valueOf(rateFcPerUsd)
        val res = if (from == Currency.USD) {
            amtBd.multiply(rateBd).setScale(0, RoundingMode.HALF_UP)
        } else {
            amtBd.divide(rateBd, 0, RoundingMode.HALF_UP)
        }
        return runCatching { res.longValueExact() }.getOrDefault(0L)
    }

    fun format(amountMinor: Long, currency: Currency, showSign: Boolean = false): String {
        val sign = when {
            amountMinor < 0L -> "−"
            showSign && amountMinor > 0L -> "+"
            else -> ""
        }
        val absMinor = abs(amountMinor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        val groupedWhole = groupThousands(whole)
        val number = if (cents == 0L) {
            groupedWhole
        } else {
            "$groupedWhole,${cents.toString().padStart(2, '0')}"
        }
        return "$sign$number ${currency.code}"
    }

    fun formatBare(amountMinor: Long): String {
        val sign = if (amountMinor < 0L) "−" else ""
        val absMinor = abs(amountMinor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        val groupedWhole = groupThousands(whole)
        val number = if (cents == 0L) groupedWhole else "$groupedWhole,${cents.toString().padStart(2, '0')}"
        return "$sign$number"
    }

    fun formatDecimalPlain(amountMinor: Long): String {
        val sign = if (amountMinor < 0L) "-" else ""
        val absMinor = abs(amountMinor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        return if (cents == 0L) "$sign$whole" else "$sign$whole.${cents.toString().padStart(2, '0')}"
    }

    fun parseToMinor(rawInput: String): Long? {
        if (containsOperator(rawInput)) {
            return evaluateExpressionToMinor(rawInput)
        }
        val cleaned = rawInput
            .trim()
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", ".")
        if (cleaned.isEmpty() || cleaned == ".") return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0) return null
        return runCatching {
            value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        }.getOrNull()?.takeIf { it <= MAX_AMOUNT_MINOR }
    }

    fun containsOperator(rawInput: String): Boolean =
        rawInput.any { it == '+' || it == '-' || it == '−' || it == '*' || it == '×' }

    /**
     * V2 (P3) — Mini-calculatrice intégrée au pavé numérique (+, −, ×).
     * Retourne le total en unités mineures (>= 0) ou null si invalide.
     */
    fun evaluateExpressionToMinor(rawExpression: String): Long? {
        val normalized = rawExpression
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", ".")
            .replace("−", "-")
            .replace("×", "*")
            .trim()
            .trimEnd('+', '-', '*')
        if (normalized.isEmpty()) return null

        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        for (ch in normalized) {
            if (ch == '+' || ch == '-' || ch == '*') {
                if (current.isEmpty()) {
                    if (ch == '-' && tokens.isEmpty()) {
                        current.append(ch)
                    } else {
                        return null
                    }
                } else {
                    tokens.add(current.toString())
                    current.clear()
                    tokens.add(ch.toString())
                }
            } else if (ch.isDigit() || ch == '.') {
                current.append(ch)
            } else {
                return null
            }
        }
        if (current.isNotEmpty()) tokens.add(current.toString())
        if (tokens.isEmpty()) return null

        // Passe 1 : multiplications (*)
        val afterMul = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if (tok == "*" && afterMul.isNotEmpty() && i + 1 < tokens.size) {
                val left = afterMul.removeAt(afterMul.lastIndex).toBigDecimalOrNull() ?: return null
                val right = tokens[i + 1].toBigDecimalOrNull() ?: return null
                afterMul.add(left.multiply(right).toPlainString())
                i += 2
            } else {
                afterMul.add(tok)
                i++
            }
        }

        // Passe 2 : additions (+) et soustractions (-)
        var acc = afterMul.firstOrNull()?.toBigDecimalOrNull() ?: return null
        var j = 1
        while (j + 1 < afterMul.size) {
            val op = afterMul[j]
            val rhs = afterMul[j + 1].toBigDecimalOrNull() ?: return null
            acc = when (op) {
                "+" -> acc.add(rhs)
                "-" -> acc.subtract(rhs)
                else -> return null
            }
            j += 2
        }
        if (acc.signum() < 0) return 0L
        return runCatching {
            acc.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        }.getOrNull()?.takeIf { it <= MAX_AMOUNT_MINOR }
    }

    private fun groupThousands(value: Long): String {
        val s = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(' ')
            sb.append(s[i])
            count++
        }
        return sb.reverse().toString()
    }
}
