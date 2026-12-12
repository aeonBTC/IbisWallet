package github.aeonbtc.ibiswallet.data.model

/**
 * Outcome of the "Test connection" action in the electrum server dialogs.
 *
 * [Failure.detail] carries transport/protocol text (socket or JSON-RPC error),
 * never app copy - the UI localizes the surrounding status line.
 */
sealed interface ServerConnectionTest {
    /**
     * The server answered the Electrum version handshake.
     *
     * [version] and [blockHeight] are null when the server is reachable but its
     * TLS certificate still needs approval; that approval happens in the normal
     * connect flow.
     */
    data class Success(
        val version: String?,
        val blockHeight: Int? = null,
        val certificatePending: Boolean = false,
    ) : ServerConnectionTest

    data class Failure(
        val detail: String?,
        val kind: Kind = Kind.TRANSPORT,
    ) : ServerConnectionTest {
        enum class Kind {
            /** Dial, TLS or Electrum protocol failure. */
            TRANSPORT,

            /** Stored TLS fingerprint does not match the presented certificate. */
            CERTIFICATE_MISMATCH,

            /** Tor is required for this server but did not become ready. */
            TOR_UNAVAILABLE,
        }
    }
}
