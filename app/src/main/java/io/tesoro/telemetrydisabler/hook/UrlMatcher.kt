package io.tesoro.telemetrydisabler.hook

import java.net.URI
import java.net.URL

object UrlMatcher {
    private const val CARRIER_HOST = "dm.wo.com.cn"

    fun hostOf(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return (runCatching { URI(url).host }
            .getOrNull()
            ?: runCatching { URL(url).host }.getOrNull()).lowercaseOrNull()
    }

    fun isCarrierUrl(url: String?): Boolean = isCarrierHost(hostOf(url))

    fun isCarrierHost(host: String?): Boolean =
        host?.equals(CARRIER_HOST, ignoreCase = true) == true

    private fun String?.lowercaseOrNull(): String? = this?.lowercase()
}
