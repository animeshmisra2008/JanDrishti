package com.jandrishti.app.core.common

/** Indian mobile number helpers (10 digits, first digit 6-9; API accepts +91 / spaces / dashes). */
object PhoneUtils {
    private val TEN_DIGIT = Regex("^[6-9]\\d{9}$")
    const val INVALID_MESSAGE = "Enter a valid 10-digit Indian mobile number starting with 6-9."

    /**
     * Normalises free-form input to the 10-digit national number.
     * Accepts "+91 98765 43210", "098765-43210", "91 9876543210" and plain 10 digits.
     * Non-Indian inputs keep all digits so validation rejects them.
     */
    fun normalize(input: String): String {
        val raw = input.trim()
        val digits = raw.filter { it.isDigit() }
        return when {
            raw.startsWith("+") && digits.startsWith("91") && digits.length == 12 -> digits.drop(2)
            digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
            digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
            else -> digits
        }
    }

    fun isValid(input: String): Boolean = TEN_DIGIT.matches(normalize(input))

    fun errorFor(input: String): String? = if (isValid(input)) null else INVALID_MESSAGE

    /** E.164 as sent to the backend. */
    fun toE164(input: String): String = "+91" + normalize(input)

    /** Keeps only digits and caps at 10 for the national-number text field. */
    fun sanitizeTyping(raw: String): String = raw.filter { it.isDigit() }.take(10)

    fun formatDisplay(nationalNumber: String): String {
        val digits = normalize(nationalNumber)
        return if (digits.length == 10) "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
        else "+91 $digits"
    }
}
