package com.infer.adguardhome.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.infer.adguardhome.ui.oneui.OneUiEmptyState
import com.infer.adguardhome.ui.oneui.OneUiGroupCard
import com.infer.adguardhome.ui.oneui.OneUiListRow
import com.infer.adguardhome.ui.oneui.OneUiSearchBar
import com.infer.adguardhome.ui.oneui.OneUiTheme

private val QuickDestination.icon: ImageVector
    get() = when (this) {
        QuickDestination.DASHBOARD -> Icons.Rounded.Dashboard
        QuickDestination.QUERY_LOG -> Icons.Rounded.History
        QuickDestination.FILTERS -> Icons.Rounded.FilterAlt
        QuickDestination.CLIENTS -> Icons.Rounded.Devices
        QuickDestination.SETTINGS, QuickDestination.GENERAL -> Icons.Rounded.Settings
        QuickDestination.SERVERS, QuickDestination.DNS -> Icons.Rounded.Dns
        QuickDestination.DHCP -> Icons.Rounded.Router
        QuickDestination.TLS -> Icons.Rounded.Lock
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickActionsSheet(
    onDismiss: () -> Unit,
    onOpen: (QuickDestination) -> Unit,
) {
    val colors = OneUiTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val results = QuickDestination.entries.filter { it.matches(query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Быстрые действия", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OneUiSearchBar(query, { query = it }, "Найти раздел или настройку")
            if (results.isEmpty()) {
                OneUiEmptyState(
                    icon = Icons.Rounded.Search,
                    title = "Ничего не найдено",
                    subtitle = "Попробуйте DNS, клиенты или фильтры.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 480.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(results, key = { it.name }) { result ->
                        OneUiGroupCard(containerColor = colors.cardElevated) {
                            OneUiListRow(
                                title = result.title,
                                subtitle = result.subtitle,
                                icon = result.icon,
                                showChevron = true,
                                onClick = { onOpen(result) },
                            )
                        }
                    }
                }
            }
        }
    }
}
