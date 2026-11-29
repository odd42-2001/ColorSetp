package dev.colorsetp.mistep;

/** A fixed-portrait activity stays upright inside a landscape task viewport. */
final class UprightTaskFrame {
    static float[] fit(int viewportWidth, int viewportHeight, int contentWidth, int contentHeight) {
        if (viewportWidth <= 0 || viewportHeight <= 0 || contentWidth <= 0 || contentHeight <= 0)
            throw new IllegalArgumentException("invalid task frame");
        float scale = Math.min(viewportWidth / (float) contentWidth, viewportHeight / (float) contentHeight);
        return new float[]{scale, (viewportWidth-contentWidth*scale)/2f,
                (viewportHeight-contentHeight*scale)/2f};
    }
}
