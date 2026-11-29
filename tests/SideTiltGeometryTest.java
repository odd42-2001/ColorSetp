package dev.colorsetp.mistep;
public final class SideTiltGeometryTest {
 static int checks;
 static void check(boolean x,String message){checks++;if(!x)throw new AssertionError(message);}
 public static void main(String[] args){
  for(int[] size:new int[][]{{2160,1080},{3120,1440},{1920,1080},{2560,1600},{1080,2160},{1440,3120}}) {
   MiStepLayout l=MiStepLayout.of(size[0],size[1],true,2.625f);
   for(int i=0;i<3;i++) {
    if(l.landscape){
     check(l.cellScale(i)==l.cellScale(0),"all cards retain identical content size regardless of tilt");
     check(l.cellSkew(i)==.10f,"all cards tilt in the same direction as the first card");
    }
    int[] bounds=l.cellBounds(i);double k=l.cellScale(i),ky=l.cellScaleY(i),skew=l.cellSkew(i);
    LiveSwapGeometry.Rect side=new LiveSwapGeometry.Rect(bounds[0]+l.cellContentX(i),bounds[1]+l.cellContentY(i),l.sideSourceWidth()*k,l.height*ky,skew);
    LiveSwapGeometry.Rect main=new LiveSwapGeometry.Rect(l.mainOffsetX,l.mainOffsetY,l.mainDispWidth,l.mainDispHeight);
    LiveSwapGeometry.Task task=new LiveSwapGeometry.Task(1,"a",l.sideSourceWidth(),l.height,side,main);
    for(int n=0;n<=10;n++){
     LiveSwapGeometry.Frame frame=LiveSwapGeometry.frames(new LiveSwapGeometry.Task[]{task},LiveSwapGeometry.Affine.identity(),new LiveSwapGeometry.Affine[]{LiveSwapGeometry.Affine.identity()},n/10.)[0];
     for(double px:new double[]{0,l.sideSourceWidth()*.3,l.sideSourceWidth()})for(double py:new double[]{0,l.height*.7,l.height}){
      double x=frame.physicalFromBuffer.mapX(px,py),y=frame.physicalFromBuffer.mapY(px,py);
      check(Math.abs(frame.bufferFromPhysical.mapX(x,y)-px)<.001&&Math.abs(frame.bufferFromPhysical.mapY(x,y)-py)<.001,"same visual/input inverse at every animation frame");
      if(n==0)check(x>=bounds[0]-.01&&x<=bounds[2]+.01&&y>=bounds[1]-.01&&y<=bounds[3]+.01,"all tilted corners within cell");
     }
     if(n==10)check(frame.physicalFromBuffer.b==0,"main ends flat");
    }
    if(!l.landscape)check(skew==0,"portrait unchanged");
   }
  }
  System.out.println("SideTiltGeometryTest: "+checks+" checks passed");
 }
}
