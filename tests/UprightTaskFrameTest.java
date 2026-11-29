package dev.colorsetp.mistep;
public final class UprightTaskFrameTest {
    public static void main(String[] args) {
        int checks=0;
        for(int[] viewport:new int[][]{{3120,1440},{2160,1080},{2400,1080},{2560,1600}}) {
            int cw=viewport[1],ch=viewport[0];
            float[] f=UprightTaskFrame.fit(viewport[0],viewport[1],cw,ch);
            if(f[0]<=0 || f[1]<0 || f[2]<0 || f[1]+cw*f[0]>viewport[0]+.01f
                    || f[2]+ch*f[0]>viewport[1]+.01f) throw new AssertionError("content clipped");
            checks++;
            for(float x:new float[]{0,cw*.5f,cw}) for(float y:new float[]{0,ch*.85f,ch}) {
                float px=f[1]+x*f[0],py=f[2]+y*f[0];
                if(Math.abs((px-f[1])/f[0]-x)>.002f || Math.abs((py-f[2])/f[0]-y)>.002f)
                    throw new AssertionError("input roundtrip");
                checks++;
            }
        }
        System.out.println("Upright portrait content: "+checks+" geometry/input roundtrip checks passed");
    }
}
