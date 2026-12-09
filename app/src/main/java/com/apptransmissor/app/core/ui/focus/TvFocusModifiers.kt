package com.apptransmissor.app.core.ui.focus

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Realce de foco para o controle remoto (D-Pad).
 *
 * Aplica escala suave + borda colorida quando o elemento está focado. Deve ser
 * combinado com um componente que já seja focável (Card/Button/ListItem com onClick
 * do androidx.tv.material3, ou Modifier.focusable()).
 */
fun Modifier.tvFocus(
    cornerRadius: Dp = 12.dp,
    focusedScale: Float = 1.06f,
    focusedBorderWidth: Dp = 3.dp,
    focusedColor: Color = Color(0xFFFF668F)
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) focusedScale else 1f,
        label = "tvFocusScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) focusedColor else Color.Transparent,
        label = "tvFocusBorder"
    )
    this
        .onFocusChanged { state -> focused = state.isFocused }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (focused) {
                Modifier.border(focusedBorderWidth, borderColor, RoundedCornerShape(cornerRadius))
            } else {
                Modifier
            }
        )
}
