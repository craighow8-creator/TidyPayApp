package com.example.data

import com.example.ui.TidyPayDashboardData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PrintableHabitRow(
    val title: String,
    val periodLabel: String,
    val rewardLabel: String,
    val schoolOnly: Boolean
)

data class PrintableChoreRow(
    val title: String,
    val scheduleLabel: String,
    val rewardLabel: String,
    val screenTimeBonusLabel: String,
    val rotationHint: String
)

data class ChildChoreChartSection(
    val childId: String,
    val childName: String,
    val ageModeLabel: String,
    val dailyStandards: List<PrintableHabitRow>,
    val assignedChores: List<PrintableChoreRow>,
    val weeklyCapLabel: String,
    val currentSavingsGoalLabel: String
)

data class PrintableChoreChartModel(
    val familyName: String,
    val weekRangeLabel: String,
    val generatedDateLabel: String,
    val currencySymbol: String,
    val childCharts: List<ChildChoreChartSection>
) {
    val totalHabitsCount: Int get() = childCharts.sumOf { it.dailyStandards.size }
    val totalChoresCount: Int get() = childCharts.sumOf { it.assignedChores.size }
}

data class PrintableTransactionRow(
    val dateLabel: String,
    val title: String,
    val typeLabel: String,
    val signedAmountLabel: String,
    val amountPence: Long
)

data class ChildMonthlyStatementSection(
    val childId: String,
    val childName: String,
    val spendableBalancePence: Long,
    val savingsVaultPence: Long,
    val giveJarPence: Long,
    val screenTimeBankMinutes: Long,
    val totalEarnedPence: Long,
    val totalSpentPence: Long,
    val netChangePence: Long,
    val habitsEarnedPence: Long,
    val choresEarnedPence: Long,
    val bonusesAndInterestPence: Long,
    val transactions: List<PrintableTransactionRow>
)

data class MonthlyStatementModel(
    val familyName: String,
    val monthLabel: String,
    val generatedDateLabel: String,
    val currencySymbol: String,
    val childStatements: List<ChildMonthlyStatementSection>
) {
    val householdTotalEarnedPence: Long get() = childStatements.sumOf { it.totalEarnedPence }
    val householdTotalSpentPence: Long get() = childStatements.sumOf { it.totalSpentPence }
    val totalTransactionCount: Int get() = childStatements.sumOf { it.transactions.size }
}

/**
 * Pure deterministic builder for fridge-ready Weekly Chore Charts and Monthly Allowance Statements.
 */
object PrintableReportEngine {

    private val EARNING_TYPES = setOf(
        TransactionType.EARN_STANDARD,
        TransactionType.EARN_CHORE,
        TransactionType.EARN_BONUS,
        TransactionType.BEHAVIOR_BONUS,
        TransactionType.WEEKLY_ALLOWANCE,
        TransactionType.INTEREST_EARNED,
        TransactionType.PARENT_MATCH
    )

    fun buildChoreChartModel(
        data: TidyPayDashboardData,
        childFilterId: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): PrintableChoreChartModel {
        val currency = data.settings.currencySymbol
        val targetChildren = if (childFilterId.isNullOrBlank()) {
            data.children
        } else {
            data.children.filter { it.id == childFilterId }
        }

        val weekRange = formatWeekRangeLabel(nowEpochMs)
        val generatedDate = SimpleDateFormat("d MMM yyyy", Locale.UK).format(Date(nowEpochMs))
        val capLabel = formatCurrencyPence(data.settings.weeklyBudgetPence, currency)

        val sections = targetChildren.map { child ->
            val standards = data.standards
                .filter { it.childId == child.id }
                .sortedWith(compareBy({ it.periodEnum.ordinal }, { it.sortOrder }, { it.title }))
                .map { std ->
                    PrintableHabitRow(
                        title = std.title,
                        periodLabel = std.periodEnum.displayName,
                        rewardLabel = formatCurrencyPence(std.rewardPence, currency),
                        schoolOnly = std.schoolOnly
                    )
                }

            val chores = data.chores
                .filter { chore ->
                    chore.assignedChildId.isBlank() ||
                        chore.assignedChildId == child.id ||
                        child.id in chore.rotationChildIds
                }
                .sortedWith(compareBy({ it.assignedChildId != child.id }, { it.title }))
                .map { chore ->
                    val rotHint = when {
                        chore.isRotating && chore.assignedChildId == child.id -> "Your turn (Auto-Rotate)"
                        chore.isRotating -> "Shared rotation"
                        chore.assignedChildId.isBlank() -> "Open to any sibling"
                        else -> "Assigned"
                    }
                    val screenBonus = if (chore.screenTimeMinutes > 0L) {
                        "+${ScreenTimeBankEngine.formatMinutesLabel(chore.screenTimeMinutes)}"
                    } else {
                        ""
                    }
                    PrintableChoreRow(
                        title = chore.title,
                        scheduleLabel = chore.scheduleTypeEnum.displayName,
                        rewardLabel = formatCurrencyPence(chore.rewardPence, currency),
                        screenTimeBonusLabel = screenBonus,
                        rotationHint = rotHint
                    )
                }

            val goalLabel = if (child.savingsGoalName.isNotBlank() && child.savingsGoalTargetPence > 0L) {
                "${child.savingsGoalName} (${formatCurrencyPence(child.savedGoalPence, currency)} / ${formatCurrencyPence(child.savingsGoalTargetPence, currency)})"
            } else {
                "Vault: ${formatCurrencyPence(child.savedGoalPence, currency)}"
            }

            ChildChoreChartSection(
                childId = child.id,
                childName = child.name,
                ageModeLabel = child.ageModeEnum.shortLabel,
                dailyStandards = standards,
                assignedChores = chores,
                weeklyCapLabel = capLabel,
                currentSavingsGoalLabel = goalLabel
            )
        }

        return PrintableChoreChartModel(
            familyName = data.settings.familyName.ifBlank { "TidyPay Family" },
            weekRangeLabel = weekRange,
            generatedDateLabel = generatedDate,
            currencySymbol = currency,
            childCharts = sections
        )
    }

    fun buildMonthlyStatementModel(
        data: TidyPayDashboardData,
        childFilterId: String? = null,
        monthOffset: Int = 0,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MonthlyStatementModel {
        val currency = data.settings.currencySymbol
        val (startMs, endMs, monthLabel) = resolveMonthBounds(nowEpochMs, monthOffset)
        val generatedDate = SimpleDateFormat("d MMM yyyy", Locale.UK).format(Date(nowEpochMs))
        val txDateFmt = SimpleDateFormat("d MMM", Locale.UK)

        val targetChildren = if (childFilterId.isNullOrBlank()) {
            data.children
        } else {
            data.children.filter { it.id == childFilterId }
        }

        val sections = targetChildren.map { child ->
            val monthTxs = data.transactions
                .filter { tx ->
                    tx.childId == child.id &&
                        tx.createdAtEpochMs in startMs until endMs
                }
                .sortedByDescending { it.createdAtEpochMs }

            val habitsEarned = monthTxs
                .filter { it.typeEnum == TransactionType.EARN_STANDARD && it.amountPence > 0L }
                .sumOf { it.amountPence }
            val choresEarned = monthTxs
                .filter { it.typeEnum == TransactionType.EARN_CHORE && it.amountPence > 0L }
                .sumOf { it.amountPence }
            val bonusesAndInterest = monthTxs
                .filter {
                    (it.typeEnum == TransactionType.EARN_BONUS ||
                        it.typeEnum == TransactionType.BEHAVIOR_BONUS ||
                        it.typeEnum == TransactionType.WEEKLY_ALLOWANCE ||
                        it.typeEnum == TransactionType.INTEREST_EARNED ||
                        it.typeEnum == TransactionType.PARENT_MATCH) && it.amountPence > 0L
                }
                .sumOf { it.amountPence }

            val totalEarned = monthTxs
                .filter { it.typeEnum in EARNING_TYPES && it.amountPence > 0L }
                .sumOf { it.amountPence }

            val totalSpent = monthTxs
                .filter {
                    it.amountPence < 0L && it.typeEnum != TransactionType.VAULT_TRANSFER
                }
                .sumOf { kotlin.math.abs(it.amountPence) }

            val rows = monthTxs.map { tx ->
                PrintableTransactionRow(
                    dateLabel = txDateFmt.format(Date(tx.createdAtEpochMs)),
                    title = tx.title,
                    typeLabel = tx.typeEnum.label,
                    signedAmountLabel = if (tx.amountPence == 0L) "—" else formatSignedCurrencyPence(tx.amountPence, currency),
                    amountPence = tx.amountPence
                )
            }

            ChildMonthlyStatementSection(
                childId = child.id,
                childName = child.name,
                spendableBalancePence = child.balancePence,
                savingsVaultPence = child.savedGoalPence,
                giveJarPence = child.giveBalancePence,
                screenTimeBankMinutes = child.screenTimeBankMinutes,
                totalEarnedPence = totalEarned,
                totalSpentPence = totalSpent,
                netChangePence = totalEarned - totalSpent,
                habitsEarnedPence = habitsEarned,
                choresEarnedPence = choresEarned,
                bonusesAndInterestPence = bonusesAndInterest,
                transactions = rows
            )
        }

        return MonthlyStatementModel(
            familyName = data.settings.familyName.ifBlank { "TidyPay Family" },
            monthLabel = monthLabel,
            generatedDateLabel = generatedDate,
            currencySymbol = currency,
            childStatements = sections
        )
    }

    fun formatWeekRangeLabel(nowEpochMs: Long): String {
        val cal = Calendar.getInstance(Locale.UK).apply {
            timeInMillis = nowEpochMs
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        val start = cal.time
        cal.add(Calendar.DAY_OF_MONTH, 6)
        val end = cal.time
        val startFmt = SimpleDateFormat("d MMM", Locale.UK)
        val endFmt = SimpleDateFormat("d MMM yyyy", Locale.UK)
        return "Week of ${startFmt.format(start)} – ${endFmt.format(end)}"
    }

    fun resolveMonthBounds(nowEpochMs: Long, monthOffset: Int): Triple<Long, Long, String> {
        val cal = Calendar.getInstance(Locale.UK).apply {
            timeInMillis = nowEpochMs
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val label = SimpleDateFormat("MMMM yyyy", Locale.UK).format(cal.time)
        cal.add(Calendar.MONTH, 1)
        val endMs = cal.timeInMillis
        return Triple(startMs, endMs, label)
    }

    fun suggestedChoreChartFileName(familyName: String, childName: String? = null): String {
        val slug = sanitizeSlug(childName?.takeIf { it.isNotBlank() } ?: familyName.ifBlank { "family" })
        return "tidypay_chore_chart_${slug}.pdf"
    }

    fun suggestedStatementFileName(monthLabel: String, childName: String? = null): String {
        val monthSlug = sanitizeSlug(monthLabel)
        val scopeSlug = childName?.takeIf { it.isNotBlank() }?.let { "_${sanitizeSlug(it)}" } ?: ""
        return "tidypay_statement_${monthSlug}${scopeSlug}.pdf"
    }

    private fun sanitizeSlug(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "export" }
}
