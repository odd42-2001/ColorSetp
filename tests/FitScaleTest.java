package dev.colorsetp.mistep;

public final class FitScaleTest {
    private static int checks;
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        checks++;
    }
    public static void main(String[] args) {
        // The failing 17PM, different densities/aspect ratios and both column sides.
        int[][] screens = {{1200,2608}, {1080,2460}, {1440,3200}, {1080,2400},
                {1220,2712}, {1080,1920}, {1200,2000}, {2608,1200}};
        for (int[] screen : screens) for (float density : new float[]{2f, 2.75f, 3f, 4f}) {
            for (boolean right : new boolean[]{false, true}) {
                MiStepLayout l = MiStepLayout.of(screen[0], screen[1], right, density);
                String tag = screen[0] + "x" + screen[1] + "@" + density + "/" + right;
                check(l.fillsScreen(), "fills screen " + tag);
                check(l.mainWidth - l.mainDispWidth <= 1, "no main side bands " + tag);
                check(Math.abs(l.mainScaleY * l.height - l.mainHeight) < (l.landscape ? .51f : .01f), "main fits target height " + tag);
                check(Math.abs(MainPaneStretch.scaleY(l.width,l.height,l.mainOffsetX,l.mainOffsetY,l.mainScale)-l.mainScaleY)<.0005f, "WMS and host agree on vertical transform " + tag);
                if (!l.landscape) check(l.mainHeight - l.mainDispHeight <= 1, "no portrait main bottom band " + tag);
                else {
                    check(l.mainDispHeight <= l.mainHeight, "main never crops in landscape " + tag);
                    check(Math.abs(l.mainScale - Math.min(l.mainWidth/(float)l.sideSourceWidth(), l.mainHeight/(float)l.height)) * l.height <= .51f, "largest main within reserved pane " + tag);
                    check(l.mainOffsetX >= l.cellWidth, "main cannot cover side tasks " + tag);
                }
                check(l.mainOffsetX == l.mainX, "main anchored to pane " + tag);
                for (int i = 0; i < 3; i++) {
                    float k = l.cellScale(i);
                    float ky = l.cellScaleY(i);
                    check(k * l.sideSourceWidth() <= l.cellWidth + 0.001f, "side width unclipped " + tag);
                    check(ky * l.height <= l.cellHeight[i] + 0.001f, "side height unclipped " + tag);
                    if (!l.landscape) check(l.cellWidth-k*l.sideSourceWidth()<2.1f,"flat side fills width "+tag);
                    else check(ky*l.height+Math.abs(l.cellSkew(i))*k*l.sideSourceWidth()<=l.cellHeight[i]+.001f,"tilted bounds fit "+tag);
                    if (l.landscape) check(Math.abs(l.cellHeight[i]-(ky*l.height+Math.abs(l.cellSkew(i))*k*l.sideSourceWidth()))<1.01f, "landscape preview fills column height " + tag);
                    else check(Math.abs(l.cellHeight[i] - ky * l.height) < .01f, "portrait height unchanged " + tag);
                }
            }
        }
        MiStepLayout pm = MiStepLayout.of(1200, 2608, false, 3f);
        check(pm.mainOffsetX == 0 && pm.mainDispWidth == pm.mainWidth,
                "17PM formerly had 22px black edges");
        check(pm.topStrip < 744, "toolbar cannot impose old 744px floor");
        System.out.println("FitScale: " + checks + " checks passed");
    }
}
