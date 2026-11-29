package dev.colorsetp.mistep;
public final class TabletWorkspacePolicyTest {
    static int checks;
    static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args) {
        check(TabletWorkspacePolicy.resolvingMode(0,1)==1,"promotion inherits incoming fullscreen even while previous merged mode is six");
        check(TabletWorkspacePolicy.resolvingMode(0,6)==6,"adoption inherits incoming multi-window");
        check(TabletWorkspacePolicy.resolvingMode(5,1)==5,"explicit native freeform override remains excluded");
        check(TabletWorkspacePolicy.applies(true,true,1,true,1,
                TabletWorkspacePolicy.resolvingMode(0,1),false),"promotion keeps tablet resources after side ownership clears");
        for(int rotation=0;rotation<4;rotation++) for(int mode:new int[]{1,2,5,6})
            for(int type:new int[]{0,1,2,3}) for(boolean owned:new boolean[]{false,true}) {
                boolean expected=(rotation==1||rotation==3)&&type==1&&(mode==1||mode==6&&owned);
                check(TabletWorkspacePolicy.applies(true,true,rotation,true,type,mode,owned)==expected,"window ownership scope");
                check(!TabletWorkspacePolicy.applies(false,true,rotation,true,type,mode,owned),"inactive");
                check(!TabletWorkspacePolicy.applies(true,false,rotation,true,type,mode,owned),"exit");
                check(!TabletWorkspacePolicy.applies(true,true,rotation,false,type,mode,owned),"external display");
            }
        for(int[] size:new int[][]{{3120,1440},{2400,1080},{2560,1600},{2160,1080}}) {
            MiStepLayout l=MiStepLayout.of(size[0],size[1],false,3.75f);
            int dpi=TabletWorkspacePolicy.density(size[0],size[1],600);
            check(TabletWorkspacePolicy.dp(Math.min(size[0],size[1]),dpi)>=600,"main tablet resource bucket");
            int side=l.sideSourceWidth();
            check(side==l.contentWidth&&side<=size[0],"both roles share a native viewport matching the main pane");
            int sideDpi=TabletWorkspacePolicy.density(side,size[1],600);
            check(sideDpi==dpi,"promotion preserves density and tablet resource selection");
            check(TabletWorkspacePolicy.dp(Math.min(side,size[1]),sideDpi)>=600,"side tablet resource bucket");
            for(int i=0;i<3;i++) {
                float k=l.cellScale(i);
                check(side*k<=l.cellWidth+.01f,"tilted content stays within side width");
                check(size[1]*l.cellScaleY(i)+Math.abs(l.cellSkew(i))*side*k<=l.cellHeight[i]+.01f,"shared scale keeps tilted silhouette within height");
                check(k==l.cellScale(0),"flat and tilted cards share size");
                check(l.cellScaleY(i)==l.cellScaleY(0),"shared side height scale");
                float px=l.cellContentX(i)+side*.8f*k;
                check(Math.abs((px-l.cellContentX(i))/k-side*.8f)<.01f,"side input roundtrip");
            }
        }
        MiStepLayout portrait=MiStepLayout.of(1440,3120,false,3.75f);
        check(portrait.sideSourceWidth()==1440,"portrait logical size unchanged");
        check(portrait.mainOffsetY==693&&portrait.mainDispHeight==2427,"portrait geometry unchanged");
        System.out.println("TabletWorkspacePolicyTest: "+checks+" checks passed");
    }
}
