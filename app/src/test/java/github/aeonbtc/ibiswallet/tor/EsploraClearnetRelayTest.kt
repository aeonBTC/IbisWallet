package github.aeonbtc.ibiswallet.tor

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

class EsploraClearnetRelayTest : FunSpec({

    test("parses default Second Esplora") {
        val target = EsploraClearnetRelay.parse("https://mempool.second.tech/api")
        target shouldNotBe null
        target!!.host shouldBe "mempool.second.tech"
        target.port shouldBe 443
        target.useTls shouldBe true
        target.pathPrefix shouldBe "/api"
        target.loopback shouldBe false
    }

    test("parses custom port and path") {
        val target = EsploraClearnetRelay.parse("http://esplora.example:3000/api/")
        target shouldNotBe null
        target!!.port shouldBe 3000
        target.useTls shouldBe false
        target.pathPrefix shouldBe "/api"
    }

    test("rewrites Host to a valid header line") {
        val relay = EsploraClearnetRelay("mempool.second.tech", 443, true, "/api")
        val rewritten =
            relay.rewriteHostHeader(
                "GET /api/blocks/tip/hash HTTP/1.1\r\nHost: 127.0.0.1:5000\r\n\r\n",
                "mempool.second.tech",
            )
        rewritten shouldContain "Host: mempool.second.tech\r\n"
        rewritten shouldNotContain "Host - "
    }

    test("inserts Host when the client sent none") {
        val relay = EsploraClearnetRelay("rbitcoin.space", 443, true, "/api")
        val rewritten =
            relay.rewriteHostHeader(
                "GET /api/blocks/tip/hash HTTP/1.1\r\n\r\n",
                "rbitcoin.space",
            )
        rewritten shouldContain "Host: rbitcoin.space"
    }

    test("skips onion and loopback") {
        EsploraClearnetRelay.parse(
            "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/api",
        ) shouldBe null
        EsploraClearnetRelay.fromUrl("http://127.0.0.1:3002/api") shouldBe null
    }
})
