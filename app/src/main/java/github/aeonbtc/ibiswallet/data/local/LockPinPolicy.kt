package github.aeonbtc.ibiswallet.data.local

/**
 * Pure decision logic for one lock-screen PIN entry.
 *
 * [SecureStorage.verifyLockPin] supplies the three side-effect-free probe
 * results (each probe always costs one PBKDF2 derivation, dummy included)
 * and this policy picks the outcome. Priority mirrors the historical lock
 * screen: real, then duress, then wipe; an active lockout overrides every
 * match so locked-out, wrong, and decoy entries stay indistinguishable.
 * PINs are required to differ at setup time, so the priority only matters
 * for inconsistent legacy data.
 */
internal object LockPinPolicy {
    enum class Decision {
        REAL,
        DURESS,
        WIPE,
        WRONG,
        LOCKED_OUT,
    }

    fun decide(
        lockedOut: Boolean,
        allowRealPin: Boolean,
        allowDuressPin: Boolean,
        matchesReal: Boolean,
        matchesDuress: Boolean,
        matchesWipe: Boolean,
    ): Decision =
        when {
            lockedOut -> Decision.LOCKED_OUT
            allowRealPin && matchesReal -> Decision.REAL
            allowDuressPin && matchesDuress -> Decision.DURESS
            matchesWipe -> Decision.WIPE
            else -> Decision.WRONG
        }
}
