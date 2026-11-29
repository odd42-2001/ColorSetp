package dev.colorsetp.mistep;

/** Scoped to this workspace; native freeform and other displays keep OS policy. */
final class WorkspaceOrientationPolicy {
    static boolean adapt(boolean zoomed, int rotation, boolean sameDisplay,
            int windowingMode, boolean ownedSide) {
        return zoomed && sameDisplay && (rotation == 1 || rotation == 3)
                && (windowingMode == 1 || (windowingMode == 6 && ownedSide));
    }
    /** Only flexible activities follow the workspace. Never replace an app's request. */
    static boolean followsWorkspace(int orientation) {
        return orientation == -1 || orientation == 2 || orientation == 3 || orientation == 4
                || orientation == 10 || orientation == 13;
    }

    static int displayRotation(boolean frozen, int proposed, int nativeRotation) {
        if (!frozen && (proposed == 0 || proposed == 1 || proposed == 3)) return proposed;
        return nativeRotation;
    }

    static boolean hideHome(boolean active, boolean zoomed, int rotation,
            boolean sameDisplay, boolean home, int mode) {
        return active && zoomed && (rotation == 1 || rotation == 3)
                && sameDisplay && home && mode == 1;
    }
}
