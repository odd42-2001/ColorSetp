package dev.colorsetp.mistep;

/** Thread-local provenance only. Never changes framework registration or holds a service lock. */
final class AccessibilityQueryCleanup {
    private static final ThreadLocal<Query> QUERIES = new ThreadLocal<>();
    private static final ThreadLocal<Cleanup> CLEANUPS = new ThreadLocal<>();

    static final class Query {
        final Query previous;
        final int displayId;
        final String method;
        boolean temporaryRegistration;
        Query(Query previous, int displayId, String method) {
            this.previous = previous; this.displayId = displayId; this.method = method;
        }
    }
    static final class Cleanup {
        final Cleanup previous;
        final Query query;
        Cleanup(Cleanup previous, Query query) { this.previous = previous; this.query = query; }
    }

    static Query enterQuery(int displayId, String method) {
        Query query = new Query(QUERIES.get(), displayId, method);
        QUERIES.set(query);
        return query;
    }
    static void exitQuery(Query query) {
        if (query == null || QUERIES.get() != query) return;
        if (query.previous == null) QUERIES.remove(); else QUERIES.set(query.previous);
    }
    /** Called only after the real registerDisplayMagnificationIfNeeded returned true. */
    static void registeredTemporarily(int displayId) {
        Query query = QUERIES.get();
        if (query != null && query.displayId == displayId) query.temporaryRegistration = true;
    }
    /** passive is sampled under the accessibility lock before its unregister body runs. */
    static Cleanup enterCleanup(int displayId, boolean passive) {
        Query query = QUERIES.get();
        if (!passive || query == null || query.displayId != displayId
                || !query.temporaryRegistration) return null;
        Cleanup cleanup = new Cleanup(CLEANUPS.get(), query);
        CLEANUPS.set(cleanup);
        return cleanup;
    }
    static void exitCleanup(Cleanup cleanup) {
        if (cleanup == null || CLEANUPS.get() != cleanup) return;
        if (cleanup.previous == null) CLEANUPS.remove(); else CLEANUPS.set(cleanup.previous);
    }
    static boolean protects(int displayId) {
        Cleanup cleanup = CLEANUPS.get();
        Query query = QUERIES.get();
        return cleanup != null && cleanup.query == query && query != null
                && query.temporaryRegistration && query.displayId == displayId;
    }
    static String method() {
        Query query = QUERIES.get();
        return query == null ? "none" : query.method;
    }
    private AccessibilityQueryCleanup() {}
}
