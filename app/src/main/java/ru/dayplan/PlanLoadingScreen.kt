package ru.dayplan

import android.animation.ValueAnimator
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun PlanLoadingScreen(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.plan_loading_description)
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .progressSemantics().semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val mark = Modifier.size(120.dp)
        if (!ValueAnimator.areAnimatorsEnabled()) {
            StillMark(mark)
            return@Box
        }
        val phase = rememberInfiniteTransition(label = "Liquid metal").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing)),
            label = "Light position",
        )
        if (Build.VERSION.SDK_INT >= 33) {
            LiquidMark(phase, mark)
        } else {
            ReflectiveMark(phase, mark)
        }
    }
}

@RequiresApi(33)
@Composable
private fun LiquidMark(phase: State<Float>, modifier: Modifier) {
    val resources = LocalContext.current.resources
    val shader = remember(resources) { createMetalShader(resources) }
    if (shader == null) {
        ReflectiveMark(phase, modifier)
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier) {
        // Read time in the draw phase so the screen never recomposes per frame.
        shader.setFloatUniform("side", size.width)
        shader.setFloatUniform("phase", phase.value)
        drawRect(brush)
    }
}

@RequiresApi(33)
private fun createMetalShader(resources: Resources): RuntimeShader? = try {
    val source = resources.openRawResource(R.raw.plan_loading_metal).bufferedReader().use { it.readText() }
    val relief = BitmapFactory.decodeResource(resources, R.drawable.plan_loading_relief)
    val clamp = Shader.TileMode.CLAMP
    RuntimeShader(source).apply {
        setFloatUniform("textureSize", relief.width.toFloat())
        setInputBuffer("relief", BitmapShader(relief, clamp, clamp).apply {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        })
    }
} catch (_: IllegalArgumentException) {
    // Keep the same mark on devices whose SkSL compiler rejects the shader.
    null
}

@Composable
private fun ReflectiveMark(phase: State<Float>, modifier: Modifier) {
    val colors = remember { listOf(Color.Transparent, Color.White.copy(alpha = .58f), Color.Transparent) }
    StillMark(
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val x = ((phase.value * 2f) % 1f * 1.8f - .55f) * size.width
                drawRect(
                    brush = Brush.linearGradient(
                        colors,
                        start = Offset(x, size.height * .5f),
                        end = Offset(x + size.width * .4f, size.height * .65f),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            },
    )
}

@Composable
private fun StillMark(modifier: Modifier) {
    Image(painterResource(R.drawable.plan_loading_logo), contentDescription = null, modifier = modifier)
}
