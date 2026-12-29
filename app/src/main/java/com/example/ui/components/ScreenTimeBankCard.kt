package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ScreenTimeBankEngine
import com.example.data.ScreenTimeSessionState
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusAmberText
import com.example.ui.theme.StatusCoralText
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.StatusSkyContainer
import com.example.ui.theme.StatusSkyText
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyEmerald
import com.example.ui.theme.TidyEmeraldContainer
import com.example.ui.theme.TidyEmeraldOnContainer
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextMuted
import com.example.ui.theme.TidyTextPrimary
import com.example.ui.theme.TidyTextSecondary
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyTrackNeutral
import kotlinx.coroutines.delay
import com.example.ui.theme.TidyPrimaryText
import androidx.compose.foundation.shape.CircleShape

@Composable
fun ChildScreenTimeBankCard(
    child: ChildProfile,
    canEdit: Boolean,
    onStartSession: (Long, String) -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onEndSession: (Boolean) -> Unit,
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var expiredNotified by remember(child.id, child.activeScreenSessionStartedEpochMs) {
        mutableStateOf(false)
    }
    var showStartDialog by remember { mutableStateOf(false) }

    LaunchedEffect(
        child.id,
        child.activeScreenSessionStartedEpochMs,
        child.activeScreenSessionRemainingSeconds
    ) {
        nowMs = System.currentTimeMillis()
        while (child.activeScreenSessionStartedEpochMs > 0L) {
            val stateNow = ScreenTimeBankEngine.sessionState(child, nowMs)
            if (stateNow == ScreenTimeSessionState.FINISHED) {
                if (!expiredNotified) {
                    expiredNotified = true
                    onSessionExpired()
                }
                break
            }
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val haptics = rememberTidyHaptics()
    val reducedMotion = rememberReducedMotion()
    val state = ScreenTimeBankEngine.sessionState(child, nowMs)
    val remSeconds = ScreenTimeBankEngine.effectiveRemainingSeconds(child, nowMs)
    val progress = ScreenTimeBankEngine.sessionProgressFraction(child, nowMs)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "child_screen_timer_progress"
    )
    val bankLabel = ScreenTimeBankEngine.formatMinutesLabel(child.screenTimeBankMinutes)
    val heading = if (child.ageModeEnum == ChildAgeMode.EXPLORER) "Play Time Bank" else "Screen-Time Bank"

    Surface(
        shape = RoundedCornerShape(TidyTokens.CardRadius),
        color = TidyCardTranslucent,
        border = BorderStroke(1.dp, TidyTintBorder),
        shadowElevation = TidyTokens.CardElevation,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("child_screen_time_bank_card")
    ) {
        Column(
            modifier = Modifier.padding(TidyTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(StatusSkyContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = heading,
                        tint = StatusSkyText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TidyNavyDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Banked: $bankLabel",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = StatusSkyText,
                        modifier = Modifier.testTag("child_screen_bank_balance")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = when (state) {
                        ScreenTimeSessionState.RUNNING -> "Live Timer"
                        ScreenTimeSessionState.PAUSED -> "Paused"
                        ScreenTimeSessionState.FINISHED -> "Time's Up"
                        ScreenTimeSessionState.IDLE -> bankLabel
                    },
                    containerColor = when (state) {
                        ScreenTimeSessionState.RUNNING -> TidyEmeraldContainer
                        ScreenTimeSessionState.PAUSED -> StatusAmberContainer
                        ScreenTimeSessionState.FINISHED -> StatusAmberContainer
                        ScreenTimeSessionState.IDLE -> StatusPurpleContainer
                    },
                    contentColor = when (state) {
                        ScreenTimeSessionState.RUNNING -> TidyEmeraldOnContainer
                        ScreenTimeSessionState.PAUSED -> StatusAmberText
                        ScreenTimeSessionState.FINISHED -> StatusAmberText
                        ScreenTimeSessionState.IDLE -> StatusPurpleText
                    }
                )
            }

            if (state == ScreenTimeSessionState.RUNNING || state == ScreenTimeSessionState.PAUSED) {
                TidyTabularDivider()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = child.activeScreenSessionLabel.ifBlank { "Screen Time" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = TidyNavyDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = ScreenTimeBankEngine.formatCountdown(remSeconds),
                                style = MaterialTheme.typography.headlineSmall.tabular(),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (state == ScreenTimeSessionState.RUNNING) TidyEmeraldOnContainer else StatusAmberText,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("child_screen_countdown_text")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = if (state == ScreenTimeSessionState.RUNNING) TidyEmerald else StatusAmberText,
                            trackColor = TidyTrackNeutral,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state == ScreenTimeSessionState.RUNNING) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        onPauseSession()
                                    },
                                    enabled = canEdit,
                                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("child_screen_pause_btn")
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pause")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        haptics.confirm()
                                        onResumeSession()
                                    },
                                    enabled = canEdit,
                                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                    colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("child_screen_resume_btn")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resume")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics.confirm()
                                    onEndSession(true)
                                },
                                enabled = canEdit,
                                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("child_screen_end_btn")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("End & Save")
                            }
                        }
                    }
            } else {
                Button(
                    onClick = {
                        haptics.tick()
                        showStartDialog = true
                    },
                    enabled = canEdit && child.screenTimeBankMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES,
                    shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("child_screen_start_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (child.screenTimeBankMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES) {
                            "Start Timed Session"
                        } else {
                            "Earn 5m+ to Start a Timer"
                        }
                    )
                }
            }
        }
    }

    if (showStartDialog) {
        StartScreenSessionDialog(
            childName = child.name,
            availableMinutes = child.screenTimeBankMinutes,
            onDismiss = { showStartDialog = false },
            onConfirm = { mins, label ->
                showStartDialog = false
                onStartSession(mins, label)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentScreenTimeBankCard(
    children: List<ChildProfile>,
    onAdjustMinutes: (ChildProfile, Long) -> Unit,
    onStartSession: (ChildProfile, Long, String) -> Unit,
    onPauseSession: (ChildProfile) -> Unit,
    onResumeSession: (ChildProfile) -> Unit,
    onEndSession: (ChildProfile, Boolean) -> Unit,
    onSessionExpired: (ChildProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    if (children.isEmpty()) return

    val haptics = rememberTidyHaptics()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var startingForChild by remember { mutableStateOf<ChildProfile?>(null) }
    val expiredKeys = remember { mutableSetOf<String>() }

    val anyRunning = children.any { it.activeScreenSessionStartedEpochMs > 0L }
    LaunchedEffect(anyRunning, children.map { "${it.id}:${it.activeScreenSessionStartedEpochMs}" }) {
        nowMs = System.currentTimeMillis()
        while (anyRunning) {
            children.forEach { c ->
                if (c.activeScreenSessionStartedEpochMs > 0L) {
                    val key = "${c.id}:${c.activeScreenSessionStartedEpochMs}"
                    if (ScreenTimeBankEngine.sessionState(c, nowMs) == ScreenTimeSessionState.FINISHED &&
                        expiredKeys.add(key)
                    ) {
                        onSessionExpired(c)
                    }
                }
            }
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val totalBankMinutes = children.sumOf { it.screenTimeBankMinutes }

    TidyCard(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        modifier = modifier.testTag("parent_screen_time_bank_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusSkyContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = "Screen-Time Bank",
                    tint = StatusSkyText,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Screen-Time & Privilege Bank",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TidyNavyDeep,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Grant minutes, start live countdowns, or refund unused time",
                    style = MaterialTheme.typography.bodySmall,
                    color = TidyTextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = "${ScreenTimeBankEngine.formatMinutesLabel(totalBankMinutes)} total",
                containerColor = StatusSkyContainer,
                contentColor = StatusSkyText
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        children.forEachIndexed { idx, child ->
            if (idx > 0) {
                TidyTabularDivider(modifier = Modifier.padding(vertical = 12.dp))
            }
            val state = ScreenTimeBankEngine.sessionState(child, nowMs)
            val remSecs = ScreenTimeBankEngine.effectiveRemainingSeconds(child, nowMs)
            val progress = ScreenTimeBankEngine.sessionProgressFraction(child, nowMs)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChildAvatarCircle(
                        initial = child.displayInitial,
                        colorHex = child.avatarColorHex,
                        size = 32.dp,
                        childId = child.id
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = child.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TidyTextPrimary
                        )
                        Text(
                            text = "Banked: ${ScreenTimeBankEngine.formatMinutesLabel(child.screenTimeBankMinutes)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = TidyTextSecondary,
                            modifier = Modifier.testTag("parent_screen_balance_${child.id}")
                        )
                    }
                    if (state == ScreenTimeSessionState.RUNNING || state == ScreenTimeSessionState.PAUSED) {
                        StatusPill(
                            label = "${child.activeScreenSessionLabel.ifBlank { "Timer" }} · ${ScreenTimeBankEngine.formatCountdown(remSecs)}",
                            containerColor = if (state == ScreenTimeSessionState.RUNNING) TidyEmeraldContainer else StatusAmberContainer,
                            contentColor = if (state == ScreenTimeSessionState.RUNNING) TidyEmeraldOnContainer else StatusAmberText,
                            modifier = Modifier.testTag("parent_screen_timer_pill_${child.id}")
                        )
                    }
                }

                if (state == ScreenTimeSessionState.RUNNING || state == ScreenTimeSessionState.PAUSED) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (state == ScreenTimeSessionState.RUNNING) TidyEmerald else StatusAmberText,
                        trackColor = TidyTrackNeutral,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onAdjustMinutes(child, 15L)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("parent_screen_add_15_${child.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = TidyEmerald)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("15m", style = MaterialTheme.typography.labelLarge.tabular(), color = TidyEmeraldOnContainer, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onAdjustMinutes(child, 30L)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("parent_screen_add_30_${child.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = TidyEmerald)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("30m", style = MaterialTheme.typography.labelLarge.tabular(), color = TidyEmeraldOnContainer, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onAdjustMinutes(child, -15L)
                        },
                        enabled = child.screenTimeBankMinutes > 0L,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("parent_screen_sub_15_${child.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (child.screenTimeBankMinutes > 0L) StatusCoralText else TidyTextMuted
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "15m",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = if (child.screenTimeBankMinutes > 0L) StatusCoralText else TidyTextMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    when (state) {
                        ScreenTimeSessionState.RUNNING -> {
                            OutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    onPauseSession(child)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_screen_pause_${child.id}")
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pause")
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics.confirm()
                                    onEndSession(child, true)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_screen_end_${child.id}")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("End")
                            }
                        }

                        ScreenTimeSessionState.PAUSED -> {
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onResumeSession(child)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TidyEmerald, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_screen_resume_${child.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Resume")
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics.confirm()
                                    onEndSession(child, true)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_screen_end_${child.id}")
                            ) {
                                Text("Refund")
                            }
                        }

                        else -> {
                            Button(
                                onClick = {
                                    haptics.tick()
                                    startingForChild = child
                                },
                                enabled = child.screenTimeBankMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_screen_start_${child.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Start Timer")
                            }
                        }
                    }
                }
            }
        }
    }

    startingForChild?.let { child ->
        StartScreenSessionDialog(
            childName = child.name,
            availableMinutes = child.screenTimeBankMinutes,
            onDismiss = { startingForChild = null },
            onConfirm = { mins, label ->
                startingForChild = null
                onStartSession(child, mins, label)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartScreenSessionDialog(
    childName: String,
    availableMinutes: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    val presetOptions = remember(availableMinutes) {
        val base = listOf(15L, 30L, 45L, 60L).filter { it <= availableMinutes }
        buildList {
            if (availableMinutes < 15L && availableMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES) {
                add(availableMinutes)
            }
            addAll(base)
            if (availableMinutes > 0L && availableMinutes !in this && availableMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES) {
                add(availableMinutes)
            }
        }.distinct().sorted()
    }

    var selectedMinutes by remember(availableMinutes) {
        mutableLongStateOf(presetOptions.firstOrNull() ?: availableMinutes.coerceAtLeast(ScreenTimeBankEngine.MIN_SESSION_MINUTES))
    }
    var selectedLabel by remember { mutableStateOf(ScreenTimeBankEngine.DEFAULT_SESSION_LABELS.first()) }

    val dialogHaptics = rememberTidyHaptics()
    val canStart = availableMinutes >= ScreenTimeBankEngine.MIN_SESSION_MINUTES &&
        selectedMinutes in ScreenTimeBankEngine.MIN_SESSION_MINUTES..availableMinutes

    TidySheetDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = TidyPrimaryText)
        },
        title = {
            Text(
                "Start Timer for $childName",
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Available bank: ${ScreenTimeBankEngine.formatMinutesLabel(availableMinutes)}. Unused full minutes can be refunded if stopped early.",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = TidyTextSecondary
                )
                Text("Activity", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow {
                    ScreenTimeBankEngine.DEFAULT_SESSION_LABELS.forEach { preset ->
                        TidyFilterChip(
                            label = preset,
                            selected = selectedLabel == preset,
                            onClick = { selectedLabel = preset }
                        )
                    }
                }
                TidyTextField(
                    value = selectedLabel,
                    onValueChange = { selectedLabel = it },
                    label = "Privilege / Activity",
                    placeholder = "e.g., Gaming, Movie Night",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canStart) {
                                dialogHaptics.confirm()
                                onConfirm(selectedMinutes, selectedLabel.trim().ifBlank { "Screen Time" })
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("screen_session_label_input")
                )
                Text("Duration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TidyTextSecondary)
                TidyChipRow(testTag = "screen_session_duration_row") {
                    presetOptions.forEach { mins ->
                        val durLabel = if (mins == availableMinutes && mins !in listOf(15L, 30L, 45L, 60L)) {
                            "All (${ScreenTimeBankEngine.formatMinutesLabel(mins)})"
                        } else {
                            ScreenTimeBankEngine.formatMinutesLabel(mins)
                        }
                        TidyFilterChip(
                            label = durLabel,
                            selected = selectedMinutes == mins,
                            onClick = { selectedMinutes = mins },
                            modifier = Modifier.testTag("screen_session_dur_$mins")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    dialogHaptics.confirm()
                    onConfirm(selectedMinutes, selectedLabel.trim().ifBlank { "Screen Time" })
                },
                enabled = canStart,
                shape = RoundedCornerShape(TidyTokens.ButtonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("screen_session_confirm_btn")
            ) {
                Text("Start ${ScreenTimeBankEngine.formatMinutesLabel(selectedMinutes)}", style = MaterialTheme.typography.labelLarge.tabular())
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    dialogHaptics.tick()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )
}
