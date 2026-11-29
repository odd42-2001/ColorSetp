package dev.colorsetp.mistep;
public final class WorkspaceOrientationPolicyTest {
    public static void main(String[] args) {
        int checks=0;
        for(boolean active:new boolean[]{false,true}) for(int rotation=0;rotation<4;rotation++)
            for(boolean same:new boolean[]{false,true}) for(int mode:new int[]{1,5,6})
                for(boolean owned:new boolean[]{false,true}) {
                    boolean expected=active&&same&&(rotation==1||rotation==3)&&(mode==1||(mode==6&&owned));
                    if(WorkspaceOrientationPolicy.adapt(active,rotation,same,mode,owned)!=expected)
                        throw new AssertionError("orientation scope");
                    checks++;
                }
        for (int orientation = -2; orientation <= 14; orientation++) {
            boolean flexible = orientation == -1 || orientation == 2 || orientation == 3 || orientation == 4
                    || orientation == 10 || orientation == 13;
            if (WorkspaceOrientationPolicy.followsWorkspace(orientation) != flexible)
                throw new AssertionError("explicit portrait/landscape/locked direction must be preserved");
            checks++;
        }
        for (int rotation = -1; rotation <= 4; rotation++) for (boolean frozen : new boolean[]{false,true}) {
            int expected = !frozen && (rotation == 0 || rotation == 1 || rotation == 3) ? rotation : 1;
            if (WorkspaceOrientationPolicy.displayRotation(frozen, rotation, 1) != expected)
                throw new AssertionError("sensor direction and user lock");
            checks++;
        }
        for (int rotation=0;rotation<4;rotation++) for(int mask=0;mask<16;mask++)
            for (int mode : new int[]{1,5,6}) {
                boolean expected=mask==15&&(rotation==1||rotation==3)&&mode==1;
                if (WorkspaceOrientationPolicy.hideHome((mask&1)!=0,(mask&2)!=0,rotation,
                        (mask&4)!=0,(mask&8)!=0,mode)!=expected)
                    throw new AssertionError("Home concealment must preserve portrait, other tasks and displays");
                checks++;
            }
        System.out.println("Workspace orientation: "+(checks+2)+" checks passed");
    }
}
