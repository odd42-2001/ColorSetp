package dev.colorsetp.mistep;

/** Compare current coordinates with the actual alpha3 toolbar formula. */
public final class ReclaimedRailTest {
    public static void main(String[] args) {
        int checks = 0;
        for (int[] screen : new int[][]{{1080,2160},{1080,2400},{1440,3200}})
            for (float density : new float[]{2f,2.625f,3f,4f}) {
                int oldTop = Math.round(Math.round(screen[0]*.25f)/(float)screen[0]*screen[1]);
                int rail = Math.round(34f*density), gap = Math.round(density);
                int oldHeader = oldTop-rail-gap-Math.round(28f*density);
                MiStepLayout l = MiStepLayout.of(screen[0],screen[1],false,density);
                TopBarGeometry bar = new TopBarGeometry(screen[0],l.topStrip,0,density);
                if (bar.headerTop != oldHeader) throw new AssertionError("header position changed");
                int extension = Math.round(40f*density)-Math.round(28f*density);
                if (l.topStrip != oldTop-rail-gap+extension) throw new AssertionError("wrong reclaimed height");
                if (l.mainWidth != Math.round(screen[0]*.75f)) throw new AssertionError("horizontal proportions changed");
                if (l.mainOffsetY+l.mainDispHeight != screen[1]) throw new AssertionError("main leaves bottom gap");
                for (int i=0;i<3;i++) {
                    int[] r=l.cellBounds(i);
                    if(r[0]<l.mainWidth || r[3]>screen[1])throw new AssertionError("side bounds overlap");
                }
                checks += 7;
            }
        System.out.println("Reclaimed application rail: "+checks+" checks passed");
    }
}
