package dev.erokhin.holt.web.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.ui.theme.*

/**
 * A dialog over the screen: what's behind is dimmed and taps don't reach it, and the remote stays
 * inside (the arrows can't move the focus out). [outer] goes on the dimmed screen, [modifier] on
 * the card after its [width].
 */
@Composable
fun DialogCard(
    width: Dp,
    modifier: Modifier = Modifier,
    outer: Modifier = Modifier,
    spacing: Dp = 4.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { } }
            .then(outer),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .width(width)
                .then(modifier)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

/** A row of a menu or panel over the page (the menu, the long-press menu, the site panel): its icon and what it does. */
@Composable
fun PanelRow(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // A wide row grows less.
    AccentBox(onClick = onClick, modifier = modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(10.dp), focusScale = 1.02f) { lit ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = C.ink(lit, C.Text2), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = C.ink(lit), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
