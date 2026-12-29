package com.ploza.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * V3 — Moteur calendaire déterministe (pur JVM, zéro flottant) pour coffres et dépenses planifiées :
 * - Horizon libre en Jours / Semaines / Mois / Années jusqu'à 10 ans (3 653 jours).
 * - Multi-occurrences par jour (ex. 3 dépôts/jour).
 * - Jours précis de la semaine (ex. uniquement Lundis & Mardis).
 * - Occurrences mensuelles ciblées (ex. les 4 samedis du mois, ou tous les samedis du mois).
 * - Fins de mois (29, 30, 31) et années bissextiles sans dérive grâce à YearMonth + anchorDayOfMonth.
 */
object PlozaScheduleEngine {

    const val MAX_HORIZON_YEARS = 10L
    const val MAX_HORIZON_DAYS = 3_653L // 10 ans incluant les années bissextiles
    const val MATERIALIZED_MILESTONES_WINDOW = 400

    data class OccurrenceSlot(
        val sequenceIndex: Int,
        val epochDay: Long,
        val occurrenceInDay: Int,
        val totalInDay: Int
    )

    fun computeDeadlineEpochDay(
        startEpochDay: Long,
        amount: Int,
        unit: DurationUnit
    ): Long {
        val safeAmount = amount.coerceAtLeast(1)
        val startDate = LocalDate.ofEpochDay(startEpochDay)
        val maxDate = startDate.plusYears(MAX_HORIZON_YEARS)
        val candidate = when (unit) {
            DurationUnit.DAYS -> startDate.plusDays(safeAmount.toLong().coerceAtMost(MAX_HORIZON_DAYS))
            DurationUnit.WEEKS -> startDate.plusWeeks(safeAmount.toLong().coerceAtMost(522L))
            DurationUnit.MONTHS -> startDate.plusMonths(safeAmount.toLong().coerceAtMost(120L))
            DurationUnit.YEARS -> startDate.plusYears(safeAmount.toLong().coerceAtMost(MAX_HORIZON_YEARS))
        }
        return if (candidate.isAfter(maxDate)) maxDate.toEpochDay() else candidate.toEpochDay()
    }

    fun normalizeRule(rule: ScheduleRule, referenceEpochDay: Long): ScheduleRule {
        val cleanInterval = rule.interval.coerceIn(1, 365)
        val cleanPerDay = rule.occurrencesPerDay.coerceIn(1, 5)
        val cleanDays = rule.daysOfWeek.filter { it in 1..7 }.distinct().sorted()
        val cleanOrdinals = rule.monthlyWeekOrdinals.filter { it in 1..5 }.distinct().sorted()
        val defaultDow = LocalDate.ofEpochDay(referenceEpochDay).dayOfWeek.value
        val defaultDom = LocalDate.ofEpochDay(referenceEpochDay).dayOfMonth

        return when (rule.frequency) {
            ScheduleFrequency.DAILY -> rule.copy(
                interval = cleanInterval,
                occurrencesPerDay = cleanPerDay,
                daysOfWeek = emptyList(),
                anchorDayOfMonth = null,
                monthlyWeekOrdinals = emptyList()
            )
            ScheduleFrequency.WEEKLY_DAYS -> rule.copy(
                interval = cleanInterval,
                occurrencesPerDay = cleanPerDay,
                daysOfWeek = cleanDays.ifEmpty { listOf(defaultDow) },
                anchorDayOfMonth = null,
                monthlyWeekOrdinals = emptyList()
            )
            ScheduleFrequency.MONTHLY_DATE -> rule.copy(
                interval = cleanInterval,
                occurrencesPerDay = cleanPerDay,
                daysOfWeek = emptyList(),
                anchorDayOfMonth = (rule.anchorDayOfMonth ?: defaultDom).coerceIn(1, 31),
                monthlyWeekOrdinals = emptyList()
            )
            ScheduleFrequency.MONTHLY_WEEKDAYS -> rule.copy(
                interval = cleanInterval,
                occurrencesPerDay = cleanPerDay,
                daysOfWeek = cleanDays.ifEmpty { listOf(DayOfWeek.SATURDAY.value) },
                anchorDayOfMonth = null,
                monthlyWeekOrdinals = cleanOrdinals
            )
        }
    }

    fun defaultRuleForRhythm(rhythm: DepositRhythm, startEpochDay: Long): ScheduleRule {
        val startDate = LocalDate.ofEpochDay(startEpochDay)
        return when (rhythm) {
            DepositRhythm.DAILY -> ScheduleRule(
                frequency = ScheduleFrequency.DAILY,
                interval = 1,
                occurrencesPerDay = 1
            )
            DepositRhythm.WEEKLY -> ScheduleRule(
                frequency = ScheduleFrequency.WEEKLY_DAYS,
                interval = 1,
                occurrencesPerDay = 1,
                daysOfWeek = listOf(startDate.dayOfWeek.value)
            )
            DepositRhythm.MONTHLY -> ScheduleRule(
                frequency = ScheduleFrequency.MONTHLY_DATE,
                interval = 1,
                occurrencesPerDay = 1,
                anchorDayOfMonth = startDate.dayOfMonth
            )
        }
    }

    /**
     * Génère la liste exacte des jours éligibles entre (startEpochDay + 1) et deadlineEpochDay inclus
     * (ou startEpochDay inclus lorsque les règles ciblent des jours de semaine précis ou multi-dépôts/jour).
     */
    fun generateEligibleEpochDays(
        startEpochDay: Long,
        deadlineEpochDay: Long,
        rawRule: ScheduleRule
    ): List<Long> {
        val safeEnd = deadlineEpochDay.coerceAtMost(
            LocalDate.ofEpochDay(startEpochDay).plusYears(MAX_HORIZON_YEARS).toEpochDay()
        )
        if (safeEnd < startEpochDay) return emptyList()

        val rule = normalizeRule(rawRule, startEpochDay)
        val result = ArrayList<Long>()

        when (rule.frequency) {
            ScheduleFrequency.DAILY -> {
                val step = rule.interval.toLong()
                // Pour multi-occurrences/jour (ex. 3 dépôts/jour sur 5 jours), on démarre dès J+1 jusqu'à deadline
                // (si deadline == startEpochDay, on inclut startEpochDay)
                var d = if (safeEnd == startEpochDay) startEpochDay else startEpochDay + step
                while (d <= safeEnd) {
                    result.add(d)
                    d += step
                }
                if (result.isEmpty()) result.add(safeEnd)
            }

            ScheduleFrequency.WEEKLY_DAYS -> {
                val allowedDows = rule.daysOfWeek.toSet()
                val startDate = LocalDate.ofEpochDay(startEpochDay)
                val firstCandidate = if (safeEnd == startEpochDay) startEpochDay else startEpochDay + 1L
                // Semaine ISO de référence (lundi)
                val anchorMonday = startDate.minusDays((startDate.dayOfWeek.value - 1).toLong()).toEpochDay()
                for (day in firstCandidate..safeEnd) {
                    val date = LocalDate.ofEpochDay(day)
                    if (date.dayOfWeek.value !in allowedDows) continue
                    val candidateMonday = date.minusDays((date.dayOfWeek.value - 1).toLong()).toEpochDay()
                    val weeksSinceStart = (candidateMonday - anchorMonday) / 7L
                    if (weeksSinceStart >= 0L && weeksSinceStart % rule.interval.toLong() == 0L) {
                        result.add(day)
                    }
                }
                if (result.isEmpty()) result.add(safeEnd)
            }

            ScheduleFrequency.MONTHLY_DATE -> {
                val startDate = LocalDate.ofEpochDay(startEpochDay)
                val anchorDay = (rule.anchorDayOfMonth ?: startDate.dayOfMonth).coerceIn(1, 31)
                var ym = YearMonth.from(startDate)
                val endYm = YearMonth.from(LocalDate.ofEpochDay(safeEnd))
                var monthStep = 0
                while (!ym.isAfter(endYm)) {
                    if (monthStep % rule.interval == 0) {
                        val clampedDay = minOf(anchorDay, ym.lengthOfMonth())
                        val candidateEpoch = ym.atDay(clampedDay).toEpochDay()
                        if (candidateEpoch > startEpochDay && candidateEpoch <= safeEnd) {
                            result.add(candidateEpoch)
                        }
                    }
                    ym = ym.plusMonths(1)
                    monthStep++
                }
                if (result.isEmpty()) result.add(safeEnd)
            }

            ScheduleFrequency.MONTHLY_WEEKDAYS -> {
                val allowedDows = rule.daysOfWeek.toSet()
                val ordinals = rule.monthlyWeekOrdinals.toSet()
                val startDate = LocalDate.ofEpochDay(startEpochDay)
                var ym = YearMonth.from(startDate)
                val endYm = YearMonth.from(LocalDate.ofEpochDay(safeEnd))
                var monthStep = 0
                while (!ym.isAfter(endYm)) {
                    if (monthStep % rule.interval == 0) {
                        val dowCounts = IntArray(8)
                        for (dom in 1..ym.lengthOfMonth()) {
                            val d = ym.atDay(dom)
                            val dow = d.dayOfWeek.value
                            dowCounts[dow]++
                            if (dow !in allowedDows) continue
                            if (ordinals.isNotEmpty() && dowCounts[dow] !in ordinals) continue
                            val epoch = d.toEpochDay()
                            // Inclut aujourd'hui si le jour même correspond à la règle ciblée (ex. samedi)
                            if (epoch >= startEpochDay && epoch <= safeEnd) {
                                result.add(epoch)
                            }
                        }
                    }
                    ym = ym.plusMonths(1)
                    monthStep++
                }
                if (result.isEmpty()) result.add(safeEnd)
            }
        }
        return result
    }

    /**
     * Compte le nombre total exact d'occurrences sur toute la durée (jusqu'à 10 ans), sans troncature.
     */
    fun countTotalOccurrences(
        startEpochDay: Long,
        deadlineEpochDay: Long,
        rule: ScheduleRule
    ): Int {
        val norm = normalizeRule(rule, startEpochDay)
        val days = generateEligibleEpochDays(startEpochDay, deadlineEpochDay, norm)
        return (days.size * norm.occurrencesPerDay).coerceAtLeast(1)
    }

    /**
     * Génère les créneaux d'échéances (potentiellement limités à une fenêtre glissante pour éviter
     * de stocker 15 000 objets tout en gardant le montant exact basé sur totalOccurrences).
     */
    fun generateOccurrenceSlots(
        startEpochDay: Long,
        deadlineEpochDay: Long,
        rawRule: ScheduleRule,
        startSequenceIndex: Int = 1,
        maxSlots: Int = MATERIALIZED_MILESTONES_WINDOW
    ): Pair<Int, List<OccurrenceSlot>> {
        val rule = normalizeRule(rawRule, startEpochDay)
        val eligibleDays = generateEligibleEpochDays(startEpochDay, deadlineEpochDay, rule)
        val perDay = rule.occurrencesPerDay
        val totalOccurrences = (eligibleDays.size * perDay).coerceAtLeast(1)

        val slots = ArrayList<OccurrenceSlot>(minOf(totalOccurrences, maxSlots))
        var seq = startSequenceIndex
        outer@ for (day in eligibleDays) {
            for (occ in 1..perDay) {
                slots.add(
                    OccurrenceSlot(
                        sequenceIndex = seq++,
                        epochDay = day,
                        occurrenceInDay = occ,
                        totalInDay = perDay
                    )
                )
                if (slots.size >= maxSlots) break@outer
            }
        }
        return totalOccurrences to slots
    }

    /**
     * Construit les VaultMilestones initiaux avec arithmétique entière exacte (zéro Double).
     */
    fun buildMilestonesForVault(
        vault: Vault,
        startEpochDay: Long,
        language: AppLanguage = AppLanguage.FR,
        maxMaterialized: Int = MATERIALIZED_MILESTONES_WINDOW
    ): Pair<Int, List<VaultMilestone>> {
        val target = vault.targetMinor ?: return 0 to emptyList()
        val deadline = vault.deadlineEpochDay ?: return 0 to emptyList()
        if (target <= 0L) return 0 to emptyList()

        val effectiveRule = vault.scheduleRule ?: buildLegacyCompatibleRule(vault.rhythm, startEpochDay, deadline)
        val (totalCount, slots) = if (vault.scheduleRule == null && vault.rhythm != DepositRhythm.MONTHLY) {
            generateLegacySteppedSlots(startEpochDay, deadline, vault.rhythm, maxMaterialized)
        } else {
            generateOccurrenceSlots(startEpochDay, deadline, effectiveRule, 1, maxMaterialized)
        }

        val countLong = totalCount.toLong().coerceAtLeast(1L)
        // Montant unitaire exact : baseAmount + ajustement du reste sur la toute dernière échéance
        val baseAmount = target / countLong
        val remainder = target - (baseAmount * countLong)
        val strings = stringsFor(language)

        val milestones = slots.map { slot ->
            val isVeryLast = slot.sequenceIndex == totalCount
            val planned = if (isVeryLast) baseAmount + remainder else baseAmount
            val label = formatSlotLabel(vault.rhythm, vault.scheduleRule, slot, strings)
            VaultMilestone(
                id = UUID.randomUUID().toString(),
                vaultId = vault.id,
                sequenceIndex = slot.sequenceIndex,
                label = label,
                dueEpochDay = slot.epochDay,
                plannedAmountMinor = planned,
                status = MilestoneStatus.UPCOMING,
                occurrenceInDay = slot.occurrenceInDay
            )
        }
        return totalCount to milestones
    }

    /**
     * Étend automatiquement la fenêtre glissante d'échéances si un coffre longue durée (ex. 3x/jour sur 5 ans)
     * approche de la fin des échéances matérialisées.
     */
    fun replenishMilestonesWindowIfNeeded(
        vault: Vault,
        existingVaultMilestones: List<VaultMilestone>,
        remainingTargetMinor: Long,
        language: AppLanguage = AppLanguage.FR
    ): List<VaultMilestone> {
        val deadline = vault.deadlineEpochDay ?: return emptyList()
        val totalPlanned = vault.totalPlannedOccurrences ?: return emptyList()
        if (remainingTargetMinor <= 0L || existingVaultMilestones.size >= totalPlanned) return emptyList()

        val upcomingCount = existingVaultMilestones.count { it.status == MilestoneStatus.UPCOMING }
        if (upcomingCount >= 60) return emptyList()

        val lastMs = existingVaultMilestones.maxByOrNull { it.sequenceIndex } ?: return emptyList()
        if (lastMs.dueEpochDay >= deadline && lastMs.occurrenceInDay >= (vault.scheduleRule?.occurrencesPerDay ?: 1)) {
            return emptyList()
        }

        val rule = normalizeRule(
            vault.scheduleRule ?: defaultRuleForRhythm(vault.rhythm, lastMs.dueEpochDay),
            lastMs.dueEpochDay
        )
        val remainingSlotsCount = (totalPlanned - lastMs.sequenceIndex).coerceAtLeast(0)
        if (remainingSlotsCount == 0) return emptyList()

        val toGenerate = minOf(remainingSlotsCount, MATERIALIZED_MILESTONES_WINDOW - upcomingCount)
        val (_, rawSlots) = generateOccurrenceSlots(
            startEpochDay = lastMs.dueEpochDay,
            deadlineEpochDay = deadline,
            rawRule = rule,
            startSequenceIndex = lastMs.sequenceIndex + 1,
            maxSlots = toGenerate
        )
        if (rawSlots.isEmpty()) return emptyList()

        val perSlot = ceilDivPositive(remainingTargetMinor, remainingSlotsCount.toLong())
        val strings = stringsFor(language)
        return rawSlots.map { slot ->
            VaultMilestone(
                id = UUID.randomUUID().toString(),
                vaultId = vault.id,
                sequenceIndex = slot.sequenceIndex,
                label = formatSlotLabel(vault.rhythm, vault.scheduleRule, slot, strings),
                dueEpochDay = slot.epochDay,
                plannedAmountMinor = perSlot,
                status = MilestoneStatus.UPCOMING,
                occurrenceInDay = slot.occurrenceInDay
            )
        }
    }

    /**
     * Calcule la prochaine échéance d'une dépense planifiée récurrente sans dérive de fin de mois
     * (ex. ancre 31 -> 31 jan -> 28/29 fév -> 31 mars) et avec support des règles V3.
     */
    fun nextPlannedOccurrenceAfter(
        referenceEpochDay: Long,
        recurrence: Recurrence,
        scheduleRule: ScheduleRule? = null,
        anchorDayOfMonth: Int? = null
    ): Long? {
        if (scheduleRule != null) {
            val horizon = LocalDate.ofEpochDay(referenceEpochDay).plusYears(2).toEpochDay()
            val norm = normalizeRule(scheduleRule, referenceEpochDay)
            return when (norm.frequency) {
                ScheduleFrequency.MONTHLY_WEEKDAYS -> {
                    // Cherche strictement après referenceEpochDay
                    generateEligibleEpochDays(referenceEpochDay + 1L, horizon, norm)
                        .firstOrNull { it > referenceEpochDay }
                }
                else -> generateEligibleEpochDays(referenceEpochDay, horizon, norm)
                    .firstOrNull { it > referenceEpochDay }
            }
        }

        return when (recurrence) {
            Recurrence.ONCE -> null
            Recurrence.WEEKLY -> referenceEpochDay + 7L
            Recurrence.MONTHLY -> {
                val refDate = LocalDate.ofEpochDay(referenceEpochDay)
                val targetYm = YearMonth.from(refDate).plusMonths(1)
                val anchor = (anchorDayOfMonth ?: refDate.dayOfMonth).coerceIn(1, 31)
                val clampedDay = minOf(anchor, targetYm.lengthOfMonth())
                targetYm.atDay(clampedDay).toEpochDay()
            }
        }
    }

    fun averageStepDays(rule: ScheduleRule?, fallbackRhythm: DepositRhythm): Long {
        if (rule == null) return fallbackRhythm.stepDays
        val perDay = rule.occurrencesPerDay.coerceAtLeast(1)
        val baseDays = when (rule.frequency) {
            ScheduleFrequency.DAILY -> rule.interval.toLong().coerceAtLeast(1L)
            ScheduleFrequency.WEEKLY_DAYS -> {
                val daysPerWeek = rule.daysOfWeek.size.coerceAtLeast(1)
                maxOf(1L, (7L * rule.interval.toLong()) / daysPerWeek.toLong())
            }
            ScheduleFrequency.MONTHLY_DATE -> 30L * rule.interval.toLong().coerceAtLeast(1L)
            ScheduleFrequency.MONTHLY_WEEKDAYS -> {
                val daysCount = (if (rule.monthlyWeekOrdinals.isNotEmpty()) {
                    rule.monthlyWeekOrdinals.size * rule.daysOfWeek.size.coerceAtLeast(1)
                } else {
                    4 * rule.daysOfWeek.size.coerceAtLeast(1)
                }).coerceAtLeast(1)
                maxOf(1L, (30L * rule.interval.toLong()) / daysCount.toLong())
            }
        }
        return maxOf(1L, baseDays / perDay.toLong())
    }

    fun ceilDivPositive(numerator: Long, denominator: Long): Long {
        if (numerator <= 0L || denominator <= 0L) return 0L
        val q = numerator / denominator
        val r = numerator % denominator
        return if (r == 0L) q else q + 1L
    }

    private fun buildLegacyCompatibleRule(
        rhythm: DepositRhythm,
        startEpochDay: Long,
        deadlineEpochDay: Long
    ): ScheduleRule {
        val anchorDate = LocalDate.ofEpochDay(startEpochDay)
        return when (rhythm) {
            DepositRhythm.DAILY -> ScheduleRule(ScheduleFrequency.DAILY, interval = 1, occurrencesPerDay = 1)
            DepositRhythm.WEEKLY -> ScheduleRule(
                ScheduleFrequency.WEEKLY_DAYS,
                interval = 1,
                occurrencesPerDay = 1,
                daysOfWeek = listOf(LocalDate.ofEpochDay(deadlineEpochDay).dayOfWeek.value)
            )
            DepositRhythm.MONTHLY -> ScheduleRule(
                ScheduleFrequency.MONTHLY_DATE,
                interval = 1,
                occurrencesPerDay = 1,
                anchorDayOfMonth = anchorDate.dayOfMonth
            )
        }
    }

    private fun generateLegacySteppedSlots(
        startEpochDay: Long,
        deadlineEpochDay: Long,
        rhythm: DepositRhythm,
        maxSlots: Int
    ): Pair<Int, List<OccurrenceSlot>> {
        val totalDays = maxOf(1L, deadlineEpochDay - startEpochDay)
        val stepDays = rhythm.stepDays
        val totalCount = maxOf(1L, ceilDivPositive(totalDays, stepDays)).toInt()
        val limit = minOf(totalCount, maxSlots)
        val slots = (1..limit).map { idx ->
            val due = (startEpochDay + idx.toLong() * stepDays).coerceAtMost(deadlineEpochDay)
            OccurrenceSlot(
                sequenceIndex = idx,
                epochDay = due,
                occurrenceInDay = 1,
                totalInDay = 1
            )
        }
        return totalCount to slots
    }

    private fun formatSlotLabel(
        rhythm: DepositRhythm,
        rule: ScheduleRule?,
        slot: OccurrenceSlot,
        strings: PlozaStrings
    ): String {
        val basePrefix = when (rule?.frequency) {
            ScheduleFrequency.DAILY -> strings.rhythmLabel(DepositRhythm.DAILY)
            ScheduleFrequency.WEEKLY_DAYS -> strings.rhythmLabel(DepositRhythm.WEEKLY)
            ScheduleFrequency.MONTHLY_DATE,
            ScheduleFrequency.MONTHLY_WEEKDAYS -> strings.rhythmLabel(DepositRhythm.MONTHLY)
            null -> strings.rhythmLabel(rhythm)
        }
        return if (slot.totalInDay > 1) {
            "Dépôt ${slot.sequenceIndex} (${slot.occurrenceInDay}/${slot.totalInDay})"
        } else {
            "$basePrefix ${slot.sequenceIndex}"
        }
    }
}
