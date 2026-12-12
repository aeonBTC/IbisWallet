package github.aeonbtc.ibiswallet.ui.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class Bip39SuggestionOverlayTest : FunSpec({
    val wordlist =
        listOf(
            "abandon", "ability", "able", "about", "above", "absent",
            "absorb", "abstract", "absurd", "abuse", "access", "accident",
            "act", "action", "actor", "art", "artist", "zoo",
        )

    context("bip39Suggestions") {
        test("suggests completions for a partial word") {
            bip39Suggestions(wordlist, "ab", "ab") shouldBe
                listOf("abandon", "ability", "able", "about")
        }

        test("exact word with longer extensions suggests the extensions instead of flickering off") {
            // Typing "art" intending "artist": the exact-match word must not hide the chips.
            bip39Suggestions(wordlist, "art", "art") shouldBe listOf("artist")
            bip39Suggestions(wordlist, "act", "act") shouldBe listOf("action", "actor")
        }

        test("exact word without extensions stays quiet") {
            bip39Suggestions(wordlist, "zoo", "zoo") shouldBe emptyList()
            bip39Suggestions(wordlist, "able", "able") shouldBe emptyList()
        }

        test("mid-word cursor suggests by prefix and replaces the whole span later") {
            bip39Suggestions(wordlist, "aban", "abandxn") shouldBe listOf("abandon")
        }

        test("empty, uppercase and non-letter prefixes raise nothing") {
            bip39Suggestions(wordlist, "", "") shouldBe emptyList()
            bip39Suggestions(wordlist, "AB", "AB") shouldBe emptyList()
            bip39Suggestions(wordlist, "ab1", "ab1") shouldBe emptyList()
            bip39Suggestions(wordlist, "xpu", "xpu") shouldBe emptyList()
        }
    }
})
