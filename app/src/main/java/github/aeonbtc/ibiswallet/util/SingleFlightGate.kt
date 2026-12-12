package github.aeonbtc.ibiswallet.util

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Admits one operation at a time. A caller that finds the gate taken is turned away
 * instead of queued, which is what a payment confirm needs: a second tap on Confirm
 * must be dropped, not replayed once the first send finishes.
 */
class SingleFlightGate {
    private val taken = AtomicBoolean(false)

    /** True when the caller now owns the gate and must call [release] exactly once. */
    fun tryAcquire(): Boolean = taken.compareAndSet(false, true)

    fun release() {
        taken.set(false)
    }

    val isTaken: Boolean
        get() = taken.get()
}
