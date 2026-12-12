package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ImportInputPolicyTest : FunSpec({
    test("preserves case for wsh descriptors") {
        ImportInputPolicy.preservesCase(
            "wsh(sortedmulti(2,[f441d223/48'/0'/0'/2']xpub6Dhj/LETTERS/<0;1>/*))",
        ) shouldBe true
    }

    test("preserves case for bare extended public keys") {
        ImportInputPolicy.preservesCase("xpub6DhjhWLRWiF2HzazTmL6YUJg3ZKsBM7tMcrHmCsYU8H8") shouldBe true
    }

    test("preserves case for origin-prefixed keys") {
        ImportInputPolicy.preservesCase("[f441d223/48'/0'/0'/2']xpub6Dhj") shouldBe true
    }

    test("preserves case for json exports") {
        ImportInputPolicy.preservesCase("""{"xfp":"f441d223","xpub":"xpub6Dhj"}""") shouldBe true
    }

    test("preserves case for single-key and taproot descriptors") {
        ImportInputPolicy.preservesCase("wpkh([f441d223/84'/0'/0']xpub6Dhj/0/*)") shouldBe true
        ImportInputPolicy.preservesCase("tr(xpub6Dhj/0/*)") shouldBe true
    }

    test("preserves case for wrapped descriptors pasted with leading space") {
        ImportInputPolicy.preservesCase("   wsh(multi(1,xpub6Dhj/0/*))") shouldBe true
    }

    test("lowercases seed phrases") {
        ImportInputPolicy.preservesCase("Abandon ability able about above absent absorb abstract absurd abuse access accident") shouldBe false
    }

    test("leaves wif keys and addresses alone") {
        ImportInputPolicy.preservesCase("L1aW4aubDFB7yfras2S1mN3bqg9nwySY8nkoLmJebSLD5BWv3ENZ") shouldBe false
        ImportInputPolicy.preservesCase("bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq") shouldBe false
    }

    test("treats blank input as seed-like") {
        ImportInputPolicy.preservesCase("   ") shouldBe false
    }
})
