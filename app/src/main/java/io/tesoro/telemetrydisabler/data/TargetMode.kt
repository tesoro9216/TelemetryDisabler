package io.tesoro.telemetrydisabler.data

enum class TargetMode(val wire: String) {
    SPOOF("SPOOF"),
    BLOCK("BLOCK"),
    HIDE("HIDE"),
    OFF("OFF");

    companion object {
        fun fromWire(value: String?): TargetMode = when (value) {
            "SPOOF", "BLOCK", "HIDE", "OFF" -> entries.first { it.wire == value }
            "OBSERVE" -> OFF
            else -> OFF
        }
    }
}