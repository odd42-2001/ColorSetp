package dev.colorsetp.mistep;
/** A downward, single-pointer gesture starting at the physical top edge. */
final class LandscapeShadeSwipe {
    private boolean candidate;
    private float x,y,threshold;
    private int pointer;
    void down(boolean enabled,int count,int pointer,float x,float y,int width,int height,float density) {
        reset();
        if(!enabled||count!=1||width<=height||x<0||x>=width||y<0||y>32*density)return;
        this.x=x;this.y=y;this.pointer=pointer;threshold=32*density;candidate=true;
    }
    boolean move(int count,int pointer,float x,float y) {
        if(!candidate)return false;
        float dx=Math.abs(x-this.x),dy=y-this.y;
        if(count!=1||pointer!=this.pointer||dy < -threshold*.25f
                ||dx>Math.max(threshold*.3f,dy*.28f)){reset();return false;}
        if(dy<threshold)return false;
        reset();return true;
    }
    boolean isCandidate(){return candidate;}
    static boolean opensControls(float startX,int width){return width>0 && startX>=width*.5f;}
    void reset(){candidate=false;}
}
