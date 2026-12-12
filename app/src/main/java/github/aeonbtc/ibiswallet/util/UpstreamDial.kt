package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.tor.TorManager
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket

/**
 * Opens the plain TCP (or SOCKS5 over Tor) socket to an Electrum server.
 *
 * Called by the repositories before the caching proxy starts so a failed dial
 * surfaces as a real [java.net.SocketException] / [java.net.SocketTimeoutException]
 * with the OS message ("Connection refused", "Network is unreachable", ...).
 * When the dial happened only inside the proxy, BDK saw nothing but this process
 * closing the loopback socket and reported a meaningless "Connection reset by
 * peer (os error 104)".
 *
 * The returned socket is handed to the proxy as its pre-connected bridge socket,
 * so this costs no extra round trip.
 */
object UpstreamDial {
    fun open(
        host: String,
        port: Int,
        useTor: Boolean,
        timeoutMs: Int,
    ): Socket {
        val socket =
            if (useTor) {
                Socket(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", TorManager.socksPort())))
            } else {
                Socket()
            }
        try {
            socket.soTimeout = timeoutMs
            // SOCKS5 must resolve the target remotely; direct dials may resolve locally.
            val address =
                if (useTor) {
                    InetSocketAddress.createUnresolved(host, port)
                } else {
                    InetSocketAddress(host, port)
                }
            socket.connect(address, timeoutMs)
            return socket
        } catch (e: Exception) {
            try {
                socket.close()
            } catch (_: Exception) {
            }
            throw e
        }
    }
}
