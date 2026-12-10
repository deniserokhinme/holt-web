package dev.erokhin.holt.web.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.ui.theme.*
import kotlinx.coroutines.delay

/** Short message at the bottom center, hidden after 3 seconds. */
@Composable
fun Toast(toasts: dev.erokhin.holt.web.state.Toaster) {
    LaunchedEffect(toasts.id) {
        if (toasts.text != null) {
            delay(3000)
            toasts.text = null
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = toasts.text != null, enter = fadeIn(), exit = fadeOut()) {
            Text(
                toasts.text ?: "",
                color = C.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(bottom = 28.dp)
                    .clip(RoundedCornerShape(50))
                    .background(C.Surface2)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}
