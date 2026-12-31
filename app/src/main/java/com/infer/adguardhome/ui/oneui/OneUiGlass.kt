package com.infer.adguardhome.ui.oneui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

// Record only the pager. The dock must never be inside its own backdrop.
class DockBackdrop(private val layer: GraphicsLayer) {
    private var origin by mutableStateOf(Offset.Zero)
    private var dock by mutableStateOf(Offset.Zero)

    fun capture(modifier: Modifier): Modifier = modifier
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }

    @Composable
    fun Glass(modifier: Modifier, tint: Color) {
        Box(modifier.onGloballyPositioned { dock = it.positionInRoot() }
            .background(tint.copy(alpha = 1f))
            .blur(22.dp)
            .drawBehind {
                val offset = origin - dock
                translate(offset.x, offset.y) { drawLayer(layer) }
            })
        Box(modifier.background(tint))
    }

    companion object {
        val supported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}
