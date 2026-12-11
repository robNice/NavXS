package de.robnice.navxs.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.robnice.navxs.R
import de.robnice.navxs.data.models.AppThemeMode
import de.robnice.navxs.data.models.HapticFeedbackSettings
import de.robnice.navxs.domain.HapticFeedbackPolicy
import de.robnice.navxs.ui.MainUiState
import kotlin.math.roundToInt

@Composable
fun GeneralSettingsScreen(
    modifier: Modifier = Modifier,
    state: MainUiState,
    onBurnInProtectionChange: (Boolean) -> Unit,
    onHapticFeedbackEnabledChange: (Boolean) -> Unit,
    onHapticFeedbackStrengthChange: (Int) -> Unit,
    onAppThemeModeChange: (AppThemeMode) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SettingsCard {
                Text(
                    text = stringResource(R.string.general_burn_in_section),
                    style = MaterialTheme.typography.titleMedium
                )
                SettingsDivider()
                SettingHeader(
                    title = stringResource(R.string.general_burn_in_title),
                    subtitle = stringResource(R.string.general_burn_in_description)
                ) {
                    Switch(
                        checked = state.burnInProtectionEnabled,
                        onCheckedChange = onBurnInProtectionChange
                    )
                }
            }
        }

        item {
            HapticFeedbackCard(
                settings = state.hapticFeedback,
                onEnabledChange = onHapticFeedbackEnabledChange,
                onStrengthChange = onHapticFeedbackStrengthChange
            )
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(R.string.general_appearance_section),
                    style = MaterialTheme.typography.titleMedium
                )
                SettingsDivider()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.general_color_scheme),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.general_color_scheme_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.appThemeMode == mode,
                                onClick = { onAppThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AppThemeMode.entries.size
                                ),
                                label = {
                                    Text(
                                        text = when (mode) {
                                            AppThemeMode.SYSTEM -> stringResource(R.string.general_theme_system)
                                            AppThemeMode.LIGHT -> stringResource(R.string.general_theme_light)
                                            AppThemeMode.DARK -> stringResource(R.string.general_theme_dark)
                                        },
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HapticFeedbackCard(
    settings: HapticFeedbackSettings,
    onEnabledChange: (Boolean) -> Unit,
    onStrengthChange: (Int) -> Unit
) {
    var strength by remember(settings.strengthPercent) {
        mutableFloatStateOf(settings.strengthPercent.toFloat())
    }
    val stepCount = (HapticFeedbackPolicy.MaxStrengthPercent - HapticFeedbackPolicy.MinStrengthPercent) /
        HapticFeedbackPolicy.StrengthStepPercent - 1
    SettingsCard {
        Text(
            text = stringResource(R.string.general_haptic_section),
            style = MaterialTheme.typography.titleMedium
        )
        SettingsDivider()
        SettingHeader(
            title = stringResource(R.string.general_haptic_title),
            subtitle = stringResource(R.string.general_haptic_description)
        ) {
            Switch(
                checked = settings.enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("haptic_feedback_switch")
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.general_haptic_strength),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.general_haptic_strength_value, strength.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = strength,
                onValueChange = { strength = it },
                onValueChangeFinished = { onStrengthChange(strength.roundToInt()) },
                valueRange = HapticFeedbackPolicy.MinStrengthPercent.toFloat()..
                    HapticFeedbackPolicy.MaxStrengthPercent.toFloat(),
                steps = stepCount,
                enabled = settings.enabled,
                modifier = Modifier.testTag("haptic_feedback_strength_slider")
            )
        }
    }
}
