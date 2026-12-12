package github.aeonbtc.ibiswallet.tor

import java.net.Socket

/**
 * Close a socket on a teardown path without letting the close itself throw.
 *
 * Both Esplora relays carried an identical private copy. `CachingElectrumProxy` keeps its
 * own private overloads because it also handles `ServerSocket`.
 */
internal fun closeQuietly(socket: Socket?) {
    runCatching { socket?.close() }
}
