package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.TidyCard
import com.example.ui.components.TidyChipRow
import com.example.ui.components.TidyFilterChip
import com.example.ui.components.TidySectionHeader
import com.example.ui.components.TidySheetDialog
import com.example.ui.components.TidyTextField
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavIndicator
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyPrimaryText

enum class FeedbackCategory(
    val label: String,
    val icon: ImageVector
) {
    FEATURE_IDEA("Feature Idea", Icons.Rounded.Lightbulb),
    BUG_REPORT("Bug Report", Icons.Rounded.BugReport),
    DESIGN_POLISH("Design Polish", Icons.Rounded.AutoAwesome),
    LOVE_IT("Love It", Icons.Rounded.Favorite)
}

val PARENT_WISHLIST_TOPICS: List<String> = listOf(
    "Co-parent sync",
    "Custom chore days",
    "Card spend categories",
    "More UK templates",
    "Widget upgrades"
)

/**
 * Pure, zero-PII formatter for Parent Feedback emails and share snippets.
 * Never accepts or includes household names, child names, balances, or PINs.
 */
object ParentFeedbackFormatter {
    const val SUPPORT_EMAIL = "support@tidypay.app"

    fun buildSubject(
        category: FeedbackCategory,
        appVersionName: String = BuildConfig.VERSION_NAME
    ): String {
        return "[TidyPay v$appVersionName] ${category.label}"
    }

    fun buildDiagnosticsLine(
        appVersionName: String = BuildConfig.VERSION_NAME,
        androidRelease: String = Build.VERSION.RELEASE ?: "Unknown",
        deviceModel: String = Build.MODEL ?: "Android"
    ): String {
        return "TidyPay v$appVersionName · Android $androidRelease · $deviceModel"
    }

    fun buildBody(
        category: FeedbackCategory,
        selectedTopics: Set<String>,
        message: String,
        includeDiagnostics: Boolean,
        appVersionName: String = BuildConfig.VERSION_NAME,
        androidRelease: String = Build.VERSION.RELEASE ?: "Unknown",
        deviceModel: String = Build.MODEL ?: "Android"
    ): String {
        return buildString {
            appendLine("Category: ${category.label}")
            if (selectedTopics.isNotEmpty()) {
                val ordered = PARENT_WISHLIST_TOPICS.filter { it in selectedTopics } +
                    selectedTopics.filter { it !in PARENT_WISHLIST_TOPICS }.sorted()
                appendLine("Wishlist Topics: ${ordered.joinToString(", ")}")
            }
            val cleaned = message.trim()
            if (cleaned.isNotEmpty()) {
                appendLine()
                appendLine("Parent Note:")
                appendLine(cleaned)
            }
            if (includeDiagnostics) {
                appendLine()
                appendLine("--- Non-Personal Device Info ---")
                appendLine(buildDiagnosticsLine(appVersionName, androidRelease, deviceModel))
            }
        }.trim()
    }

    fun buildMailtoUri(subject: String, body: String): Uri {
        return Uri.parse(
            "mailto:$SUPPORT_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        )
    }
}

/**
 * PIN-gated Admin HQ sheet allowing parents to share feature ideas, bug reports,
 * or design feedback via their preferred email app or clipboard/share sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentFeedbackSheet(
    onFeedbackNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()

    var category by remember { mutableStateOf(FeedbackCategory.FEATURE_IDEA) }
    var selectedTopics by remember { mutableStateOf(emptySet<String>()) }
    var message by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(true) }

    val canSubmit = message.trim().isNotEmpty() || selectedTopics.isNotEmpty()
    val diagnosticsPreview = remember { ParentFeedbackFormatter.buildDiagnosticsLine() }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("TidyPay Feedback", text))
    }

    fun launchEmailOrFallback() {
        val subject = ParentFeedbackFormatter.buildSubject(category)
        val body = ParentFeedbackFormatter.buildBody(
            category = category,
            selectedTopics = selectedTopics,
            message = message,
            includeDiagnostics = includeDiagnostics
        )
        val mailtoIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = ParentFeedbackFormatter.buildMailtoUri(subject, body)
            putExtra(Intent.EXTRA_EMAIL, arrayOf(ParentFeedbackFormatter.SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val launchedEmail = runCatching {
            context.startActivity(mailtoIntent)
            true
        }.getOrDefault(false)

        if (launchedEmail) {
            onFeedbackNotice("Draft opened in your email app — thank you!")
            onDismiss()
            return
        }

        // Graceful fallback when no email client is configured (e.g., tablet/emulator)
        copyToClipboard("$subject\n\n$body")
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(ParentFeedbackFormatter.SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val launchedShare = runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Send feedback to ${ParentFeedbackFormatter.SUPPORT_EMAIL}"))
            true
        }.getOrDefault(false)

        onFeedbackNotice(
            if (launchedShare) {
                "Copied & ready to share to ${ParentFeedbackFormatter.SUPPORT_EMAIL}."
            } else {
                "Copied to clipboard — email ${ParentFeedbackFormatter.SUPPORT_EMAIL} anytime!"
            }
        )
        onDismiss()
    }

    TidySheetDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("parent_feedback_sheet"),
        icon = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusPurpleContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Feedback,
                        contentDescription = null,
                        tint = TidyPrimaryText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Parent Feedback & Ideas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Shape what we build next — no account or household details required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1) Category Picker
                Text(
                    text = "WHAT'S ON YOUR MIND?",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyTextMuted,
                    modifier = Modifier.semantics { heading() }
                )
                TidyChipRow {
                    FeedbackCategory.entries.forEach { item ->
                        val selected = category == item
                        TidyFilterChip(
                            selected = selected,
                            onClick = {
                                haptics.tick()
                                category = item
                            },
                            label = item.label,
                            leadingIcon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("feedback_cat_${item.name}")
                        )
                    }
                }

                // 2) Parent Wishlist Quick-Tags
                Text(
                    text = "POPULAR PARENT REQUESTS (OPTIONAL)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyTextMuted,
                    modifier = Modifier.semantics { heading() }
                )
                TidyChipRow {
                    PARENT_WISHLIST_TOPICS.forEachIndexed { idx, topic ->
                        val picked = topic in selectedTopics
                        TidyFilterChip(
                            selected = picked,
                            onClick = {
                                haptics.tick()
                                selectedTopics = if (picked) selectedTopics - topic else selectedTopics + topic
                            },
                            label = topic,
                            leadingIcon = if (picked) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("feedback_topic_$idx")
                        )
                    }
                }

                // 3) Free-text Parent Note
                TidyTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = "Your Idea or Feedback",
                    placeholder = "e.g., Would love alternating weekday rotas or a quick sibling bonus button...",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_message_input")
                )

                // 4) Opt-In Non-Personal Diagnostics Toggle
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TidyCanvas,
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Include app & Android version",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep
                            )
                            Text(
                                text = "$diagnosticsPreview · Zero family or child data",
                                style = MaterialTheme.typography.bodySmall,
                                color = TidyTextSecondary
                            )
                        }
                        Switch(
                            checked = includeDiagnostics,
                            onCheckedChange = {
                                haptics.tick()
                                includeDiagnostics = it
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TidyCardWhite,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("feedback_diagnostics_switch")
                        )
                    }
                }

                // Secondary Copy Snippet Utility
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        val subject = ParentFeedbackFormatter.buildSubject(category)
                        val body = ParentFeedbackFormatter.buildBody(
                            category = category,
                            selectedTopics = selectedTopics,
                            message = message,
                            includeDiagnostics = includeDiagnostics
                        )
                        copyToClipboard("$subject\n\n$body")
                        onFeedbackNotice("Feedback copied for ${ParentFeedbackFormatter.SUPPORT_EMAIL}.")
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TidyOutlineSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("feedback_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = TidyNavyDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Copy Feedback Text",
                        color = TidyNavyDeep,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.tick()
                    launchEmailOrFallback()
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("feedback_send_email_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open in Email App", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("feedback_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Compact Household Settings card giving parents a permanent home for submitting
 * feature requests, bug reports, and household improvement ideas.
 */
@Composable
fun ParentFeedbackSettingsCard(
    onOpenFeedbackSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTidyHaptics()
    TidyCard(modifier = modifier.testTag("settings_feedback_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TidySectionHeader(
                title = "Feedback & Feature Ideas",
                subtitle = "Suggest features or report issues directly to the TidyPay team",
                icon = Icons.Rounded.Feedback,
                iconTint = StatusPurpleText,
                iconBg = StatusPurpleContainer
            )
            OutlinedButton(
                onClick = {
                    haptics.tick()
                    onOpenFeedbackSheet()
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, TidyPrimaryText.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_parent_feedback_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = TidyPrimaryText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Share Feature Idea or Feedback",
                    color = TidyPrimaryText,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
