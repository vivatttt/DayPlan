package ru.dayplan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** A translucent tint, a specular rim and a short shadow for floating controls. */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val fill = remember(dark) {
        Brush.verticalGradient(
            if (dark) listOf(Color(0xE636373D), Color(0xDD26272D), Color(0xE6323339))
            else listOf(Color(0xF8FFFFFF), Color(0xCEF9F9FC), Color(0xEDFFFFFF)),
        )
    }
    val edge = remember(dark) {
        Brush.linearGradient(
            if (dark) listOf(Color(0x65FFFFFF), Color(0x12FFFFFF), Color(0x3CFFFFFF))
            else listOf(Color.White, Color(0x29828391), Color(0xB3FFFFFF)),
        )
    }
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Row(
            modifier = modifier
                .heightIn(min = 48.dp)
                .shadow(6.dp, CircleShape, clip = false, spotColor = Color(0x4026263F))
                .clip(CircleShape)
                .background(fill)
                .border(0.8.dp, edge, CircleShape),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
