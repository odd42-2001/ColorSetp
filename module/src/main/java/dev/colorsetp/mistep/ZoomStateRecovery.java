package dev.colorsetp.mistep;

/**
 * Bounded, ticketed recovery of a tuple previously written by this module.
 * This class is pure Java. WMS freshness, lease expiry, visibility and device admission
 * must be checked by the caller on the WM handler before calling ownsIdentityLoss().
 * Never hold this monitor while waiting for the WM global lock.
 */
final class ZoomStateRecovery {
    static final long ACQUIRE_THROTTLE_MS = 500L;
    static final int MAX_REPAIRS_PER_BINDING = 3;
    private long sequence, ticket, lastCheck = -1L;
    private Object target, host;
    private String leaseKey;
    private boolean owned;
    private float scale = 1f, y, x;
    private int repairs;
    private long lastRepair = -1L;

    synchronized long acquire(long uptime) {
        if (uptime < 0L || ticket != 0L || (lastCheck >= 0L
                && (uptime < lastCheck || uptime - lastCheck < ACQUIRE_THROTTLE_MS))) return 0L;
        if (sequence == Long.MAX_VALUE) return 0L;
        lastCheck = uptime;
        return ticket = ++sequence;
    }

    synchronized void release(long candidate) {
        if (candidate != 0L && candidate == ticket) ticket = 0L;
    }

    synchronized void invalidate() { ticket = 0L; }
    synchronized boolean current(long candidate) { return candidate != 0L && candidate == ticket; }

    /** Only a fresh WM observation may bind; a captured callback must never rebind itself. */
    synchronized void observe(Object nextTarget, Object nextHost, String nextKey) {
        if (nextTarget == null || nextHost == null || nextKey == null || nextKey.isEmpty()) {
            invalidate();
            owned = false;
            return;
        }
        if (target == nextTarget && host == nextHost && nextKey.equals(leaseKey)) return;
        invalidate();
        target = nextTarget;
        host = nextHost;
        leaseKey = nextKey;
        owned = false;
        repairs = 0;
        lastRepair = -1L;
    }

    synchronized boolean boundTo(Object candidateTarget, Object candidateHost, String key) {
        return target == candidateTarget && host == candidateHost && leaseKey != null
                && leaseKey.equals(key);
    }

    /** Only after a successful write, or a matching actual spec from that successful write. */
    synchronized void claim(Object nextTarget, Object nextHost, String key,
            float nextScale, float nextY, float nextX) {
        if (!validActive(nextScale, nextY, nextX) || nextTarget == null || nextHost == null
                || key == null || key.isEmpty()) {
            clearOwned();
            return;
        }
        observe(nextTarget, nextHost, key);
        scale = nextScale;
        y = nextY;
        x = nextX;
        owned = true;
    }

    /** Read-only proof for preventing a known query cleanup, not permission to restore a loss. */
    synchronized boolean ownsCurrent(Object candidateTarget, Object candidateHost, String key,
            float expectedScale, float expectedY, float expectedX,
            float actualScale, float actualY, float actualX) {
        return owned && boundTo(candidateTarget, candidateHost, key)
                && validActive(expectedScale, expectedY, expectedX)
                && same(scale, y, x, expectedScale, expectedY, expectedX)
                && same(expectedScale, expectedY, expectedX, actualScale, actualY, actualX);
    }

    synchronized boolean ownsIdentityLoss(long candidate, Object candidateTarget,
            Object candidateHost, String key, float expectedScale, float expectedY, float expectedX,
            float actualScale, float actualY, float actualX) {
        return current(candidate) && owned && boundTo(candidateTarget, candidateHost, key)
                && same(scale, y, x, expectedScale, expectedY, expectedX)
                && lost(expectedScale, expectedY, expectedX, actualScale, actualY, actualX);
    }

    /** First admission immediate, then 500/1000ms backoff; hard cap never renewed by heartbeat. */
    synchronized boolean allowRepair(long candidate, long uptime) {
        if (!current(candidate) || !owned || uptime < 0L || repairs >= MAX_REPAIRS_PER_BINDING)
            return false;
        if (lastRepair >= 0L && (uptime < lastRepair
                || uptime - lastRepair < (500L << (repairs - 1)))) return false;
        repairs++;
        lastRepair = uptime;
        return true;
    }

    /** Suspend ownership without refunding a same-binding attempt budget. */
    synchronized void suspend() { invalidate(); owned = false; }

    /** Explicit identity/exit or surface-target rebuild ends this ownership. */
    synchronized void clearOwned() {
        suspend();
        target = host = null;
        leaseKey = null;
        scale = 1f;
        y = x = 0f;
        repairs = 0;
        lastRepair = -1L;
    }

    static boolean validActive(float scale, float y, float x) {
        return Float.isFinite(scale) && scale > 0f && scale < 1f
                && Float.isFinite(y) && y >= 0f && y <= 10000f
                && Float.isFinite(x) && x >= 0f && x <= 10000f;
    }

    static boolean same(float scale, float y, float x, float actualScale, float actualY, float actualX) {
        return Float.isFinite(scale) && Float.isFinite(y) && Float.isFinite(x)
                && Float.isFinite(actualScale) && Float.isFinite(actualY) && Float.isFinite(actualX)
                && Math.abs(scale - actualScale) < .0005f
                && Math.abs(y - actualY) < .5f && Math.abs(x - actualX) < .5f;
    }

    static boolean identity(float scale, float y, float x) {
        return scale == 1f && y == 0f && x == 0f;
    }

    /** Never take over any nonidentity transform, including accessibility magnification >1. */
    static boolean lost(float scale, float y, float x, float actualScale, float actualY, float actualX) {
        return validActive(scale, y, x) && identity(actualScale, actualY, actualX);
    }
}
