package com.infer.adguardhome.ui.navigation

/** Read-only navigation shortcuts; no settings can be changed by opening the palette. */
internal enum class QuickDestination(val title: String, val subtitle: String, val keywords: String) {
    DASHBOARD("Обзор", "Статистика и защита", "dashboard overview stats запросы защита"),
    QUERY_LOG("Журнал запросов", "Поиск доменов и клиентов", "query log history dns журнал"),
    FILTERS("Фильтры", "Списки, правила и перезаписи", "filters blacklist whitelist rewrite правила блокировки"),
    CLIENTS("Клиенты", "Лимиты, квоты и индивидуальные правила", "clients perclient clientid rate limit quota устройства"),
    SETTINGS("Настройки приложения", "Тема и параметры приложения", "settings app theme appearance тема"),
    SERVERS("Серверы", "Подключения и выбор сервера", "servers connection сервер"),
    GENERAL("Общие настройки сервера", "Статистика, журнал и фильтрация", "general settings retention"),
    DNS("Настройки DNS", "Апстримы, bootstrap и NXDOMAIN", "dns upstream fallback cache bootstrap nxdomain retry"),
    DHCP("DHCP", "Адреса и аренды", "dhcp leases ip"),
    TLS("Шифрование", "DoT, DoH, DoQ и сертификат", "tls ssl dot doh doq certificate сертификат");

    fun matches(query: String): Boolean =
        query.trim().split(Regex("\\s+")).all { term ->
            "$title $subtitle $keywords".contains(term, ignoreCase = true)
        }
}

