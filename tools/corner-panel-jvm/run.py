"""Execute the production panel-dispatch body against native event/claim fakes."""
from pathlib import Path
import os, subprocess, sys
root=Path(__file__).resolve().parents[2]
out=Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
source=(root/'module/src/main/java/dev/colorsetp/mistep/CornerPanelGate.java').read_text(encoding='utf-8')
start=source.index('    private static void dispatch(')
body=source[start:source.rfind('}')]
harness=r'''
package dev.colorsetp.mistep;
import java.util.WeakHashMap;
public class CornerPanelRegression {
 static int checks,cancels;
 static final WeakHashMap<View,Stream> streams=new WeakHashMap<>();
 static class Point {int x,y;}
 static class Stream {final CornerSwipe swipe=new CornerSwipe();final Point size=new Point();long downTime;int rotation;boolean cancelled;}
 static class Display {int rotation;void getRealSize(Point p){p.x=1440;p.y=3120;}int getRotation(){return rotation;}}
 static class Metrics {float density=3.75f;}
 static class Resources {Metrics getDisplayMetrics(){return new Metrics();}}
 static class View {Resources getResources(){return new Resources();}}
 static class MotionEvent {
  static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5;
  int action,pointers=1;float x,y;long downTime=1000,time;
  MotionEvent(int a,float x,float y,long t){action=a;this.x=x;this.y=y;time=t;}
  static MotionEvent obtain(MotionEvent e){MotionEvent n=new MotionEvent(e.action,e.x,e.y,e.time);n.downTime=e.downTime;return n;}
  void setAction(int a){action=a;}void recycle(){}
  int getActionMasked(){return action;}int getPointerCount(){return pointers;}int getPointerId(int i){return i;}
  float getRawX(){return x;}float getRawY(){return y;}long getDownTime(){return downTime;}long getEventTime(){return time;}
 }
 static class XC_MethodHook {static class MethodHookParam {boolean consumed;Object method;void setResult(Object result){consumed=true;}}}
 static class XposedBridge {static Object invokeOriginalMethod(Object method,View view,Object[] args){check(((MotionEvent)args[0]).action==3,"only CANCEL delivered to original");cancels++;return true;}}
 static class HotZoneGesture {
  static long claimed=-1,released=-1;static int claims;static boolean admitted=true,pilfer=true;
  static boolean admitsPanelGesture(){return admitted;}
  static boolean cornerClaimed(long t){return claimed==t;}
  static void releaseCornerToSystem(long t){if(claimed!=t)released=t;}
  static boolean claimCorner(long t,int sign){if(t==released||!pilfer)return false;if(t!=claimed){claimed=t;claims++;}return true;}
 }
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static View view=new View();static Display display=new Display();
 static boolean send(int action,float x,float y,long time)throws Throwable {
  XC_MethodHook.MethodHookParam p=new XC_MethodHook.MethodHookParam();dispatch(p,view,display,new MotionEvent(action,x,y,time));return p.consumed;
 }
 static void reset(){streams.clear();HotZoneGesture.claimed=-1;HotZoneGesture.released=-1;HotZoneGesture.claims=0;HotZoneGesture.pilfer=true;HotZoneGesture.admitted=true;display.rotation=0;cancels=0;}
 public static void main(String[] args)throws Throwable {
  for(int side:new int[]{1,-1}) {
   float x=side>0?30:1410;
   reset();check(!send(0,x,20,1000),"native DOWN retained");
   check(send(2,x+side*8,26,1020),"undecided MOVE held");
   check(send(2,x+side*48,50,1040),"diagonal MOVE suppressed");
   check(HotZoneGesture.claims==1&&cancels==1,"one claim and one native CANCEL");
   check(send(2,x+side*200,200,1080),"diagonal remains owned");
   check(cancels==1,"no repeated native CANCEL");
   check(send(1,x+side*200,200,1100),"owned UP cannot fling native shade");
   check(streams.isEmpty(),"owned stream removed");
   reset();send(0,x,20,1000);
   check(!send(2,x+side*4,120,1040),"vertical MOVE goes to native shade");
   check(!send(2,x+side*150,180,1080),"vertical then diagonal stays native");
   check(HotZoneGesture.claims==0&&HotZoneGesture.released==1000,"shade ownership is final");
   check(!send(1,x+side*150,180,1100),"native shade receives UP");
  }
  reset();send(0,30,20,1000);
  check(send(2,34,65,1040),"initial downward MOVE held while thumb turns");
  check(!send(2,75,135,1100),"mostly down curve belongs to shade");
  check(HotZoneGesture.claims==0&&cancels==0,"downward curve keeps native panel");
  reset();send(0,30,20,1000);check(!send(1,32,22,1080),"corner tap passes through");
  reset();send(0,700,20,1000);check(!send(2,750,80,1050),"middle status bar untouched");
  reset();HotZoneGesture.admitted=false;send(0,30,20,1000);check(!send(2,90,70,1050),"lockscreen untouched");
  reset();send(0,30,20,1000);check(!send(5,30,20,1020),"multitouch returned to native");
  check(!send(2,90,70,1050),"multitouch stream cannot revive");
  reset();send(0,30,20,1000);display.rotation=1;check(!send(2,90,70,1050),"rotation cancels pending candidate");
  reset();send(0,30,20,1000);HotZoneGesture.pilfer=false;check(!send(2,90,70,1050),"claim failure stays native");
  check(cancels==0,"failed claim does not cancel native target");
  reset();send(0,30,20,1000);HotZoneGesture.claimed=1000;check(send(2,35,25,1020),"monitor-first claim suppresses panel");
  check(cancels==1,"monitor-first claim cancels native DOWN");
  check(send(3,35,25,1030),"pilfer CANCEL is not forwarded twice");
  check(streams.isEmpty(),"pilfer terminal releases stream");
  System.out.println("CornerPanelRegression: "+checks+" checks passed");
 }
'''+body+'\n}\n'
test=out/'CornerPanelRegression.java';test.write_text(harness,encoding='utf-8')
jdk=Path(os.environ['MISTEP_JAVA_BIN'])
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),str(test),str(root/'module/src/main/java/dev/colorsetp/mistep/CornerSwipe.java')],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.CornerPanelRegression'],check=True)
