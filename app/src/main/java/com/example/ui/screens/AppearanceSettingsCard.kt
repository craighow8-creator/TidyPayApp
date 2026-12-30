package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.TidyCard
import com.example.ui.components.TidySectionHeader
import com.example.ui.components.TidySwitch
import com.example.ui.components.rememberTidyHaptics
import com.example.ui.theme.StatusPurpleContainer
import com.example.ui.theme.StatusPurpleText
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidySurfaceSubtle
import com.example.ui.theme.TidyTextSecondary

/**
 * Compact Admin HQ Settings card letting parents follow the system theme or override to Light/Dark.
 */
@Composable
fun AppearanceSettingsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberTidyHaptics()
    val currentMode by TidyPayAppearancePreferences.observe(context).collectAsStateWithLifecycle()
    val showLeaderboard by TidyPayAppearancePreferences.observeShowSiblingLeaderboard(context).collectAsStateWithLifecycle()

    TidyCard(
        modifier = modifier.testTag("appearance_settings_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TidySectionHeader(
                title = stringResource(R.string.appearance_card_title),
                subtitle = stringResource(R.string.appearance_card_subtitle),
                icon = Icons.Rounded.Palette,
                iconTint = StatusPurpleText,
                iconBg = StatusPurpleContainer
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TidySurfaceSubtle,
                border = BorderStroke(1.dp, TidyOutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppearanceModePill(
                        label = stringResource(R.string.appearance_mode_system),
                        icon = Icons.Rounded.BrightnessAuto,
                        isSelected = currentMode == ThemeMode.SYSTEM,
                        testTag = "appearance_mode_system",
                        onClick = {
                            if (currentMode != ThemeMode.SYSTEM) {
                                haptics.tick()
                                TidyPayAppearancePreferences.setThemeMode(context, ThemeMode.SYSTEM)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppearanceModePill(
                        label = stringResource(R.string.appearance_mode_light),
                        icon = Icons.Rounded.LightMode,
                        isSelected = currentMode == ThemeMode.LIGHT,
                        testTag = "appearance_mode_light",
                        onClick = {
                            if (currentMode != ThemeMode.LIGHT) {
                                haptics.tick()
                                TidyPayAppearancePreferences.setThemeMode(context, ThemeMode.LIGHT)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppearanceModePill(
                        label = stringResource(R.string.appearance_mode_dark),
                        icon = Icons.Rounded.DarkMode,
                        isSelected = currentMode == ThemeMode.DARK,
                        testTag = "appearance_mode_dark",
                        onClick = {
                            if (currentMode != ThemeMode.DARK) {
                                haptics.tick()
                                TidyPayAppearancePreferences.setThemeMode(context, ThemeMode.DARK)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Family Jobs Leaderboard",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Show a weekly sibling earnings board on Home",
                        style = MaterialTheme.typography.bodySmall,
                        color = TidyTextSecondary
                    )
                }
                TidySwitch(
                    checked = showLeaderboard,
                    onCheckedChange = { next ->
                        haptics.tick()
                        TidyPayAppearancePreferences.setShowSiblingLeaderboard(context, next)
                    },
                    modifier = Modifier.testTag("appearance_sibling_leaderboard_switch")
                )
            }
        }
    }
}

@Composable
private fun AppearanceModePill(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else TidyCardWhite,
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        border = if (isSelected) null else BorderStroke(1.dp, TidyOutlineSubtle.copy(alpha = 0.7f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                selected = isSelected
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else TidyTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else TidyTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
