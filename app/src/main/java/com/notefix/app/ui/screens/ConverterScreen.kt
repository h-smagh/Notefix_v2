package com.notefix.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
    onShare: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    var plainCopied by remember { mutableStateOf(false) }
    var rawExpanded by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(plainCopied) {
        if (plainCopied) {
            delay(1800)
            plainCopied = false
        }
    }

    LaunchedEffect(state.hasContent) {
        if (!state.hasContent) rawExpanded = true
    }

    val emptyClipboardMsg = stringResource(R.string.snackbar_nothing_to_paste)
    val wordCount = remember(state.rawInput) {
        if (state.rawInput.isBlank()) 0 else state.rawInput.trim().split(CONVERTER_WORD_REGEX).size
    }
    val totalFixes = remember(state.result.stats) {
        val s = state.result.stats
        s.formulasFixed + s.greekConverted + s.symbolsConverted + s.tablesFormatted + s.citationsRemoved
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Clean editorial Hero intro
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (state.hasContent && totalFixes > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.successContainer,
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = colors.success,
                            )
                            Text(
                                text = "$totalFixes fixed",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colors.success,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }

        // Responsive workspace: stacked on Compact, 2-column side-by-side on Medium/Expanded
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 760.dp

            val inputPane: @Composable (Modifier) -> Unit = { paneMod ->
                InputEditorPane(
                    rawInput = state.rawInput,
                    lineCount = state.lineCount,
                    wordCount = wordCount,
                    hasContent = state.hasContent,
                    expanded = if (isWide) true else rawExpanded,
                    showCollapseToggle = !isWide && state.hasContent,
                    onToggleExpanded = { rawExpanded = !rawExpanded },
                    onChangeInput = onChangeInput,
                    onPaste = {
                        val pasted = ClipboardHelper.readPlainText(context)
                        if (!pasted.isNullOrEmpty()) {
                            onChangeInput(pasted)
                            if (!isWide) rawExpanded = false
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
                    onShare = onShare,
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    inputPane(Modifier.fillMaxWidth())
                    outputPane(Modifier.fillMaxWidth())
                }
            }
        }

        // Subtle privacy footer
        Text(
            text = stringResource(R.string.footer_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        )
    }
}

@Composable
private fun InputEditorPane(
    rawInput: String,
    lineCount: Int,
    wordCount: Int,
    hasContent: Boolean,
    expanded: Boolean,
    showCollapseToggle: Boolean,
    onToggleExpanded: () -> Unit,
    onChangeInput: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val shape = RoundedCornerShape(PANE_CORNER)
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused && expanded) cs.primary else cs.outline,
        animationSpec = tween(180),
        label = "input_border",
    )

    val previewSnippet = remember(rawInput) {
        rawInput.trim().replace(CONVERTER_WORD_REGEX, " ").take(80)
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = cs.surface,
        shadowElevation = if (isFocused && expanded) 3.dp else 1.dp,
        border = BorderStroke(if (isFocused && expanded) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Consistent 56dp upper bar matching OutputViewerPane
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PANE_HEADER_HEIGHT)
                    .background(colors.headerSurface)
                    .then(
                        if (showCollapseToggle) Modifier.clickable(onClick = onToggleExpanded) else Modifier
                    )
                    .padding(start = 14.dp, end = if (hasContent) 6.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cs.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = cs.onSurfaceVariant,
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
                                text = "$lineCount ${if (lineCount == 1) "line" else "lines"} · $wordCount ${if (wordCount == 1) "word" else "words"}",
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

                if (hasContent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Surface(
                            onClick = onPaste,
                            shape = RoundedCornerShape(9.dp),
                            color = cs.surfaceVariant,
                            modifier = Modifier.testTag("paste_button"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .padding(horizontal = 10.dp),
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
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.clear_label),
                                modifier = Modifier.size(18.dp),
                                tint = cs.onSurfaceVariant,
                            )
                        }
                        if (showCollapseToggle) {
                            IconButton(
                                onClick = onToggleExpanded,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("toggle_raw_button"),
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (expanded) "Collapse raw input" else "Expand raw input",
                                    modifier = Modifier.size(20.dp),
                                    tint = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (!expanded && hasContent) {
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                Text(
                    text = previewSnippet,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        color = colors.textMuted,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleExpanded)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(150)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
            ) {
                Column {
                    HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                min = if (rawInput.isEmpty()) PANE_EMPTY_BODY_MIN_HEIGHT else PANE_CONTENT_BODY_MIN_HEIGHT,
                                max = 520.dp,
                            )
                            .verticalScroll(rememberScrollState())
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { focusRequester.requestFocus() },
                            )
                            .padding(16.dp),
                        contentAlignment = if (rawInput.isEmpty() && !isFocused) Alignment.Center else Alignment.TopStart,
                    ) {
                        BasicTextField(
                            value = rawInput,
                            onValueChange = onChangeInput,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (rawInput.isEmpty()) PANE_EMPTY_BODY_MIN_HEIGHT - 32.dp else 140.dp)
                                .focusRequester(focusRequester)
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
                                if (rawInput.isEmpty() && isFocused) {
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

                        // Balanced centered drop-zone overlay when empty and unfocused
                        if (rawInput.isEmpty() && !isFocused) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cs.surfaceVariant)
                                        .border(1.dp, cs.outline, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = cs.onSurface,
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Paste your NotebookLM note",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "or tap anywhere to start typing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Button(
                                    onClick = onPaste,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cs.primary,
                                        contentColor = cs.onPrimary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("input_paste_cta"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = "Paste from clipboard",
                                        style = MaterialTheme.typography.labelLarge,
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
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val colors = LocalNoteFixColors.current
    val shape = RoundedCornerShape(PANE_CORNER)
    val isPreview = state.outputViewMode == OutputViewMode.PREVIEW
    val isPlain = !isPreview && state.options.outputMode == OutputMode.UNICODE
    val isHtml = !isPreview && state.options.outputMode == OutputMode.RICHTEXT
    val isMd = !isPreview && state.options.outputMode == OutputMode.MARKDOWN

    val activeOutputModeLabel = when (state.options.outputMode) {
        OutputMode.UNICODE -> stringResource(R.string.output_unicode_short)
        OutputMode.RICHTEXT -> stringResource(R.string.output_richtext_short)
        OutputMode.MARKDOWN -> stringResource(R.string.output_markdown_short)
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = cs.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Consistent 56dp upper bar matching InputEditorPane
            if (!state.hasContent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PANE_HEADER_HEIGHT)
                        .background(colors.headerSurface)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(cs.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = cs.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(R.string.fixed_note_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceVariant,
                    ) {
                        Text(
                            text = activeOutputModeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.textMuted,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PANE_HEADER_HEIGHT)
                        .background(colors.headerSurface)
                        .padding(start = 10.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceVariant)
                            .padding(3.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("output_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.share_note_cd),
                                modifier = Modifier.size(18.dp),
                                tint = cs.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onCopyPlain,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("copy_plain_button"),
                        ) {
                            Icon(
                                imageVector = if (plainCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.copy_plain),
                                modifier = Modifier.size(18.dp),
                                tint = if (plainCopied) colors.success else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            if (state.hasContent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.headerSurface.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onOpenEditor,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("open_editor_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_edit_blocks),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenExportStudio,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, cs.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("open_export_studio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = cs.onSurface,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_export_studio),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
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
                            .size(42.dp)
                            .testTag("save_to_notes_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = stringResource(R.string.save_to_notes_cd),
                                modifier = Modifier.size(19.dp),
                                tint = cs.onSurface,
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
            }

            // Output body (exact same min-height & padding as InputEditorPane when empty)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(
                        min = if (!state.hasContent) PANE_EMPTY_BODY_MIN_HEIGHT else PANE_CONTENT_BODY_MIN_HEIGHT,
                    )
                    .padding(16.dp)
                    .testTag("fixed_note_output"),
                contentAlignment = if (!state.hasContent) Alignment.Center else Alignment.TopStart,
            ) {
                if (!state.hasContent) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceVariant)
                                .border(1.dp, cs.outline, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = cs.onSurface,
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Clean output appears here",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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

            if (state.hasContent) {
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                StatsFooter(state = state)
            }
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
            .height(32.dp)
            .clip(activeShape)
            .background(if (selected) colors.segmentActive else Color.Transparent)
            .then(
                if (selected) Modifier.border(0.75.dp, cs.outline, activeShape) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp)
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

private val PANE_CORNER = 18.dp
private val PANE_HEADER_HEIGHT = 56.dp
private val PANE_EMPTY_BODY_MIN_HEIGHT = 248.dp
private val PANE_CONTENT_BODY_MIN_HEIGHT = 196.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsFooter(state: NoteFixUiState) {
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.headerSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (chips.isNotEmpty()) {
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
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = cs.onSurfaceVariant,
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
        }
        Text(
            text = if (chips.isNotEmpty()) modeHint else stringResource(R.string.stats_no_latex),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
        )
    }
}

private val CONVERTER_WORD_REGEX = Regex("\\s+")
