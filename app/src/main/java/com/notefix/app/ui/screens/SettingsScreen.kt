package com.notefix.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Subscript
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.notefix.app.R
import com.notefix.app.engine.FixOptions
import com.notefix.app.engine.OutputMode
import com.notefix.app.ui.theme.LocalNoteFixColors

@Composable
fun SettingsScreen(
    options: FixOptions,
    themeTransitionFromCenter: Boolean,
    onChangeOptions: (FixOptions) -> Unit,
    onToggleTransitionFromCenter: (Boolean) -> Unit,
    onResetOptions: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val resetMessage = stringResource(R.string.snackbar_options_reset)

    val isDefault = options.outputMode == OutputMode.UNICODE &&
        options.convertScripts &&
        options.stripCitations &&
        options.formatTables &&
        options.preserveBoldItalic

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = cs.onBackground,
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.output_format_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val modes = listOf(
                        OutputMode.UNICODE to R.string.output_unicode_short,
                        OutputMode.RICHTEXT to R.string.output_richtext_short,
                        OutputMode.MARKDOWN to R.string.output_markdown_short,
                    )
                    modes.forEach { (mode, labelRes) ->
                        val selected = options.outputMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) cs.primaryContainer else cs.surface,
                            border = BorderStroke(1.dp, if (selected) cs.primary else cs.outline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onChangeOptions(options.copy(outputMode = mode)) },
                                )
                                .testTag("opt_mode_${mode.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_conversion),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outline),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingToggleRow(
                            icon = Icons.Outlined.Subscript,
                            title = stringResource(R.string.option_scripts),
                            description = stringResource(R.string.option_scripts_desc),
                            checked = options.convertScripts,
                            testTag = "opt_scripts",
                            onToggle = {
                                onChangeOptions(options.copy(convertScripts = !options.convertScripts))
                            },
                        )
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.CleaningServices,
                            title = stringResource(R.string.option_citations),
                            description = stringResource(R.string.option_citations_desc),
                            checked = options.stripCitations,
                            testTag = "opt_citations",
                            onToggle = {
                                onChangeOptions(options.copy(stripCitations = !options.stripCitations))
                            },
                        )
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.TableChart,
                            title = stringResource(R.string.option_tables),
                            description = stringResource(R.string.option_tables_desc),
                            checked = options.formatTables,
                            testTag = "opt_tables",
                            onToggle = {
                                onChangeOptions(options.copy(formatTables = !options.formatTables))
                            },
                        )
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.FormatBold,
                            title = stringResource(R.string.option_bold_italic),
                            description = stringResource(R.string.option_bold_italic_desc),
                            checked = options.preserveBoldItalic,
                            testTag = "opt_bold_italic",
                            onToggle = {
                                onChangeOptions(options.copy(preserveBoldItalic = !options.preserveBoldItalic))
                            },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_appearance),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outline),
                ) {
                    SettingToggleRow(
                        icon = Icons.Outlined.CenterFocusWeak,
                        title = stringResource(R.string.settings_transition_center),
                        description = stringResource(R.string.settings_transition_center_desc),
                        checked = themeTransitionFromCenter,
                        testTag = "opt_transition_center",
                        onToggle = {
                            onToggleTransitionFromCenter(!themeTransitionFromCenter)
                        },
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onResetOptions()
                        onShowMessage(resetMessage)
                    },
                    enabled = !isDefault,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (!isDefault) cs.outline else colors.borderSubtle,
                    ),
                    modifier = Modifier.testTag("reset_options_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.reset_sample_options),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Text(
                    text = stringResource(R.string.footer_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (checked) cs.primary else colors.textMuted,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary,
                checkedBorderColor = cs.primary,
                uncheckedThumbColor = cs.onSurfaceVariant,
                uncheckedTrackColor = cs.surfaceVariant,
                uncheckedBorderColor = cs.outline,
            ),
        )
    }
}
