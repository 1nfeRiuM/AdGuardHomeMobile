package com.infer.adguardhome.ui.oneui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.anim.folmeSpring

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneUiSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = OneUiTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = Modifier.panelEntrance(),
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = colors.card.copy(alpha = 0.97f),
        scrimColor = Color.Black.copy(alpha = if (colors.isDark) 0.54f else 0.32f),
        content = content,
    )
}

@Composable
internal fun Modifier.panelEntrance(): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, folmeSpring(0.95f, 0.35f)) }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        scaleX = 0.95f + 0.05f * progress.value
        scaleY = scaleX
    }
}
