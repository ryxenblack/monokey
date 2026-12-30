package dev.kbd01.ime.engine

/**
 * Instant one-tap transforms for the Selection-Aware Transform Strip + OTP detector
 * for Ephemeral Clipboard auto-expiry.
 */
enum class SelectionTransform(val label: String) {
    UPPER("UPPER"),
    LOWER("lower"),
    TITLE("Title"),
    CODE("`code`"),
    QUOTE("\"quote\""),
    WRAP("(wrap)"),
    STRIP_SPACES("STRIP SPACES"),
}

object TextTransforms {
    private val otpRegex = Regex("""(?<!\d)\d{4,8}(?!\d)""")
    private val otpKeywords = listOf("otp", "code", "verify", "verification", "pin", "passcode", "2fa")

    fun apply(selected: String, transform: SelectionTransform): String {
        return when (transform) {
            SelectionTransform.UPPER -> selected.uppercase()
            SelectionTransform.LOWER -> selected.lowercase()
            SelectionTransform.TITLE -> toTitleCase(selected)
            SelectionTransform.CODE -> "`$selected`"
            SelectionTransform.QUOTE -> "\"$selected\""
            SelectionTransform.WRAP -> "($selected)"
            SelectionTransform.STRIP_SPACES -> selected.replace(Regex("""[ \t]+"""), " ").trim()
        }
    }

    fun selectionStatsLabel(selected: String): String {
        val chars = selected.length
        val words = if (selected.isBlank()) 0 else selected.trim().split(Regex("\\s+")).size
        return "${chars}C · ${words}W"
    }

    /**
     * Detects likely 4-8 digit OTP codes (either standalone numeric code or short message with OTP keywords).
     */
    fun looksLikeOtp(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 160) return false
        if (trimmed.matches(Regex("""\d{4,8}"""))) return true
        val lower = trimmed.lowercase()
        return otpKeywords.any { lower.contains(it) } && otpRegex.containsMatchIn(trimmed)
    }

    private fun toTitleCase(input: String): String {
        val sb = StringBuilder(input.length)
        var capNext = true
        for (ch in input) {
            if (ch.isWhitespace() || ch == '-' || ch == '_') {
                sb.append(ch)
                capNext = true
            } else if (capNext) {
                sb.append(ch.uppercaseChar())
                capNext = false
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }
}
