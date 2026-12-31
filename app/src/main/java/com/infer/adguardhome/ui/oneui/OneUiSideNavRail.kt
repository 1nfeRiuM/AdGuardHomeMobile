package com.infer.adguardhome.ui.oneui

import top.yukonga.miuix.kmp.anim.folmeSpring
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Compact One UI dock for wide, short windows; no overlay over scrolling content. */
@Composable
internal fun OneUiSideNavRail(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Box(
        modifier = modifier.width(88.dp).fillMaxHeight()
            .statusBarsPadding().navigationBarsPadding().padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxHeight().fillMaxWidth(),
            shape = RoundedCornerShape(34.dp),
            color = colors.navBarBackground,
            border = BorderStroke(0.6.dp, colors.border),
        ) {
            Column(
                Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).selectableGroup().padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(if (selected) colors.accent else colors.textSecondary, label = "railTint")
                    val bg by animateColorAsState(
                        if (selected) colors.accent.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = folmeSpring(0.95f, 0.35f),
                        label = "railPill",
                    )
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelectIndex(index) }),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 5.dp, horizontal = 1.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null,
                                tint = tint, modifier = Modifier.size(21.dp))
                            Text(item.label, style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
