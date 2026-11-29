package dev.colorsetp.mistep;

public final class TopBarFitTest {
    private static int checks;
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args) {
        int[][] screens = {{1200,2608,144}, {1080,2460,122}, {1440,3200,144},
                {1080,1920,96}, {2608,1200,96}, {720,1600,72}, {240,640,20}};
        for (int[] screen : screens) for (float density : new float[]{1f,2f,2.75f,3f,4f}) {
            MiStepLayout layout = MiStepLayout.of(screen[0], screen[1], false, density);
            if (layout.landscape) {
                check(layout.topStrip == 0, "landscape toolbar is hidden without reserved space");
                continue;
            }
            TopBarGeometry g = new TopBarGeometry(screen[0], layout.topStrip, screen[2], density);
            check(layout.topStrip - (g.railTop + g.railHeight) == 0, "toolbar shares task edge without gutter");
            check(g.railHeight == 0, "application rail removed");
            check(g.headerTop + g.headerHeight == layout.topStrip, "header meets task edge");
            check(g.headerTop >= 0 && g.headerHeight > 0, "header stays inside toolbar");
            check(2 * g.titleInset < screen[0], "title stays visible between the groups");
            check(g.edge + 3 * g.buttonWidth == g.titleInset, "three controls remain clear of centered title");
            check(g.blankTop >= 0 && g.blankBottom >= g.blankTop
                            && (g.blankBottom == 0 || g.blankTop > 0),
                    "visible controls leave a physical-corner margin; tiny strips may omit controls");
            check(g.blankBottom <= g.headerTop || g.blankBottom == g.blankTop,
                    "clipboard cannot cover header or rail");
        }
        TopBarGeometry target = new TopBarGeometry(1200, 661, 144, 3f);
        check(target.buttonWidth < 48 * 3, "button pitch is tighter than 56 baseline");
        check(target.headerTop + target.headerHeight == target.railTop, "no toolbar overlap on 17PM");
        System.out.println("TopBarFit: " + checks + " checks passed");
    }
}
