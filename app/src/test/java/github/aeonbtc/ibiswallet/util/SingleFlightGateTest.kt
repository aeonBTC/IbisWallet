package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class SingleFlightGateTest : StringSpec({
    "first caller acquires the gate" {
        SingleFlightGate().tryAcquire() shouldBe true
    }

    "second caller is rejected while the gate is held" {
        val gate = SingleFlightGate()
        gate.tryAcquire()
        gate.tryAcquire() shouldBe false
    }

    "gate can be acquired again after release" {
        val gate = SingleFlightGate()
        gate.tryAcquire()
        gate.release()
        gate.tryAcquire() shouldBe true
    }

    "gate reports taken only while held" {
        val gate = SingleFlightGate()
        gate.isTaken shouldBe false
        gate.tryAcquire()
        gate.isTaken shouldBe true
        gate.release()
        gate.isTaken shouldBe false
    }

    "exactly one of many simultaneous callers wins" {
        val gate = SingleFlightGate()
        val callers = 32
        val winners = AtomicInteger(0)
        val ready = CountDownLatch(callers)
        val go = CountDownLatch(1)
        val done = CountDownLatch(callers)
        val pool = Executors.newFixedThreadPool(callers)
        try {
            repeat(callers) {
                pool.execute {
                    ready.countDown()
                    go.await()
                    if (gate.tryAcquire()) winners.incrementAndGet()
                    done.countDown()
                }
            }
            ready.await()
            go.countDown()
            done.await()
        } finally {
            pool.shutdownNow()
        }
        winners.get() shouldBe 1
    }
})
