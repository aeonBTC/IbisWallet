package github.aeonbtc.ibiswallet.data.remote

import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.json.JSONObject
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class ElectrumServerProbeTest : FunSpec({

    // Starts a one-shot loopback electrum server that answers each request line
    // with [respond]. Returns its port and a stop() that closes it.
    fun serve(respond: (JSONObject) -> String): Pair<Int, () -> Unit> {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val worker = thread {
            runCatching {
                server.accept().use { client ->
                    val reader = client.getInputStream().bufferedReader()
                    val writer = client.getOutputStream().bufferedWriter()
                    while (true) {
                        val line = reader.readLine() ?: break
                        val request = runCatching { JSONObject(line) }.getOrNull() ?: break
                        writer.write(respond(request))
                        writer.write("\n")
                        writer.flush()
                    }
                }
            }
        }
        return server.localPort to {
            runCatching { server.close() }
            worker.join(2_000)
        }
    }

    fun result(id: Int, body: String) = """{"jsonrpc":"2.0","id":$id,$body}"""

    test("reports the version and block height from a successful handshake") {
        val (port, stop) =
            serve { request ->
                when (request.optString("method")) {
                    "server.version" ->
                        result(request.optInt("id"), """"result":["Fulcrum 2.1.4","1.4"]""")
                    else ->
                        result(request.optInt("id"), """"result":{"height":812345,"hex":"00"}""")
                }
            }
        val response =
            ElectrumServerProbe.test(
                host = "127.0.0.1",
                port = port,
                useSsl = false,
                useTor = false,
                storedFingerprint = null,
            )
        stop()
        response shouldBe ServerConnectionTest.Success("Fulcrum 2.1.4", 812345)
    }

    test("reports a JSON-RPC error as the failure detail") {
        val (port, stop) =
            serve { request ->
                result(
                    request.optInt("id"),
                    """"error":{"code":-32601,"message":"unknown method"}""",
                )
            }
        val response =
            ElectrumServerProbe.test(
                host = "127.0.0.1",
                port = port,
                useSsl = false,
                useTor = false,
                storedFingerprint = null,
            )
        stop()
        response shouldBe ServerConnectionTest.Failure("unknown method")
    }

    test("reports a refused dial as a transport failure") {
        val probe = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val port = probe.localPort
        probe.close()
        val response =
            ElectrumServerProbe.test(
                host = "127.0.0.1",
                port = port,
                useSsl = false,
                useTor = false,
                storedFingerprint = null,
            )
        response.shouldBeInstanceOf<ServerConnectionTest.Failure>()
    }
})
