package com.shieldstream.tv.ui.touch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Fork táctil: dos botones para lo que en la tele se cambia con ◀ (−1) y ▶ (+1) sobre una fila enfocada. En la tele no
 * se compone nada.
 */
@Composable
fun TouchStepButtons(less: String, more: String, modifier: Modifier = Modifier, onStep: (Int) -> Unit) {
    if (!LocalTouchUi.current) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StepButton(less) { onStep(-1) }
        StepButton(more) { onStep(1) }
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(60.dp)
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}
