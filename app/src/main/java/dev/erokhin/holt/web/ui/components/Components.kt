package dev.erokhin.holt.web.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.Clip
import dev.erokhin.holt.web.util.hostOf

/**
 * Content tile the remote can select (the "outline" focus style): when focused it grows,
 * gets an accent border and a soft shadow.
 */
@Composable
fun FocusBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    color: Color = C.Surface,
    focusedColor: Color = C.Surface2,
    enabled: Boolean = true,
    grow: Boolean = true,
    focusScale: Float = 1.04f,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = if (focused && grow) focusScale else 1f
                scaleX = s
                scaleY = s
            }
            .then(if (focused && grow) Modifier.shadow(10.dp, shape) else Modifier)
            .border(if (focused) 2.dp else 0.dp, if (focused) C.Accent else Color.Transparent, shape)
            .clip(shape)
            .background(if (focused) focusedColor else color)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        content(focused)
    }
}

/**
 * An item or card in a list (the sections and choices in Settings, the menu, quick history), in
 * the TV list-item way: [color] at rest (grey when [active], the open or chosen one); focused,
 * filled with the accent and a little bigger; pressed (OK held), back to its size. [content] gets
 * whether it is lit (focused), to use [C.OnAccent] for its text and icons then.
 */
@Composable
fun AccentBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(13.dp),
    color: Color = Color.Transparent,
    active: Boolean = false,
    enabled: Boolean = true,
    focusScale: Float = 1.04f,
    content: @Composable (lit: Boolean) -> Unit,
) {
    FillBox(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = if (active) ActiveColor else color,
        focusedColor = C.Accent,
        enabled = enabled,
        focusScale = focusScale,
    ) { focused -> content(focused) }
}

/** The open or chosen item at rest, without the focus: grey. */
val ActiveColor: Color get() = C.Muted.copy(alpha = 0.4f)

/**
 * Control the remote can select (the "fill" focus style): when focused it fills with the accent
 * and grows by [focusScale]; while OK is held it shrinks back to its normal size.
 * Use [C.content] for text and icons inside.
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun FillBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    color: Color = C.Control,
    focusedColor: Color = C.Accent,
    enabled: Boolean = true,
    focusScale: Float = 1.03f,
    onLongClick: (() -> Unit)? = null,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = if (focused && !pressed) focusScale else 1f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(if (focused) focusedColor else color)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
    ) {
        content(focused)
    }
}

/**
 * Pill-shaped button with an icon and a label. [large] is the home screen size (40dp high).
 * [primary]: accent text at rest; the accent fill is kept for the focus alone, so a primary
 * button never looks focused when it isn't.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    large: Boolean = false,
) {
    FillBox(
        onClick = onClick,
        modifier = modifier.then(if (large) Modifier.height(40.dp) else Modifier),
        color = C.Control,
        focusedColor = C.Accent,
        enabled = enabled,
        focusScale = if (large) 1.06f else 1.04f,
    ) { focused ->
        Row(
            modifier = Modifier
                .then(if (large) Modifier.fillMaxHeight() else Modifier)
                .padding(horizontal = 14.dp, vertical = if (large) 0.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = when {
                primary && enabled && !focused -> C.Accent
                else -> C.content(focused, enabled)
            }
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (large) 18.dp else 14.dp))
                Box(Modifier.size(if (large) 8.dp else 6.dp))
            }
            Text(
                text,
                color = tint,
                fontSize = if (large) 14.sp else 12.sp,
                fontWeight = if (large) FontWeight.Medium else FontWeight.SemiBold,
            )
        }
    }
}

/** Round icon button. */
@Composable
fun IconCircle(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = C.Text,
    size: Dp = 30.dp,
) {
    FillBox(onClick = onClick, modifier = modifier.size(size), focusScale = 1.1f) { focused ->
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (focused) C.OnAccent else tint, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** A colored square with the site's first letter, in place of a favicon. */
@Composable
fun Monogram(url: String, size: Dp = 28.dp) {
    val host = hostOf(url)
    val letter = host.removePrefix("www.").firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val bg = C.monogram(host)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = C.onColor(bg), fontSize = (size.value * 0.46f).sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun SectionTitle(text: String, icon: ImageVector? = null, iconTint: Color = C.Text2) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
            Box(Modifier.size(6.dp))
        }
        Text(text, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** Remote key hint at the bottom of a screen: "**Ok** — open". */
@Composable
fun KeyHint(key: String, action: String) {
    Text(buildHint(key, action), style = TextStyle(fontSize = 14.sp, color = C.Text2, fontFamily = C.Font))
}

private fun buildHint(key: String, action: String) =
    androidx.compose.ui.text.buildAnnotatedString {
        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
        append(key)
        pop()
        append(" — ")
        append(action)
    }

/**
 * Text field for the remote: moving focus onto it does NOT open the keyboard.
 * OK starts typing; Enter / Go on the keyboard submits right away.
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Go,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    color: Color = C.Field,
    /** A thin border when not focused (an outlined field). */
    outline: Color = Color.Transparent,
    /**
     * Focused but not typing: filled with the accent and a little bigger, like the list items
     * around it (Settings, History); the accent border then only while typing.
     */
    fillFocus: Boolean = false,
) {
    var editing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var returnFocus by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var hadFocus by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var menu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var heldOk by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val fieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val displayFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val interaction = remember { MutableInteractionSource() }
    val displayFocused by interaction.collectIsFocusedAsState()
    val highlighted = editing || displayFocused
    val lit = fillFocus && displayFocused && !editing

    val context = androidx.compose.ui.platform.LocalContext.current

    fun paste(text: String) {
        onValueChange(text)
        hadFocus = false
        editing = true
    }

    fun submit() {
        onSubmit()
        keyboard?.hide()
        returnFocus = true
        editing = false
    }

    Box(modifier) {
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = if (lit) 1.02f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(if (lit) C.Accent else color)
            .border(
                if (lit) 0.dp else if (highlighted) 2.dp else 1.dp,
                if (lit) Color.Transparent else if (highlighted) C.Accent else outline,
                shape,
            )
            .padding(start = 14.dp, end = if (trailing != null) 6.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Box(Modifier.size(9.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (editing) {
                androidx.compose.foundation.text.BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    // The weight around it (medium in Settings), like the placeholder's.
                    textStyle = TextStyle(color = C.Text, fontSize = fontSize, fontFamily = C.Font, fontWeight = androidx.compose.material3.LocalTextStyle.current.fontWeight),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(C.Accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onGo = { submit() }, onDone = { submit() }, onSearch = { submit() }, onSend = { submit() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus)
                        .onPreviewKeyEvent { e ->
                            if (e.key == Key.DirectionCenter && e.type == KeyEventType.KeyDown && e.nativeKeyEvent.isLongPress) {
                                heldOk = true
                                menu = true
                                return@onPreviewKeyEvent true
                            }
                            if (e.key == Key.DirectionCenter && e.type == KeyEventType.KeyUp && heldOk) {
                                heldOk = false
                                return@onPreviewKeyEvent true
                            }
                            val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                            if (enter && e.type == KeyEventType.KeyUp && !menu) submit()
                            enter
                        }
                        .onFocusChanged {
                            // Leaving the field (e.g. Back closed the keyboard and focus moved) ends editing.
                            if (it.isFocused) hadFocus = true
                            else if (hadFocus && editing && !returnFocus) {
                                hadFocus = false
                                editing = false
                            }
                        },
                )
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    runCatching { fieldFocus.requestFocus() }
                    keyboard?.show()
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(displayFocus)
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            // Hold OK for the same menu as a right click.
                            onLongClick = { menu = true },
                        ) {
                            hadFocus = false
                            editing = true
                        }
                        .padding(vertical = 6.dp),
                ) {
                    Text(
                        value.ifEmpty { placeholder },
                        color = when {
                            lit -> if (value.isEmpty()) C.OnAccent.copy(alpha = 0.7f) else C.OnAccent
                            value.isEmpty() -> C.Muted
                            else -> C.Text
                        },
                        fontSize = fontSize,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (returnFocus) {
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        runCatching { displayFocus.requestFocus() }
                        returnFocus = false
                    }
                }
            }
        }
        if (trailing != null) {
            Box(Modifier.size(6.dp))
            trailing()
        }
    }
        if (menu) {
            val text = Clip.text(context)?.trim()?.takeIf { it.isNotEmpty() }
            Popup(
                alignment = Alignment.TopStart,
                onDismissRequest = { menu = false },
                properties = PopupProperties(focusable = true),
            ) {
                val menuFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    runCatching { menuFocus.requestFocus() }
                }
                AccentBox(
                    onClick = {
                        menu = false
                        if (text != null) paste(text)
                    },
                    modifier = Modifier.padding(top = 36.dp).focusRequester(menuFocus),
                    shape = RoundedCornerShape(10.dp),
                    color = C.Panel,
                ) { lit ->
                    Text(
                        androidx.compose.ui.res.stringResource(
                            if (text != null) dev.erokhin.holt.web.R.string.context_menu_paste else dev.erokhin.holt.web.R.string.page_clipboard_empty_short,
                        ),
                        color = if (lit) C.OnAccent else if (text != null) C.Text else C.Muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
