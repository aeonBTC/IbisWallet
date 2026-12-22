package github.aeonbtc.ibiswallet.data.payjoin

import github.aeonbtc.ibiswallet.data.model.BitcoinTxSource
import github.aeonbtc.ibiswallet.service.ConnectivityKeepAliveSnapshot
import github.aeonbtc.ibiswallet.ui.screens.parseBip21Uri
import github.aeonbtc.ibiswallet.util.BackupJsonAdapters
import github.aeonbtc.ibiswallet.util.BitcoinSendPreparationState
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.buildSingleBitcoinSendPreparationKey
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import github.aeonbtc.ibiswallet.util.resolveSendRoute
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.IOException

class PayjoinSupportTest : FunSpec({
    val sampleV2Uri =
        "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.0005&pjos=0&pj=HTTPS://PAYJO.IN/EUQKYLU92GC6U%23RK1QFWVXS2LQ2VD4T6DUMQ0F4RZQ5NL9GM0EFWVHJZ9L796L20Z7SL3J+OH1QYP87E2AVMDKXDTU6R25WCPQ5ZUF02XHNPA65JMD8ZA2W4YRQN6UUWG+EX10T57UE"

    context("PayjoinUriParser") {
        test("preserves plus separators in BIP77 v2 pj endpoint") {
            val parsed = PayjoinUriParser.parse(sampleV2Uri)
            parsed?.pjEndpoint?.contains("+OH1") shouldBe true
        }

        test("extracts exact satoshi amount from BIP21 Payjoin URI") {
            val parsed = PayjoinUriParser.parse(sampleV2Uri)
            parsed?.amountSats shouldBe 50_000L
        }

        test("detects req-pj as required Payjoin") {
            val uri =
                "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?req-pj=https://payjo.in/TXJCGKTKXLUUZ%23EX1WKV8CEC"
            val parsed = PayjoinUriParser.parse(uri)
            parsed?.payjoinRequired shouldBe true
        }

        test("rejects duplicate pj and req-pj parameters") {
            val tampered =
                "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?pj=https://payjo.in/A&req-pj=https://payjo.in/B"
            shouldThrow<IllegalArgumentException> {
                PayjoinUriParser.parse(tampered)
            }
        }

        test("drops cleartext clearnet pj endpoints") {
            val cleartext =
                "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.001&pj=http://payjo.in/ABC"
            val parsed = PayjoinUriParser.parse(cleartext)
            parsed?.hasPayjoin shouldBe false
        }

        test("updates amountSats without corrupting pj parameters") {
            val updated = PayjoinUriParser.withAmountSats(sampleV2Uri, 125_000UL)
            val reparsed = PayjoinUriParser.parse(updated)
            reparsed?.amountSats shouldBe 125_000L
        }

        test("SendScreen parseBip21Uri retains raw Payjoin URI") {
            val parsed = parseBip21Uri(sampleV2Uri)
            parsed.payjoinUri shouldBe sampleV2Uri
        }

        test("blank req-pj still marks payjoinRequired true per BIP21") {
            val blankReq = "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.001&req-pj="
            val parsed = PayjoinUriParser.parse(blankReq)
            parsed?.payjoinRequired shouldBe true
        }

        test("cleartext req-pj marks payjoinRequired true while dropping unsafe endpoint") {
            val unsafeReq = "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?req-pj=http://payjo.in/ABC"
            val parsed = PayjoinUriParser.parse(unsafeReq)
            (parsed?.payjoinRequired == true && parsed.hasPayjoin == false) shouldBe true
        }

        test("withAmountSats round-trips whole BTC amounts without scientific notation") {
            val updated = PayjoinUriParser.withAmountSats(sampleV2Uri, 1_000_000_000UL)
            val reparsed = PayjoinUriParser.parse(updated)
            reparsed?.amountSats shouldBe 1_000_000_000L
        }

        test("toPayjoinKitUri normalizes req-pj to pj for payjoin-ffi while preserving fragment") {
            val reqUri =
                "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?req-pj=HTTPS://PAYJO.IN/EUQKYLU92GC6U%23RK1Q+OH1Q+EX1Q"
            val converted = PayjoinUriParser.toPayjoinKitUri(reqUri, 50_000UL)
            val reparsed = PayjoinUriParser.parse(converted)
            converted.contains("&pj=HTTPS://") shouldBe true
            converted.contains("req-pj=") shouldBe false
            reparsed?.amountSats shouldBe 50_000L
            reparsed?.pjEndpoint?.contains("+OH1Q") shouldBe true
        }
    }

    context("PayjoinEndpointValidator") {
        test("accepts valid HTTPS clearnet endpoint") {
            PayjoinEndpointValidator.validateEndpoint("https://payjo.in/")?.normalizedUrl shouldBe "https://payjo.in"
        }

        test("rejects cleartext HTTP clearnet endpoint") {
            PayjoinEndpointValidator.validateEndpoint("http://payjo.in") shouldBe null
        }

        test("accepts HTTP onion endpoint") {
            val onion = "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/"
            PayjoinEndpointValidator.validateEndpoint(onion)?.isOnion shouldBe true
        }

        test("rejects relay matching clearnet directory host") {
            PayjoinEndpointValidator.isRelayDistinctFromDirectory(
                relayUrl = "https://payjo.in",
                directoryUrl = "https://payjo.in",
            ) shouldBe false
        }

        test("accepts distinct relay and directory hosts") {
            PayjoinEndpointValidator.isRelayDistinctFromDirectory(
                relayUrl = "https://pj.benalleng.com",
                directoryUrl = "https://payjo.in",
            ) shouldBe true
        }
    }

    context("Metadata & keep-alive policy") {
        test("BitcoinTxSource recognizes PAYJOIN case-insensitively") {
            BitcoinTxSource.isPayjoin("payjoin") shouldBe true
        }

        test("ConnectivityKeepAliveSnapshot stays active for unlocked Payjoin session when enabled") {
            val snapshot =
                ConnectivityKeepAliveSnapshot(
                    foregroundConnectivityEnabled = true,
                    appInForeground = false,
                    payjoinActive = true,
                    payjoinUsesTor = true,
                )
            snapshot.shouldRunForegroundService shouldBe true
        }

        test("resolveSendRoute populates SendScreenDraft payjoinUri for BIP77 URI") {
            val route =
                resolveSendRoute(
                    input = sampleV2Uri,
                    layer1UseSats = true,
                    layer2UseSats = true,
                    isLiquidAvailable = false,
                )
            route.draft.payjoinUri shouldBe sampleV2Uri
        }

        test("BackupJsonAdapters.Bitcoin round-trips PAYJOIN transaction source") {
            val json =
                BackupJsonAdapters.Bitcoin.metadataToJson(
                    transactionSources = mapOf("abc123" to BitcoinTxSource.PAYJOIN),
                    swapDetails = emptyMap(),
                )
            val restored = BackupJsonAdapters.Bitcoin.transactionSourcesFromMetadata(json)
            restored["abc123"] shouldBe BitcoinTxSource.PAYJOIN
        }

        test("Silent Payment URI with req-pj preserves payjoinRequired for SendScreen gating") {
            val spAddr =
                "sp1qqgste7k9hx0qftg6qmwlkqtwuy6cycyavzmzj85c6qdfhjdpdjtdgqjuexzk6murw56suy3e0rd2cgqvycxttddwsvgxe2usfpxumr70xc9pkqwv"
            val route =
                resolveSendRoute(
                    input = "bitcoin:$spAddr?amount=0.001&req-pj=https://payjo.in/TXJCGKTKXLUUZ%23EX1WKV8CEC",
                    layer1UseSats = true,
                    layer2UseSats = true,
                    isLiquidAvailable = false,
                )
            route.draft.payjoinRequired shouldBe true
        }

        test("buildSingleBitcoinSendPreparationKey separates Silent Payment UTXO exclusion") {
            val state =
                BitcoinSendPreparationState(
                    walletId = "w1",
                    balanceSats = 100_000UL,
                    pendingIncomingSats = 0UL,
                    pendingOutgoingSats = 0UL,
                    transactionCount = 1,
                    spendUnconfirmed = true,
                )
            val normalKey =
                buildSingleBitcoinSendPreparationKey(
                    state = state,
                    recipientAddress = "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
                    amountSats = 50_000UL,
                    feeRateSatPerVb = 2.0,
                    selectedOutpoints = emptyList(),
                    isMaxSend = false,
                    excludeSilentPaymentUtxos = false,
                )
            val payjoinKey =
                buildSingleBitcoinSendPreparationKey(
                    state = state,
                    recipientAddress = "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
                    amountSats = 50_000UL,
                    feeRateSatPerVb = 2.0,
                    selectedOutpoints = emptyList(),
                    isMaxSend = false,
                    excludeSilentPaymentUtxos = true,
                )
            normalKey shouldNotBe payjoinKey
        }

        test("parseSendRecipient rejects duplicate pj and req-pj instead of downgrading to plain Bitcoin") {
            val tampered =
                "bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.001&pj=https://payjo.in/A&req-pj=https://payjo.in/B"
            parseSendRecipient(tampered).shouldBeInstanceOf<ParsedSendRecipient.Unknown>()
        }

        test("PayjoinHttpClient fails closed when Tor readiness gate fails on onion request") {
            var gateCalled = false
            val client =
                PayjoinHttpClient(
                    ensureTorReady = {
                        gateCalled = true
                        throw IOException("Tor connection timed out")
                    },
                )
            val onionReq =
                org.payjoindevkit.Request(
                    url = "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/ohttp",
                    contentType = "message/ohttp-req",
                    body = byteArrayOf(1, 2, 3),
                )
            shouldThrow<IOException> {
                client.postOhttpRequest(onionReq, useTor = false)
            }
            gateCalled shouldBe true
        }

        test("default OHTTP relays are distinct from default Payjoin directories") {
            for (dir in PayjoinDefaults.DEFAULT_DIRECTORIES) {
                PayjoinDefaults.DEFAULT_OHTTP_RELAYS.any { relay ->
                    PayjoinEndpointValidator.isRelayDistinctFromDirectory(relay, dir)
                } shouldBe true
            }
        }

        test("default directories are the listed mailrooms and exclude the retiring payjo.in hosts") {
            PayjoinDefaults.DEFAULT_DIRECTORIES shouldBe
                listOf(
                    "https://pj.bobspacebkk.com",
                    "https://pj.pow.plan-b.foundation",
                    "https://payjoin.lab.vinteum.org",
                    "https://payjoin.achow101.com",
                    "https://pj.bullbitcoin.com",
                )
            PayjoinDefaults.DEFAULT_OHTTP_RELAYS shouldContainAll
                PayjoinDefaults.DEFAULT_DIRECTORIES
            PayjoinDefaults.DEFAULT_DIRECTORIES.none { it.contains("payjo.in") } shouldBe true
        }
    }
})
