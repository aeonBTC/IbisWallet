package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class MoneyBadgerMerchantQrTest : FunSpec({

    test("picknpay EMV qr keeps case and percent-encodes slashes") {
        MoneyBadgerMerchantQr.lnurlForMerchantQr(
            "00020126260008za.co.mp0110248723666427530023za.co.electrum.picknpay0122ydgKJviKSomaVw0297RaZw5303710540571.406304CE9C",
        ) shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/00020126260008za.co.mp0110248723666427530023za.co.electrum.picknpay0122ydgKJviKSomaVw0297RaZw5303710540571.406304CE9C"
        MoneyBadgerMerchantQr.lnurlForMerchantQr(
            "00020129530023ZA.CO.ELECTRUM.PICKNPAY0122RD2HAK3KTI53EC/CONFIRM520458125303710540115802ZA5916CRYPTOQRTESTSCAN6002CT63049BE2",
        ) shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/00020129530023ZA.CO.ELECTRUM.PICKNPAY0122RD2HAK3KTI53EC%2FCONFIRM520458125303710540115802ZA5916CRYPTOQRTESTSCAN6002CT63049BE2"
    }

    test("merchant urls percent-encode the whole content") {
        MoneyBadgerMerchantQr.lnurlForMerchantQr("https://za.wigroup.co/bill/415267598") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/https%3A%2F%2Fza.wigroup.co%2Fbill%2F415267598"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("http://2.zap.pe?t=6&i=40895:49955:7[34|0.00") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/http%3A%2F%2F2.zap.pe%3Ft%3D6%26i%3D40895%3A49955%3A7%5B34%7C0.00"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("https://pos.snapscan.io/qr/merchant1") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/https%3A%2F%2Fpos.snapscan.io%2Fqr%2Fmerchant1"
    }

    test("zapper special characters are preserved") {
        val qr =
            "http://5.zap.pe?t=4&i=rAT%)=o\\O'Bd2Cl!WXAE('\"=7F>)aN!<>?YJ-3ad!l+gR:Ms_d6t(?`:Msuo(3!l\"AoVg2Gq^paT]Z?Y\"98E32`WZS1,L`f!!!'g('4I;\"u.qo!!3-#/*^XK!!-%alYMQ:O@#?E!<<*\"!!-5+"
        MoneyBadgerMerchantQr.lnurlForMerchantQr(qr) shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/http%3A%2F%2F5.zap.pe%3Ft%3D4%26i%3DrAT%25%29%3Do%5CO%27Bd2Cl%21WXAE%28%27%22%3D7F%3E%29aN%21%3C%3E%3FYJ-3ad%21l%2BgR%3AMs_d6t%28%3F%60%3AMsuo%283%21l%22AoVg2Gq%5EpaT%5DZ%3FY%2298E32%60WZS1%2CL%60f%21%21%21%27g%28%274I%3B%22u.qo%21%213-%23%2F%2A%5EXK%21%21-%25alYMQ%3AO%40%23%3FE%21%3C%3C%2A%22%21%21-5%2B"
    }

    test("already-resolved cryptoqr urls are recognized without double-wrapping") {
        val snapscanUrl =
            "https://cryptoqr.net/.well-known/lnurlp/https%3A%2F%2Fpos.snapscan.io%2Fqr%2Fmerchant1"
        MoneyBadgerMerchantQr.isResolvedLnurlUrl(snapscanUrl) shouldBe true
        MoneyBadgerMerchantQr.lnurlForMerchantQr(snapscanUrl) shouldBe null

        val tenDigitUrl = "https://cryptoqr.net/.well-known/lnurlp/9876543210"
        MoneyBadgerMerchantQr.isResolvedLnurlUrl(tenDigitUrl) shouldBe true
        MoneyBadgerMerchantQr.lnurlForMerchantQr(tenDigitUrl) shouldBe null
    }

    test("reference codes extract only the matched code") {
        MoneyBadgerMerchantQr.lnurlForMerchantQr("SK-123-12345678901234567890123") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/SK-123-12345678901234567890123"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("pay SK-123-12345678901234567890123 now") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/SK-123-12345678901234567890123"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("CRSTPC-1-22-333-4444-55555") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/CRSTPC-1-22-333-4444-55555"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("ab/abcd/abcdefghijklmnopqrst") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/ab%2Fabcd%2Fabcdefghijklmnopqrst"
        MoneyBadgerMerchantQr.lnurlForMerchantQr("9876543210") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/9876543210"
        MoneyBadgerMerchantQr.lnurlForMerchantQr(" 9876543210 ") shouldBe
            "https://cryptoqr.net/.well-known/lnurlp/9876543210"
    }

    test("near misses and unknown content do not match") {
        MoneyBadgerMerchantQr.lnurlForMerchantQr("SK-123-123456789012345678901") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("CRSTPC-1-22-333-4444") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("ab/abcd/abcdefghijklmnopqrs") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("987654321") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("98765432100") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("not a payment request") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("https://example.com/pay") shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("") shouldBe null
    }

    test("over-long content beyond bech32 1023-char limit is rejected") {
        // 650 bytes yields > 1023 bech32 chars even though raw url length < 1023.
        MoneyBadgerMerchantQr.lnurlForMerchantQr("https://pos.snapscan.io/qr/" + "a".repeat(620)) shouldBe null
        MoneyBadgerMerchantQr.lnurlForMerchantQr("https://pos.snapscan.io/qr/" + "a".repeat(2000)) shouldBe null
    }

    test("encodeLnurlBech32 matches BIP-173 lnurl-rs encoding") {
        MoneyBadgerMerchantQr.encodeLnurlBech32(
            "https://service.com/api?q=3fc3645b439ce8e7f2553a69e5267081d96dcd340693afabe04be7b0ccd178df",
        ) shouldBe
            "lnurl1dp68gurn8ghj7um9wfmxjcm99e3k7mf0v9cxj0m385ekvcenxc6r2c35xvukxefcv5mkvv34x5ekzd3ev56nyd3hxqurzepexejxxepnxscrvwfnv9nxzcn9xq6xyefhvgcxxcmyxymnserxfq5fns"
    }
})
