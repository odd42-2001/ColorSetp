package dev.colorsetp.mistep;

public final class LandscapeDesktopTest {
    private static int checks;
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args) {
        for (int[] size : new int[][]{{2160,1080},{2340,1080},{2560,1600},{1600,1200},{1921,1081}})
            for (float density : new float[]{1f,2.625f,4f}) {
                MiStepLayout l = MiStepLayout.of(size[0],size[1],false,density);
                check(l.landscape && l.mainOnRight && l.topStrip == 0, "landscape has only workspace");
                check(l.fillsScreen(), "desktop and four panes stay in display");
                check(l.mainWidth > 2*l.cellWidth, "main remains more than twice a preview width");
                check(l.cellWidth > 0 && l.cellWidth < l.width*.3f, "narrow column reserves main width");
                check(l.mainY > 0 && l.mainBounds()[3] < size[1], "main is vertically centred with breathing room");
                check(l.mainBounds()[3]==l.cellBounds(2)[3], "main bottom aligns with last preview");
                check(l.mainScale==l.mainScaleY, "main content preserves glyph aspect ratio");
                check(l.cellY[0] < l.mainY && l.cellBounds(2)[3] == l.mainBounds()[3],
                        "preview column starts above main and ends level with it");
                check(l.cellY[0]==l.cellX && l.cellBounds(2)[3]==l.height-l.cellX, "preview column fills display height except outer margin");
                check(Math.abs(MainPaneStretch.scaleY(l.width,l.height,l.mainOffsetX,l.mainOffsetY,l.mainScale)-l.mainScaleY) < .0005f,
                        "server matrix agrees with main layout");
                for (int i=0;i<3;i++) {
                    check(l.cellBounds(i)[2] < l.mainX, "preview cannot overlap main");
                    check(l.cellScaleY(i) == l.cellScale(i), "side content preserves glyph aspect ratio");
                    check(l.cellContentX(i) >= -.01f && l.cellContentY(i) >= -.01f, "content stays inside card");
                    check(Math.abs(2*l.cellContentY(i)+l.cellScaleY(i)*l.height+l.cellScale(i)*l.cellSkew(i)*l.sideSourceWidth()-l.cellHeight[i]) < .01f,
                            "content is centered vertically");
                    if (i>0) check(l.cellBounds(i)[1]-l.cellBounds(i-1)[3] >= l.gap, "uniform previews distribute through the full column");
                }
            }
        MiStepLayout p = MiStepLayout.of(1080,2160,false,2.625f);
        check(p.mainWidth == 810 && p.topStrip == 479 && p.cellWidth == 270, "existing portrait dimensions unchanged");
        check(p.fillsScreen() && p.mainBounds()[3] == 2160, "portrait still fills reclaimed space");
        System.out.println("Landscape desktop: " + checks + " checks passed");
    }
}
