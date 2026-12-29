package com.gabagool.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gabagool.app.ui.theme.Hairline
import com.gabagool.app.ui.theme.Ink
import com.gabagool.app.ui.theme.InkSoft
import com.gabagool.app.ui.theme.LabelPaper
import com.gabagool.app.ui.theme.Oxblood
import com.gabagool.app.ui.theme.Paper

/** Weight of the outline that every label, field and button shares. */
val OutlineWidth = 2.dp

/** The nutrition label: an outlined sheet with a headline that fills the width. */
@Composable
fun FactsLabel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LabelPaper)
            .border(OutlineWidth, Ink)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)
    ) {
        LabelHeadline(title)
        content()
    }
}

/** Sized from the space available, not the font scale: a wrapped headline would break the label. */
@Composable
private fun LabelHeadline(title: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sizeDp = (maxWidth.value / (title.length * 0.605f)).coerceIn(20f, 41f)
        val size = with(LocalDensity.current) { sizeDp.dp.toSp() }
        Text(
            text = title,
            fontSize = size,
            lineHeight = size * 1.12f,
            letterSpacing = (-1).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { heading() }
        )
    }
}

/** A smaller outlined section, for settings and forms. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LabelPaper)
            .border(OutlineWidth, Ink)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            Rule(5.dp)
        }
        content()
    }
}

@Composable
fun Rule(thickness: Dp = 1.dp, modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = thickness, color = Ink)
}

/** One line of a label: name, amount, and an optional bold figure on the right. */
@Composable
fun FactRow(
    name: String,
    amount: String,
    figure: String? = null,
    strong: Boolean = false,
    rule: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = if (strong) FontWeight.ExtraBold else FontWeight.Normal,
            modifier = Modifier.weight(0.5f)
        )
        Text(
            text = amount,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            textAlign = if (figure == null) TextAlign.End else TextAlign.Start,
            modifier = Modifier.weight(if (figure == null) 0.5f else 0.32f)
        )
        if (figure != null) {
            Text(
                text = figure,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.18f)
            )
        }
    }
    if (rule) Rule()
}

/** The headline number of a label. */
@Composable
fun BigFigure(name: String, value: String, color: Color = Ink, size: Int = 52) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = name,
            fontSize = 22.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 6.dp)
        )
        Text(
            text = value,
            fontSize = size.sp,
            lineHeight = (size + 4).sp,
            letterSpacing = (-1.5).sp,
            fontWeight = FontWeight.Black,
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Outlined input with an attached action, the way the quick-add bar works on every screen. */
@Composable
fun ActionField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionEnabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 54.dp)
            .background(LabelPaper)
            .border(OutlineWidth, Ink),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = Ink),
            cursorBrush = SolidColor(Oxblood),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = placeholder },
            decorationBox = { field ->
                Box(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 17.sp,
                            color = InkSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    field()
                }
            }
        )
        trailing?.invoke()
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .defaultMinSize(minWidth = 84.dp)
                .background(if (actionEnabled) Oxblood else Hairline)
                .border(OutlineWidth, Ink)
                .clickable(enabled = actionEnabled, role = Role.Button) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onAction()
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (actionEnabled) LabelPaper else InkSoft
            )
        }
    }
}

/** Plain text button with a full-size touch target. */
@Composable
fun TextAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Ink) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

/** Joined cells, the chosen one inked in. Used for the bottom bar, tabs and unit switches. */
@Composable
fun InkTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = true
) {
    Row(
        modifier = modifier
            .then(if (outlined) Modifier.border(OutlineWidth, Ink) else Modifier)
            .height(IntrinsicSize.Min)
            .selectableGroup()
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .background(if (active) Ink else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (active) Paper else InkSoft,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun InkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dismissKeyboard: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Button(
        onClick = {
            if (dismissKeyboard) {
                focusManager.clearFocus()
                keyboardController?.hide()
            }
            onClick()
        },
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(disabledContainerColor = Hairline, disabledContentColor = InkSoft),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        content = content
    )
}

@Composable
fun InkOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RectangleShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
        border = androidx.compose.foundation.BorderStroke(OutlineWidth, if (enabled) Ink else Hairline),
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Hosts modal overlays inside the Activity's own window so [imePadding] and [systemBarsPadding]
 * always track the real soft keyboard height without Android Dialog-window inset bugs.
 */
class OverlayHostState {
    internal val entries = mutableStateListOf<OverlayEntry>()

    internal fun add(entry: OverlayEntry) {
        entries.add(entry)
    }

    internal fun remove(entry: OverlayEntry) {
        entries.remove(entry)
    }
}

internal class OverlayEntry(
    val id: Any,
    val content: @Composable () -> Unit
)

val LocalOverlayHost = staticCompositionLocalOf<OverlayHostState?> { null }

@Composable
fun ModalOverlay(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    val host = LocalOverlayHost.current
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentContent by rememberUpdatedState(content)

    if (host == null) {
        Dialog(onDismissRequest = onDismissRequest) { content() }
        return
    }

    val entry = remember {
        OverlayEntry(id = Any()) {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            val dismiss = {
                focusManager.clearFocus()
                keyboardController?.hide()
                currentOnDismiss()
            }
            BackHandler(onBack = dismiss)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismiss
                    )
                    .systemBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                currentContent()
            }
        }
    }

    DisposableEffect(host, entry) {
        host.add(entry)
        onDispose { host.remove(entry) }
    }
}

/**
 * IME-aware modal dialog dressed as a label.
 * Hosted in the Activity window via [ModalOverlay] so the dialog shrinks strictly above the soft
 * keyboard and every field stays scrollable and auto-brought into view on IME Next.
 */
@Composable
fun LabelDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit
) {
    ModalOverlay(onDismissRequest = onDismissRequest) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RectangleShape,
            border = BorderStroke(OutlineWidth, Ink),
            color = LabelPaper,
            contentColor = Ink
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    Rule(5.dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    text()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke()
                    if (dismissButton != null) Spacer(Modifier.width(8.dp))
                    confirmButton()
                }
            }
        }
    }
}

/** Swipe left to remove. Screen readers get the same thing as a named action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToRemove(onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val currentOnRemove by rememberUpdatedState(onRemove)
    val state = rememberSwipeToDismissBoxState()
    // Not in confirmValueChange: Material may call that several times for a single swipe.
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) currentOnRemove()
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Remove") { currentOnRemove(); true })
        },
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(Oxblood)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Remove", color = LabelPaper, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        },
        content = content
    )
}

/** Ledger line used for logged food, the food list and weigh-ins. */
@Composable
fun LedgerRow(
    name: String,
    figure: String,
    onClick: (() -> Unit)?,
    detail: String? = null,
    subline: String? = null,
    clickLabel: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(Modifier.background(Paper)) {
        HorizontalDivider(color = Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = onClick) else Modifier)
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (detail != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(text = detail, fontSize = 14.sp, color = InkSoft, maxLines = 1)
                    }
                }
                if (!subline.isNullOrBlank()) {
                    Text(
                        text = subline,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        color = InkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(text = figure, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            trailing?.invoke()
        }
    }
}
