package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PrintableReportEngine
import com.example.data.formatCurrencyPence
import com.example.ui.TidyPayDashboardData
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyPrimaryText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrintAndPdfCenterCard(
    data: TidyPayDashboardData,
    selectedChildFilterId: String?,
    onPrintChoreChart: (childFilterId: String?) -> Unit,
    onSaveChoreChartPdf: (childFilterId: String?) -> Unit,
    onShareChoreChartPdf: (childFilterId: String?) -> Unit,
    onPrintMonthlyStatement: (childFilterId: String?, monthOffset: Int) -> Unit,
    onSaveMonthlyStatementPdf: (childFilterId: String?, monthOffset: Int) -> Unit,
    onShareMonthlyStatementPdf: (childFilterId: String?, monthOffset: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    var statementMonthOffset by remember { mutableIntStateOf(0) } // 0 = This Month, -1 = Last Month

    val scopeName = remember(data.children, selectedChildFilterId) {
        if (selectedChildFilterId.isNullOrBlank()) {
            "All Kids (${data.children.size})"
        } else {
            data.children.firstOrNull { it.id == selectedChildFilterId }?.name ?: "All Kids"
        }
    }

    val choreModel = remember(data, selectedChildFilterId) {
        PrintableReportEngine.buildChoreChartModel(data, selectedChildFilterId)
    }
    val statementModel = remember(data, selectedChildFilterId, statementMonthOffset) {
        PrintableReportEngine.buildMonthlyStatementModel(data, selectedChildFilterId, statementMonthOffset)
    }
    val currency = data.settings.currencySymbol

    TidyCard(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        modifier = modifier.testTag("print_pdf_center_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusSkyContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Print,
                    contentDescription = "Print and PDF Export",
                    tint = StatusSkyText,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Printable Charts & PDF Statements",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Fridge checklists & monthly allowance records",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
            StatusPill(
                label = scopeName,
                containerColor = StatusPurpleContainer,
                contentColor = StatusPurpleText,
                modifier = Modifier.testTag("print_pdf_scope_pill")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 1: Weekly Fridge Chore Chart PDF
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TidySurfaceSubtle,
            border = BorderStroke(1.dp, TidyOutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weekly Fridge Chore Chart",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "${choreModel.weekRangeLabel} · ${choreModel.totalHabitsCount} ${com.example.TidyTerms.TERM_STANDARDS_LOWER}, ${choreModel.totalChoresCount} chores",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyTextSecondary
                        )
                    }
                    StatusPill(
                        label = "Mon–Sun Grid",
                        containerColor = TidyEmeraldContainer,
                        contentColor = TidyEmeraldOnContainer
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPrintChoreChart(selectedChildFilterId) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("print_chore_chart_btn")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print Chart")
                    }
                    OutlinedButton(
                        onClick = { onSaveChoreChartPdf(selectedChildFilterId) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("save_chore_chart_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                    OutlinedButton(
                        onClick = { onShareChoreChartPdf(selectedChildFilterId) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("share_chore_chart_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = TidyOutlineSubtle.copy(alpha = 0.55f))
        Spacer(modifier = Modifier.height(12.dp))

        // Section 2: Monthly Allowance Statement PDF
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = TidySurfaceSubtle,
            border = BorderStroke(1.dp, TidyOutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = TidyPrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monthly Allowance Statement",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "${statementModel.monthLabel} · Earned ${formatCurrencyPence(statementModel.householdTotalEarnedPence, currency)} · ${statementModel.totalTransactionCount} entries",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyTextSecondary,
                            modifier = Modifier.testTag("statement_preview_summary")
                        )
                    }
                }

                TidyChipRow(testTag = "statement_month_chip_row") {
                    TidyFilterChip(
                        selected = statementMonthOffset == 0,
                        onClick = {
                            haptics.tick()
                            statementMonthOffset = 0
                        },
                        label = "This Month",
                        modifier = Modifier.testTag("statement_month_current")
                    )
                    TidyFilterChip(
                        selected = statementMonthOffset == -1,
                        onClick = {
                            haptics.tick()
                            statementMonthOffset = -1
                        },
                        label = "Last Month",
                        modifier = Modifier.testTag("statement_month_previous")
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPrintMonthlyStatement(selectedChildFilterId, statementMonthOffset) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("print_statement_btn")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print Statement")
                    }
                    OutlinedButton(
                        onClick = { onSaveMonthlyStatementPdf(selectedChildFilterId, statementMonthOffset) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("save_statement_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                    OutlinedButton(
                        onClick = { onShareMonthlyStatementPdf(selectedChildFilterId, statementMonthOffset) },
                        enabled = data.children.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("share_statement_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}
