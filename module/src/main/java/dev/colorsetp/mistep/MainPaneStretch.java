package dev.colorsetp.mistep;

/** The removed rail's height belongs to task content, not larger toolbar widgets. */
final class MainPaneStretch {
    static float scaleY(int displayWidth, int displayHeight, float left, float top, float scaleX) {
        // Landscape applications now receive a real window matching the pane.
        // Surface and input use one uniform scale, preserving text proportions.
        if (displayWidth > displayHeight) return scaleX;
        return scaleY(displayHeight, top);
    }
    static float scaleY(int displayHeight, float top) {
        if (displayHeight <= 0 || !Float.isFinite(top) || top < 0 || top >= displayHeight)
            throw new IllegalArgumentException("invalid main pane bounds");
        return (displayHeight - top) / displayHeight;
    }
}
