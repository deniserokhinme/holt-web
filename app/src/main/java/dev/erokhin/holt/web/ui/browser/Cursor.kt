package dev.erokhin.holt.web.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CursorLayer(app: HoltApp) {
    val cursor = app.cursor
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            now = SystemClock.uptimeMillis()
        }
    }
    val idle = now - cursor.lastActivity > 4000
    val alpha by animateFloatAsState(if (idle || cursor.scrollMode) 0f else 1f, label = "cursor")

    Box(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val radius = with(density) { (if (cursor.pressed) 13.dp else 10.dp).toPx() }
        val ringColor = if (cursor.pressed) C.Accent else Color.White
        Canvas(Modifier.fillMaxSize().alpha(alpha)) {
            val c = Offset(cursor.x, cursor.y)
            drawCircle(Color.Black.copy(alpha = 0.55f), radius + 2.5f, c, style = Stroke(width = 3f))
            drawCircle(ringColor.copy(alpha = 0.35f), radius, c)
            drawCircle(ringColor, radius, c, style = Stroke(width = with(density) { 1.5.dp.toPx() }))
            drawCircle(Color.White, with(density) { 1.5.dp.toPx() }, c)
            if (cursor.pressed) drawCircle(C.Accent.copy(alpha = 0.22f), radius + with(density) { 4.dp.toPx() }, c)
        }

        val edgeNear = cursor.x > cursor.pageRect.right - with(density) { 40.dp.toPx() }
        if (!app.browser.fullScreen) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = if (edgeNear) 9.dp else 5.dp, height = 120.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                    .background(Color.Black.copy(alpha = if (edgeNear) 0.7f else 0.35f)),
            )
        }

        if (cursor.selecting) {
            Text(
                "Selecting text \u00B7 move the cursor to extend \u00B7 OK when done \u00B7 Back cancels",
                color = C.OnAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Accent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else if (cursor.scrollMode) {
            // Only shown when scroll mode was turned on with an assigned button.
            Text(
                "Scroll mode \u00B7 arrows scroll \u00B7 OK returns to the cursor",
                color = C.Text2, fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Bg.copy(alpha = 0.9f))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
            )
        } else if (!app.browser.fullScreen && !idle) {
            if (edgeNear && !cursor.scrollMode) {
                Text(
                    "Press ▶ again for history & likes",
                    color = C.Text2,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(C.Bg.copy(alpha = 0.9f))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                )
            }
        }
    }
}
