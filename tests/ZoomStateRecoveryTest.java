package dev.colorsetp.mistep;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Pure-JVM checks of the production ticket/ownership API; not an Android WMS test. */
public final class ZoomStateRecoveryTest {
    private static int checks;
    private static final float SCALE = .75f, Y = 100f, X = 50f;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static ZoomStateRecovery owned(Object target, Object host, String key) {
        ZoomStateRecovery state = new ZoomStateRecovery();
        state.claim(target, host, key, SCALE, Y, X);
        return state;
    }

    private static boolean owns(ZoomStateRecovery state, long ticket,
            Object target, Object host, String key) {
        return state.ownsIdentityLoss(ticket, target, host, key, SCALE, Y, X, 1f, 0f, 0f);
    }

    public static void main(String[] args) throws Exception {
        ticketThrottleAndStaleRelease();
        observationIsNotOwnership();
        bindingInvalidation();
        repairBackoffAndHardCap();
        heartbeatAndSuspendPreserveBudget();
        explicitExitAndInvalidClaim();
        concurrentTicketAdmission();
        concurrentRepairAdmission();
        leaseExpiryAndHeartbeatGeneration();
        tupleSafety();
        System.out.println("ZoomStateRecovery checks=" + checks + " passed");
    }

    private static void ticketThrottleAndStaleRelease() {
        ZoomStateRecovery state = owned(new Object(), new Object(), "lease@1");
        long first = state.acquire(1_000L);
        check(first > 0L && state.current(first), "first acquire returns a current nonzero ticket");
        check(state.acquire(1_000L) == 0L, "queued ticket deduplicates acquisition");
        state.release(0L);
        check(state.current(first), "zero release cannot clear a ticket");
        state.release(first);
        check(!state.current(first), "release clears its ticket");
        check(state.acquire(1_499L) == 0L, "acquire throttle rejects before 500ms");
        long second = state.acquire(1_500L);
        check(second > first && state.current(second), "new ticket at exact throttle boundary");
        state.release(first);
        check(state.current(second), "late release cannot clear a newer ticket");
        state.invalidate();
        check(!state.current(second), "invalidate makes the old ticket stale");
        check(state.acquire(-1L) == 0L, "negative uptime fails closed");
        check(state.acquire(1_499L) == 0L, "backwards uptime cannot bypass admission throttle");
        check(!state.current(0L), "zero is never a current ticket");
    }

    private static void observationIsNotOwnership() {
        Object target = new Object(), host = new Object();
        ZoomStateRecovery state = new ZoomStateRecovery();
        state.observe(target, host, "lease@1");
        long ticket = state.acquire(10_000L);
        check(state.boundTo(target, host, "lease@1"), "fresh observation binds identities");
        check(!owns(state, ticket, target, host, "lease@1"), "observation alone cannot own identity loss");
        check(!state.allowRepair(ticket, 10_000L), "unowned ticket cannot authorize repair");
        state.claim(target, host, "lease@1", SCALE, Y, X);
        check(owns(state, ticket, target, host, "lease@1"), "successful-write claim grants exact ownership");
        check(!owns(state, ticket, new Object(), host, "lease@1"), "foreign target denied");
        check(!owns(state, ticket, target, new Object(), "lease@1"), "foreign host denied");
        check(!owns(state, ticket, target, host, "lease@2"), "foreign lease generation denied");
        check(!state.ownsIdentityLoss(ticket, target, host, "lease@1", .7f, Y, X, 1f, 0f, 0f),
                "different requested tuple cannot borrow ownership");
        check(!state.ownsIdentityLoss(ticket, target, host, "lease@1", SCALE, Y, X, 1.2f, 0f, 0f),
                "real magnifier cannot be taken over");
        state.release(ticket);
        check(!state.allowRepair(ticket, 10_500L), "released ticket cannot spend repair budget");
    }

    private static void bindingInvalidation() {
        Object targetA = new Object(), targetB = new Object();
        Object hostA = new Object(), hostB = new Object();
        ZoomStateRecovery state = owned(targetA, hostA, "lease@1");
        long first = state.acquire(20_000L);
        state.observe(targetA, hostA, "lease@1");
        check(owns(state, first, targetA, hostA, "lease@1"), "same binding preserves ownership and ticket");
        state.observe(targetB, hostA, "lease@1");
        check(!state.current(first), "target replacement invalidates pending ticket");
        check(state.boundTo(targetB, hostA, "lease@1"), "new target binding recorded");
        check(state.acquire(20_001L) == 0L, "binding replacement does not bypass global check throttle");
        long second = state.acquire(20_500L);
        check(!owns(state, second, targetB, hostA, "lease@1"), "replacement must not inherit old ownership");
        state.claim(targetB, hostA, "lease@1", SCALE, Y, X);
        check(owns(state, second, targetB, hostA, "lease@1"), "new successful write claims new binding");
        state.observe(targetB, hostB, "lease@1");
        check(!state.current(second), "host replacement invalidates ticket");
        long third = state.acquire(21_000L);
        state.claim(targetB, hostB, "lease@1", SCALE, Y, X);
        check(owns(state, third, targetB, hostB, "lease@1"), "new host may be claimed explicitly");
        state.observe(targetB, hostB, "lease@2");
        check(!state.current(third), "lease generation replacement invalidates ticket");
        long fourth = state.acquire(21_500L);
        check(!state.allowRepair(fourth, 21_500L), "new generation is unowned until a successful write");
        state.claim(targetB, hostB, "lease@2", SCALE, Y, X);
        check(owns(state, fourth, targetB, hostB, "lease@2"), "new generation explicitly claimed");
        state.observe(null, hostB, "lease@2");
        check(!state.current(fourth), "missing target invalidates pending ticket");
        long fifth = state.acquire(22_000L);
        check(!owns(state, fifth, targetB, hostB, "lease@2"), "missing target revokes ownership");
        check(!state.allowRepair(fifth, 22_000L), "retained binding identity is not repair authority");
    }

    private static void repairBackoffAndHardCap() {
        Object target = new Object(), host = new Object();
        ZoomStateRecovery state = owned(target, host, "budget@1");
        long ticket = state.acquire(30_000L);
        check(!state.allowRepair(0L, 30_000L), "zero ticket denied");
        check(!state.allowRepair(ticket + 1L, 30_000L), "wrong ticket denied");
        check(!state.allowRepair(ticket, -1L), "negative repair uptime denied");
        check(state.allowRepair(ticket, 30_000L), "first repair admitted immediately");
        check(!state.allowRepair(ticket, 29_999L), "backwards repair clock denied");
        check(!state.allowRepair(ticket, 30_499L), "second repair waits 500ms");
        check(state.allowRepair(ticket, 30_500L), "second repair admitted at 500ms boundary");
        check(!state.allowRepair(ticket, 31_499L), "third repair waits another 1000ms");
        check(state.allowRepair(ticket, 31_500L), "third repair admitted at 1000ms boundary");
        check(!state.allowRepair(ticket, 33_500L), "fourth repair denied even after backoff");
        check(!state.allowRepair(ticket, Long.MAX_VALUE), "large clock cannot bypass hard cap");
        state.release(ticket);
        long next = state.acquire(34_000L);
        check(!state.allowRepair(next, 34_000L), "new ticket alone cannot renew spent budget");
        state.claim(target, host, "budget@2", SCALE, Y, X);
        check(!state.current(next), "new generation claim revokes previous ticket");
        long fresh = state.acquire(34_500L);
        check(state.allowRepair(fresh, 34_500L), "new generation has bounded fresh budget");
    }

    private static void heartbeatAndSuspendPreserveBudget() {
        Object target = new Object(), host = new Object();
        ZoomStateRecovery state = owned(target, host, "heartbeat@1");
        long first = state.acquire(40_000L);
        check(state.allowRepair(first, 40_000L), "heartbeat test first repair");
        state.observe(target, host, "heartbeat@1");
        state.claim(target, host, "heartbeat@1", SCALE, Y, X);
        check(state.current(first), "same binding heartbeat/claim preserve current ticket");
        check(!state.allowRepair(first, 40_001L), "same binding claim does not refund backoff");
        check(state.allowRepair(first, 40_500L), "heartbeat test second repair");
        check(state.allowRepair(first, 41_500L), "heartbeat test third repair");
        state.suspend();
        check(!state.current(first), "suspend invalidates ticket");
        long second = state.acquire(42_000L);
        check(!state.allowRepair(second, 42_000L), "suspended state cannot repair");
        state.claim(target, host, "heartbeat@1", SCALE, Y, X);
        check(owns(state, second, target, host, "heartbeat@1"), "new confirmed write can reacquire ownership");
        check(!state.allowRepair(second, 42_000L), "suspend/reclaim cannot refund same-binding budget");
        state.observe(target, null, "heartbeat@1");
        long third = state.acquire(42_500L);
        state.claim(target, host, "heartbeat@1", SCALE, Y, X);
        check(!state.allowRepair(third, 42_500L), "missing identity/reclaim cannot refund same-binding budget");
    }

    private static void explicitExitAndInvalidClaim() {
        Object target = new Object(), host = new Object();
        ZoomStateRecovery state = owned(target, host, "exit@1");
        long ticket = state.acquire(50_000L);
        state.clearOwned();
        check(!state.current(ticket), "explicit exit invalidates pending callback");
        check(!state.boundTo(target, host, "exit@1"), "explicit exit clears binding");
        check(!owns(state, ticket, target, host, "exit@1"), "explicit exit cannot resurrect ownership");
        state.claim(target, host, "exit@2", SCALE, Y, X);
        long next = state.acquire(50_500L);
        check(owns(state, next, target, host, "exit@2"), "subsequent confirmed session may own state");
        state.claim(target, host, "exit@2", 1f, 0f, 0f);
        check(!state.current(next), "identity write invalidates ownership");
        check(!state.boundTo(target, host, "exit@2"), "identity write clears binding");
        state.claim(target, host, "invalid", Float.NaN, Y, X);
        long invalid = state.acquire(51_000L);
        check(!state.allowRepair(invalid, 51_000L), "nonfinite claim grants no authority");
        state.claim(target, host, "", SCALE, Y, X);
        check(!state.boundTo(target, host, ""), "empty lease key cannot bind");
    }

    private static void concurrentTicketAdmission() throws Exception {
        ZoomStateRecovery state = owned(new Object(), new Object(), "acquire-race");
        AtomicInteger admitted = new AtomicInteger();
        AtomicLong winningTicket = new AtomicLong();
        race(() -> {
            long ticket = state.acquire(60_000L);
            if (ticket != 0L) { admitted.incrementAndGet(); winningTicket.set(ticket); }
        });
        check(admitted.get() == 1, "concurrent acquire admits exactly one ticket");
        check(state.current(winningTicket.get()), "concurrent winner owns current ticket");
    }

    private static void concurrentRepairAdmission() throws Exception {
        ZoomStateRecovery state = owned(new Object(), new Object(), "repair-race");
        long ticket = state.acquire(70_000L);
        AtomicInteger admitted = new AtomicInteger();
        race(() -> { if (state.allowRepair(ticket, 70_000L)) admitted.incrementAndGet(); });
        check(admitted.get() == 1, "concurrent repair admission spends at most one attempt at same uptime");
    }

    private static void race(Runnable operation) throws Exception {
        int workers = 16;
        CountDownLatch ready = new CountDownLatch(workers), start = new CountDownLatch(1),
                done = new CountDownLatch(workers);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < workers; i++) {
            Thread worker = new Thread(() -> {
                ready.countDown();
                try {
                    if (!start.await(3, TimeUnit.SECONDS)) throw new AssertionError("start barrier timeout");
                    operation.run();
                } catch (Throwable error) { failure.compareAndSet(null, error); }
                finally { done.countDown(); }
            }, "recovery-race-" + i);
            worker.setDaemon(true);
            threads.add(worker);
            worker.start();
        }
        check(ready.await(3, TimeUnit.SECONDS), "all workers ready");
        start.countDown();
        check(done.await(3, TimeUnit.SECONDS), "all workers complete");
        for (Thread thread : threads) thread.join(1_000L);
        check(failure.get() == null, "worker exceptions fail the parent test: " + failure.get());
    }

    private static void leaseExpiryAndHeartbeatGeneration() {
        long started = 1_000L;
        ZoomChannelState channels = new ZoomChannelState(started);
        check(channels.offer("0.75 100 50", started, started), "initial active lease accepted");
        ZoomChannelState.Request initial = channels.current(started);
        check(channels.offer("0.75 100 50", 1_100L, 1_100L), "same-state heartbeat accepted");
        ZoomChannelState.Request heartbeat = channels.current(1_100L);
        check(initial.animationKey.equals(heartbeat.animationKey), "heartbeat preserves generation key");
        Object target = new Object(), host = new Object();
        ZoomStateRecovery state = owned(target, host, heartbeat.animationKey);
        long ticket = state.acquire(1_100L);
        ZoomChannelState.Request boundary = channels.current(16_100L);
        check(boundary.command.equals("0.75 100 50"), "lease valid at exactly 15000ms");
        state.observe(target, host, boundary.animationKey);
        check(state.current(ticket), "same lease boundary preserves ticket");
        ZoomChannelState.Request expired = channels.current(16_101L);
        check(expired.command.equals("1 0 0"), "lease expires at 15001ms");
        check(!expired.animationKey.equals(boundary.animationKey), "expiry changes selected key");
        state.observe(target, host, expired.animationKey);
        check(!state.current(ticket), "expiry key invalidates pending ticket on observation");
        check(!state.allowRepair(ticket, 16_101L), "expired ticket cannot authorize repair");
        check(channels.offer("0.75 100 50", 16_102L, 16_102L), "new lease accepted after expiry");
        check(!channels.current(16_102L).animationKey.equals(heartbeat.animationKey),
                "new session after expiry receives a new generation");
    }

    private static void tupleSafety() {
        check(ZoomStateRecovery.same(.7f, 10f, 20f, .7004f, 10.49f, 20.49f), "finite tuple tolerance");
        check(!ZoomStateRecovery.same(.7f, 10f, 20f, .7006f, 10f, 20f), "scale outside tolerance differs");
        check(!ZoomStateRecovery.same(.7f, 10f, 20f, .7f, 10.5f, 20f), "offset boundary is exclusive");
        check(!ZoomStateRecovery.same(Float.NaN, 0f, 0f, 1f, 0f, 0f), "NaN tuple rejected");
        check(!ZoomStateRecovery.same(.7f, 0f, 0f, 1f, Float.POSITIVE_INFINITY, 0f), "infinite tuple rejected");
        check(ZoomStateRecovery.identity(1f, 0f, 0f), "exact identity recognized");
        check(!ZoomStateRecovery.identity(.99999f, 0f, 0f), "near identity is not owned identity loss");
        check(!ZoomStateRecovery.identity(1f, .1f, 0f), "translated identity is foreign state");
        check(ZoomStateRecovery.validActive(.7f, 0f, 10_000f), "active tuple inclusive offset boundaries");
        check(!ZoomStateRecovery.validActive(0f, 0f, 0f), "zero scale invalid");
        check(!ZoomStateRecovery.validActive(1f, 0f, 0f), "identity is not active zoom");
        check(!ZoomStateRecovery.validActive(.7f, -1f, 0f), "negative offset invalid");
        check(!ZoomStateRecovery.validActive(.7f, 0f, 10_001f), "oversized offset invalid");
        check(ZoomStateRecovery.lost(.7f, 10f, 20f, 1f, 0f, 0f), "valid requested zoom plus identity is loss");
        check(!ZoomStateRecovery.lost(1f, 0f, 0f, 1f, 0f, 0f), "inactive request is not loss");
        check(!ZoomStateRecovery.lost(.7f, 10f, 20f, 1.2f, 0f, 0f), "accessibility magnifier preserved");
        check(!ZoomStateRecovery.lost(.7f, 10f, 20f, .8f, 2f, 3f), "other nonidentity preserved");
        check(!ZoomStateRecovery.lost(Float.NaN, 10f, 20f, 1f, 0f, 0f), "invalid request cannot authorize repair");
        check(!ZoomStateRecovery.lost(.7f, 10f, 20f, Float.NaN, 0f, 0f), "invalid actual state cannot authorize repair");
    }
}
