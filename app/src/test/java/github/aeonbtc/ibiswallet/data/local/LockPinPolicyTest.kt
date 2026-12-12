package github.aeonbtc.ibiswallet.data.local

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class LockPinPolicyTest : FunSpec({
    fun decide(
        lockedOut: Boolean = false,
        allowRealPin: Boolean = true,
        allowDuressPin: Boolean = true,
        matchesReal: Boolean = false,
        matchesDuress: Boolean = false,
        matchesWipe: Boolean = false,
    ) =
        LockPinPolicy.decide(
            lockedOut = lockedOut,
            allowRealPin = allowRealPin,
            allowDuressPin = allowDuressPin,
            matchesReal = matchesReal,
            matchesDuress = matchesDuress,
            matchesWipe = matchesWipe,
        )

    test("lockout overrides every PIN type") {
        decide(lockedOut = true, matchesReal = true) shouldBe LockPinPolicy.Decision.LOCKED_OUT
        decide(lockedOut = true, matchesDuress = true) shouldBe LockPinPolicy.Decision.LOCKED_OUT
        decide(lockedOut = true, matchesWipe = true) shouldBe LockPinPolicy.Decision.LOCKED_OUT
    }

    test("real PIN wins when allowed") {
        decide(matchesReal = true) shouldBe LockPinPolicy.Decision.REAL
        decide(matchesReal = true, matchesDuress = true) shouldBe LockPinPolicy.Decision.REAL
    }

    test("disallowed real PIN falls through to duress") {
        decide(
            allowRealPin = false,
            matchesReal = true,
            matchesDuress = true,
        ) shouldBe LockPinPolicy.Decision.DURESS
    }

    test("duress requires duress to be enabled") {
        decide(allowDuressPin = false, matchesDuress = true) shouldBe LockPinPolicy.Decision.WRONG
        decide(
            allowDuressPin = false,
            matchesDuress = true,
            matchesWipe = true,
        ) shouldBe LockPinPolicy.Decision.WIPE
    }

    test("wipe wins over wrong when nothing else matches") {
        decide(matchesWipe = true) shouldBe LockPinPolicy.Decision.WIPE
    }

    test("no match is wrong") {
        decide() shouldBe LockPinPolicy.Decision.WRONG
    }
})
