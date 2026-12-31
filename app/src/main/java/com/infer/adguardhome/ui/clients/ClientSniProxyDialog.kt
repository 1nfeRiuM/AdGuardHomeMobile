package com.infer.adguardhome.ui.clients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.infer.adguardhome.data.api.ClientDto
import com.infer.adguardhome.data.api.ClientSniProxyRequestDto
import com.infer.adguardhome.ui.oneui.OneUiBottomDialog
import com.infer.adguardhome.ui.oneui.OneUiTextField
import com.infer.adguardhome.ui.oneui.OneUiTheme
import java.net.Inet6Address
import java.net.InetAddress

internal fun validProxyAddresses(ipv4: String, ipv6: String): Boolean {
    val v4 = ipv4.trim()
    val v6 = ipv6.trim()
    if (v4.isEmpty() && v6.isEmpty()) return false
    fun routable(ip: InetAddress) = !ip.isAnyLocalAddress && !ip.isLoopbackAddress && !ip.isMulticastAddress && !ip.isLinkLocalAddress
    if (v4.isNotEmpty()) {
        val parts = v4.split('.')
        if (parts.size != 4 || parts.any { part -> part.toIntOrNull()?.let { it in 0..255 && it.toString() == part } != true }) return false
        if (!runCatching { routable(InetAddress.getByName(v4)) }.getOrDefault(false) || v4 == "255.255.255.255") return false
    }
    if (v6.isNotEmpty() && (':' !in v6 || !v6.matches(Regex("[0-9a-fA-F:.]+")) ||
            !runCatching { val address = InetAddress.getByName(v6); address is Inet6Address && routable(address) }.getOrDefault(false))) return false
    return true
}

@Composable
internal fun ClientSniProxyDialog(client: ClientDto, enable: Boolean, editable: Boolean,
                                  onDismiss: () -> Unit, onSave: (ClientSniProxyRequestDto) -> Unit) {
    var ipv4 by remember(client.name) { mutableStateOf(client.policy?.sniProxy?.ipv4.orEmpty()) }
    var ipv6 by remember(client.name) { mutableStateOf(client.policy?.sniProxy?.ipv6.orEmpty()) }
    val valid = validProxyAddresses(ipv4, ipv6)
    OneUiBottomDialog(
        title = "SNI-прокси · ${client.name}",
        subtitle = "Временно направляет публичные A/AAAA-запросы на IP прокси. Лимиты и сохранённые правила не удаляются. Это не VPN.",
        confirmText = if (enable) "Включить" else "Сохранить IP",
        confirmEnabled = editable && valid,
        onDismiss = onDismiss,
        onConfirm = { onSave(ClientSniProxyRequestDto(client.name, enable, ipv4.trim(), ipv6.trim())) },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OneUiTextField(ipv4, { ipv4 = it }, "IPv4 прокси", placeholder = "192.0.2.10")
                OneUiTextField(ipv6, { ipv6 = it }, "IPv6 прокси (необязательно)", placeholder = "2001:db8::10")
                Text("Достаточно одного адреса. После отключения вернутся обычные DNS-ответы; DNS-кэш устройства может задержать эффект.",
                    color = OneUiTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        },
    )
}
