package com.notefix.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notefix.app.R
import com.notefix.app.data.ClipboardHelper
import com.notefix.app.engine.NotePresets
import com.notefix.app.engine.OutputMode
import com.notefix.app.ui.NoteFixUiState
import com.notefix.app.ui.OutputViewMode
import com.notefix.app.ui.components.NotePreview
import com.notefix.app.ui.theme.JetBrainsMonoFamily
import com.notefix.app.ui.theme.LocalNoteFixColors
import kotlinx.coroutines.delay

@Composable
fun ConverterScreen(
    state: NoteFixUiState,
    onChangeInput: (String) -> Unit,
    onClearInput: () -> Unit,
    onSelectOutputMode: (OutputMode) -> Unit,
    onSelectOutputViewMode: (OutputViewMode) -> Unit,
    onOpenEditor: () -> Unit,
    onOpenExportStudio: () -> Unit,
    onSaveToNotes: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    var plainCopied by remember { mutableStateOf(false) }

    LaunchedEffect(plainCopied) {
        if (plainCopied) {
            delay(1800)
            plainCopied = false
        }
    }

    val emptyClipboardMsg = stringResource(R.string.snackbar_nothing_to_paste)
    val totalFixes = remember(state.result.stats) {
        val s = state.result.stats
        s.formulasFixed + s.greekConverted + s.symbolsConverted + s.tablesFormatted + s.citationsRemoved
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Refined Hero intro with status pill
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (state.hasContent && totalFixes > 0) colors.successContainer else colors.accentContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (state.hasContent && totalFixes > 0) Icons.Outlined.AutoAwesome else Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (state.hasContent && totalFixes > 0) colors.success else colors.onAccentContainer,
                    )
                    Text(
                        text = if (state.hasContent && totalFixes > 0) {
                            "$totalFixes ${if (totalFixes == 1) "fix" else "fixes"} applied"
                        } else {
                            "Offline · On-device engine"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (state.hasContent && totalFixes > 0) colors.success else colors.onAccentContainer,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onBackground,
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Responsive workspace: stacked on Compact, 2-column side-by-side on Medium/Expanded
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 760.dp

            val inputPane: @Composable (Modifier) -> Unit = { paneMod ->
                InputEditorPane(
                    rawInput = state.rawInput,
                    lineCount = state.lineCount,
                    hasContent = state.hasContent,
                    onChangeInput = onChangeInput,
                    onPaste = {
                        val pasted = ClipboardHelper.readPlainText(context)
                        if (!pasted.isNullOrEmpty()) {
                            onChangeInput(pasted)
                        } else {
                            onShowMessage(emptyClipboardMsg)
                        }
                    },
                    onClear = onClearInput,
                    modifier = paneMod,
                )
            }

            val outputPane: @Composable (Modifier) -> Unit = { paneMod ->
                OutputViewerPane(
                    state = state,
                    plainCopied = plainCopied,
                    onSelectViewMode = onSelectOutputViewMode,
                    onSelectOutputMode = onSelectOutputMode,
                    onCopyPlain = {
                        val text = when {
                            state.outputViewMode == OutputViewMode.SOURCE && state.options.outputMode == OutputMode.RICHTEXT -> {
                                state.result.html
                            }
                            state.options.outputMode == OutputMode.MARKDOWN -> {
                                state.result.markdown
                            }
                            else -> {
                                state.result.plainText
                            }
                        }
                        if (ClipboardHelper.copyPlainText(context, text, "NoteFix Note")) {
                            plainCopied = true
                        }
                    },
                    onOpenEditor = onOpenEditor,
                    onOpenExportStudio = onOpenExportStudio,
                    onSaveToNotes = onSaveToNotes,
                    onTrySample = onChangeInput,
                    modifier = paneMod,
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    inputPane(Modifier.weight(1f))
                    outputPane(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    inputPane(Modifier.fillMaxWidth())
                    outputPane(Modifier.fillMaxWidth())
                }
            }
        }

        // Sleek metric pills stats bar
        StatsBar(state = state)

        Spacer(modifier = Modifier.height(2.dp))

        // Subtle footer
        Text(
            text = stringResource(R.string.footer_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun InputEditorPane(
    rawInput: String,
    lineCount: Int,
    hasContent: Boolean,
    onChangeInput: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val shape = RoundedCornerShape(16.dp)
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) cs.primary else cs.outline,
        animationSpec = tween(180),
        label = "input_border",
    )

    Surface(
        modifier = modifier,
        shape = shape,
        color = cs.surface,
        shadowElevation = if (isFocused) 4.dp else 1.dp,
        border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Pane header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerSurface)
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colors.onAccentContainer,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = stringResource(R.string.raw_note_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasContent) {
                            Text(
                                text = "$lineCount ${if (lineCount == 1) "line" else "lines"} · ${rawInput.length} chars",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontSize = 10.5.sp,
                                ),
                                color = colors.textMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Surface(
                        onClick = onPaste,
                        shape = RoundedCornerShape(9.dp),
                        color = cs.surfaceVariant,
                        border = BorderStroke(1.dp, cs.outline),
                        modifier = Modifier.testTag("paste_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = cs.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.paste_label),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClear,
                        enabled = hasContent,
                        modifier = Modifier.testTag("clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.clear_label),
                            modifier = Modifier.size(18.dp),
                            tint = if (hasContent) cs.onSurfaceVariant else colors.textMuted.copy(alpha = 0.38f),
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            // Monospace editor field
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                BasicTextField(
                    value = rawInput,
                    onValueChange = onChangeInput,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 168.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("raw_note_input"),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 20.5.sp,
                        color = colors.textBody,
                    ),
                    cursorBrush = SolidColor(cs.primary),
                    decorationBox = { innerTextField ->
                        if (rawInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.input_placeholder),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 20.5.sp,
                                    color = colors.textMuted,
                                ),
                            )
                        }
                        innerTextField()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputViewerPane(
    state: NoteFixUiState,
    plainCopied: Boolean,
    onSelectViewMode: (OutputViewMode) -> Unit,
    onSelectOutputMode: (OutputMode) -> Unit,
    onCopyPlain: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenExportStudio: () -> Unit,
    onSaveToNotes: () -> Unit,
    onTrySample: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val shape = RoundedCornerShape(16.dp)
    val isPreview = state.outputViewMode == OutputViewMode.PREVIEW
    val isPlain = !isPreview && state.options.outputMode == OutputMode.UNICODE
    val isHtml = !isPreview && state.options.outputMode == OutputMode.RICHTEXT
    val isMd = !isPreview && state.options.outputMode == OutputMode.MARKDOWN

    Surface(
        modifier = modifier,
        shape = shape,
        color = cs.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Pane header with icon badge + segmented toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerSurface)
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (state.hasContent) colors.successContainer else cs.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (state.hasContent) colors.success else colors.textMuted,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceVariant)
                            .padding(3.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ViewToggleChip(
                            label = stringResource(R.string.preview_label),
                            selected = isPreview,
                            testTag = "view_preview",
                            onClick = { onSelectViewMode(OutputViewMode.PREVIEW) },
                        )
                        ViewToggleChip(
                            label = stringResource(R.string.source_plain_label),
                            selected = isPlain,
                            testTag = "output_mode_unicode",
                            onClick = {
                                onSelectOutputMode(OutputMode.UNICODE)
                                onSelectViewMode(OutputViewMode.SOURCE)
                            },
                        )
                        ViewToggleChip(
                            label = stringResource(R.string.source_html_label),
                            selected = isHtml,
                            testTag = "output_mode_richtext",
                            onClick = {
                                onSelectOutputMode(OutputMode.RICHTEXT)
                                onSelectViewMode(OutputViewMode.SOURCE)
                            },
                        )
                        ViewToggleChip(
                            label = stringResource(R.string.output_markdown_short),
                            selected = isMd,
                            testTag = "output_mode_markdown",
                            onClick = {
                                onSelectOutputMode(OutputMode.MARKDOWN)
                                onSelectViewMode(OutputViewMode.SOURCE)
                            },
                        )
                    }
                }

                IconButton(
                    onClick = onCopyPlain,
                    enabled = state.hasContent,
                    modifier = Modifier.testTag("copy_plain_button"),
                ) {
                    Icon(
                        imageVector = if (plainCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.copy_plain),
                        modifier = Modifier.size(18.dp),
                        tint = when {
                            plainCopied -> colors.success
                            state.hasContent -> cs.onSurfaceVariant
                            else -> colors.textMuted.copy(alpha = 0.38f)
                        },
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            if (state.hasContent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.headerSurface.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onOpenEditor,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, cs.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("open_editor_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = cs.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_edit_blocks),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onOpenExportStudio,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentContainer,
                            contentColor = colors.onAccentContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("open_export_studio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_export_studio),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = onSaveToNotes,
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, cs.outline),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("save_to_notes_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = stringResource(R.string.save_to_notes_cd),
                                modifier = Modifier.size(19.dp),
                                tint = cs.primary,
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
            }

            // Output body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
                    .padding(16.dp)
                    .testTag("fixed_note_output"),
            ) {
                if (!state.hasContent) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(colors.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                                tint = colors.onAccentContainer,
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_output_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.empty_output_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                textAlign = TextAlign.Center,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CapabilityChip(icon = Icons.Outlined.Functions, label = "LaTeX")
                            CapabilityChip(icon = Icons.Outlined.TableChart, label = "Tables")
                            CapabilityChip(icon = Icons.Outlined.CleaningServices, label = "Citations")
                        }

                        Button(
                            onClick = {
                                val sample = NotePresets.ALL.firstOrNull()?.content
                                if (!sample.isNullOrBlank()) {
                                    onTrySample(sample)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentContainer,
                                contentColor = colors.onAccentContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("try_sample_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_try_sample),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = state.outputViewMode,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "output_view_transition",
                    ) { mode ->
                        if (mode == OutputViewMode.PREVIEW) {
                            NotePreview(blocks = state.result.blocks)
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = state.sourceText,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 19.5.sp,
                                            color = colors.textBody,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityChip(
    icon: ImageVector,
    label: String,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = cs.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = colors.textMuted,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ViewToggleChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val activeShape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(activeShape)
            .background(if (selected) colors.segmentActive else Color.Transparent)
            .then(
                if (selected) Modifier.border(0.75.dp, cs.outline, activeShape) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsBar(state: NoteFixUiState) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val stats = state.result.stats
    val chips = remember(stats) {
        buildList {
            if (stats.formulasFixed > 0) {
                add(Triple(Icons.Outlined.Functions, "${stats.formulasFixed}", if (stats.formulasFixed == 1) "formula" else "formulas"))
            }
            if (stats.greekConverted > 0) {
                add(Triple(Icons.Outlined.AutoAwesome, "${stats.greekConverted}", "Greek"))
            }
            if (stats.symbolsConverted > 0) {
                add(Triple(Icons.Outlined.Code, "${stats.symbolsConverted}", if (stats.symbolsConverted == 1) "symbol" else "symbols"))
            }
            if (stats.tablesFormatted > 0) {
                add(Triple(Icons.Outlined.TableChart, "${stats.tablesFormatted}", if (stats.tablesFormatted == 1) "table" else "tables"))
            }
            if (stats.citationsRemoved > 0) {
                add(Triple(Icons.Outlined.CleaningServices, "${stats.citationsRemoved}", if (stats.citationsRemoved == 1) "citation" else "citations"))
            }
        }
    }

    val modeHint = when (state.options.outputMode) {
        OutputMode.UNICODE -> stringResource(R.string.hint_unicode)
        OutputMode.RICHTEXT -> stringResource(R.string.hint_richtext)
        OutputMode.MARKDOWN -> stringResource(R.string.hint_markdown)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.hasContent && chips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chips.forEach { (icon, count, label) ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, cs.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = cs.primary,
                            )
                            Text(
                                text = "$count $label",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = cs.onSurface,
                            )
                        }
                    }
                }
            }
            Text(
                text = modeHint,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        } else {
            Text(
                text = if (state.hasContent) stringResource(R.string.stats_no_latex) else stringResource(R.string.stats_local_hint),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }
    }
}
