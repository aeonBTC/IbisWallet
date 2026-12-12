package github.aeonbtc.ibiswallet.util

/**
 * Stable framing for a Layer 1 Electrum connect failure.
 *
 * [MESSAGE] is the localized "connection failed" state the UI renders. When the
 * caching proxy knows why the upstream dial failed, the transport text (an OS /
 * socket message, not app copy) is appended after [SEPARATOR] so the server card
 * can show the real cause instead of only BDK's loopback "Connection reset".
 */
object ServerConnectError {
    const val MESSAGE = "Failed to connect to server"

    private const val SEPARATOR = ": "

    /** [MESSAGE], with [detail] appended when the transport reported one. */
    fun withDetail(detail: String?): String =
        if (detail.isNullOrBlank()) MESSAGE else MESSAGE + SEPARATOR + detail.trim()

    /** Transport detail carried by [message], or null when there is none. */
    fun detailOf(message: String?): String? {
        if (message == null || !message.startsWith(MESSAGE)) return null
        val detail = message.removePrefix(MESSAGE).removePrefix(SEPARATOR).trim()
        return detail.takeIf { it.isNotEmpty() }
    }
}
