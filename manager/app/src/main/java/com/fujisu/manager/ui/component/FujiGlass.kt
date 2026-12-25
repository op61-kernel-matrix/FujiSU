package com.fujisu.manager.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Concept A glass panel: translucent surface + hairline border so the theme
 * tint shows through from behind. Shared by the home info panel, the
 * settings card and the install screen cards.
 */
@Composable
fun fujiGlassContainer(): Color {
    val isDarkBg = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDarkBg) Color.White.copy(alpha = 0.09f)
    else Color.White.copy(alpha = 0.55f)
}

@Composable
fun fujiGlassBorder(): Color {
    val isDarkBg = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDarkBg) Color.White.copy(alpha = 0.16f)
    else Color.White.copy(alpha = 0.75f)
}

@Composable
fun FujiGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = fujiGlassContainer()),
        border = BorderStroke(1.dp, fujiGlassBorder()),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            content()
        }
    }
}
