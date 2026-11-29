package dev.colorsetp.mistep;
public final class LandscapeShadeSwipeTest {
    static int checks;
    static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args) {
        for(float density:new float[]{1,2.75f,3.75f})for(int x:new int[]{10,1500,3100}) {
            LandscapeShadeSwipe s=new LandscapeShadeSwipe();
            s.down(true,1,0,x,2,3120,1440,density);
            check(s.isCandidate(),"whole top edge is available");
            check(!s.move(1,0,x,8*density),"tap/slop does not open shade");
            check(s.move(1,0,x,40*density),"straight downward opens shade");
            check(!s.move(1,0,x,80*density),"only one action per stream");
            s.down(true,1,0,x,2,3120,1440,density);
            check(!s.move(1,0,x-40*density,30*density)&&!s.isCandidate(),"diagonal remains corner gesture");
            s.down(true,1,0,x,200*density,3120,1440,density);
            check(!s.isCandidate(),"application content scroll untouched");
            s.down(false,1,0,x,2,3120,1440,density);
            check(!s.isCandidate(),"inactive workspace untouched");
            s.down(true,1,0,x,2,1440,3120,density);
            check(!s.isCandidate(),"portrait native gestures unchanged");
            s.down(true,1,0,x,2,3120,1440,density);
            check(!s.move(2,0,x,40*density),"multi-touch cancels");
        }
        check(!LandscapeShadeSwipe.opensControls(100,2160),"left opens notifications");
        check(LandscapeShadeSwipe.opensControls(2000,2160),"right opens controls");
        check(LandscapeShadeSwipe.opensControls(1080,2160),"center belongs to right");
        check(!LandscapeShadeSwipe.opensControls(0,0),"invalid width does not select controls");
        System.out.println("LandscapeShadeSwipeTest: "+checks+" checks passed");
    }
}
