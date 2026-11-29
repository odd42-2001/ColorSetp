package dev.colorsetp.mistep;

/** Per-window tablet resources; never override the device-wide density. */
final class TabletWorkspacePolicy {
    static int resolvingMode(int requested, int parent) {
        return requested != 0 ? requested : parent;
    }
    static boolean applies(boolean active, boolean zoomed, int rotation, boolean sameDisplay,
            int activityType, int mode, boolean ownedSide) {
        return active && zoomed && sameDisplay && (rotation == 1 || rotation == 3)
                && activityType == 1 && (mode == 1 || mode == 6 && ownedSide);
    }
    static int density(int width, int height, int nativeDensity) {
        if (width <= 0 || height <= 0 || nativeDensity <= 0) return nativeDensity;
        return Math.max(1, Math.min(nativeDensity, (int)((long)Math.min(width,height)*160/600)));
    }
    static int dp(int pixels, int density) {
        return Math.max(1, (int)((long)pixels*160/Math.max(1,density)));
    }
}
