package io.tesoro.telemetrydisabler.data

object LogPolicy {
    val ESSENTIAL_TYPES = setOf(
        "SPOOF",
        "BLOCK",
        "NETWORK",
"SELFTEST",
        "REDACT",
        "ERROR"
    )

    fun isEssential(type: String): Boolean = type in ESSENTIAL_TYPES
}
