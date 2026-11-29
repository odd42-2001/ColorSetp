package dev.colorsetp.mistep;

public final class CornerSwipeTest {
    private static int checks;
    private static final int W = 1080, H = 2460;
    private static final int REGION = 320, SWEEP = 160, VERTICAL_DRIFT = 64;
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        checks++;
    }
    private static boolean move(CornerSwipe s, float x, float y, long t) {
        return s.move(7, 1, x, y, t, W, H, 0);
    }
    private static void left(CornerSwipe s) { s.down(7, 1, 100, 100, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT); }
    public static void main(String[] args) {
        CornerSwipe s = new CornerSwipe();
        left(s);
        check(!move(s, 102, 103, 1100), "tap motion never claims original stream");
        s.reset();
        check(!move(s, 500, 500, 1150), "UP/cancel clears candidate");
        left(s);
        check(!move(s, 259, 100, 1100), "horizontal motion toward center must reach the threshold");
        check(move(s, 260, 260, 1500), "left diagonal inward/down at exact displacement");
        check(!move(s, 500, 500, 1501), "exactly one claim per stream");
        s.down(7, 1, 1000, 10, 2000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(!move(s, 1160, 10, 2100), "right swipe toward outside rejected");
        s.down(7, 1, 1000, 10, 2000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(move(s, 840, 170, 2200), "right diagonal inward/down accepted");
        left(s);
        check(move(s, 260, 165, 1100), "shallow diagonal accepted without exact angle tracking");
        check(!move(s, 300, 100, 1200), "horizontal motion cannot trigger");
        left(s);
        check(!move(s, 260, 155, 1100), "minimal downward distance required");
        left(s);
        check(move(s, 600, 600, 2501), "slow intentional diagonal is accepted");
        check(!move(s, 600, 600, 2600), "consumed candidate cannot revive");
        s.down(7, 1, 400, 100, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(!move(s, 700, 500, 1200), "outside corners ignored");
        s.down(7, 1, 319, 320, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(!move(s, 500, 500, 1200), "bottom edge outside start zone");
        left(s);
        check(!s.move(7, 2, 300, 300, 1100, W, H, 0), "multi pointer cancels");
        check(!move(s, 300, 300, 1200), "return to single pointer cannot revive");
        left(s);
        check(!s.move(8, 1, 300, 300, 1100, W, H, 0), "different pointer cannot claim");
        left(s);
        check(!s.move(7, 1, 300, 300, 1100, H, W, 1), "rotation cancels");
        left(s);
        check(!s.move(7, 1, 300, 300, 1100, W + 1, H, 0), "display resize cancels");
        left(s);
        check(!move(s, 300, 300, 999), "out of order event time cancels");
        s.down(7, 2, 100, 100, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(!move(s, 300, 300, 1100), "multi pointer DOWN is not a candidate");
        s.down(7, 1, W - 320, 0, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(move(s, W - 480, 160, 1100), "right start-zone boundary");
        s.down(7, 1, 320, 0, 1000, W, H, 0, REGION, SWEEP, VERTICAL_DRIFT);
        check(!move(s, 500, 200, 1100), "left exclusive boundary");
        left(s);
        check(!move(s, 260, 100, 1100), "pure horizontal swipe does not open");
        left(s);
        check(!move(s, 100, 300, 1100), "shade vertical swipe does not open");
        left(s);
        check(!move(s, 260, 500, 1100), "steep downward path belongs to shade");
        check(!move(s, 400, 400, 1150), "accepted stream cannot trigger twice");
        left(s);
        check(!move(s, 260, 800, 1100), "mostly vertical shade swipe keeps original stream");
        for (int rotation : new int[]{1,3}) {
            s.down(7,1,50,25,1000,2160,1080,rotation,168,95,32);
            check(s.move(7,1,170,95,1300,2160,1080,rotation), "landscape left diagonal");
            s.down(7,1,2110,25,1000,2160,1080,rotation,168,95,32);
            check(s.move(7,1,1990,95,1300,2160,1080,rotation), "landscape right diagonal");
        }
        left(s);
        check(!move(s, 105, 500, 1050), "early downward direction is released");
        check(!move(s, 400, 400, 1100), "vertical then diagonal cannot reclaim shade");
        left(s);
        check(!move(s, 450, 102, 1050), "horizontal stroke is released");
        check(!move(s, 600, 600, 1100), "horizontal then diagonal cannot revive");
        for (int r : new int[]{0, 1, 3}) for (int sign : new int[]{1, -1}) {
            int width=r==0?1440:3120, height=r==0?3120:1440;
            float start=sign>0?30:width-30;
            s.down(0,1,start,20,1000,width,height,r,300,38,30);
            check(s.move(0,1,start+sign*48,50,1060,width,height,r), "early 10dp diagonal claims");
            s.down(0,1,start,20,1000,width,height,r,300,38,30);
            check(!s.move(0,1,start+sign*6,115,1060,width,height,r), "native downward decision");
            check(!s.isCandidate(), "shade direction irreversibly released");
            check(!s.move(0,1,start+sign*160,160,1120,width,height,r), "shade drift cannot toggle");
        }
        for (int r : new int[]{0,1,3}) for(int sign:new int[]{1,-1}) {
            int width=r==0?1440:3120,height=r==0?3120:1440;
            float start=sign>0?30:width-30;
            s.down(0,1,start,20,1000,width,height,r,300,38,30);
            check(!s.move(0,1,start+sign*4,65,1040,width,height,r), "downward thumb start stays undecided");
            check(s.isCandidate(), "initial downward motion gets grace distance");
            check(!s.move(0,1,start+sign*45,135,1100,width,height,r), "mostly down curve belongs to shade");
            s.down(0,1,start,20,1000,width,height,r,300,38,30);
            check(!s.move(0,1,start+sign*2,120,1060,width,height,r), "straight down gets native shade");
            check(!s.move(0,1,start+sign*100,220,1160,width,height,r), "committed shade never reclaimed");
        }
        System.out.println("CornerSwipe: " + checks + " checks passed");
    }
}
