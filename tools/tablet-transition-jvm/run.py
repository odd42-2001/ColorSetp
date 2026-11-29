"""Exercise the production configuration hook with a stale merged role during WCT."""
from pathlib import Path
import os,subprocess,sys
r=Path(__file__).resolve().parents[2];out=Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
s=(r/'module/src/main/java/dev/colorsetp/mistep/WorkspaceTabletMode.java').read_text(encoding='utf-8')
production=s[s.index('final class WorkspaceTabletMode'):].replace('final class WorkspaceTabletMode','static final class WorkspaceTabletMode',1).replace('android.util.Log.','Log.')
harness=r'''
package dev.colorsetp.mistep;
import java.util.*;import java.util.function.*;import java.lang.reflect.*;
public class TabletTransitionRegression {
 static int checks;static boolean active=true,owned;
 static void check(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 static class Rect {int left,top,right,bottom;Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}Rect(Rect r){this(r.left,r.top,r.right,r.bottom);}int width(){return right-left;}int height(){return bottom-top;}boolean isEmpty(){return width()<=0||height()<=0;}void set(Rect r){left=r.left;top=r.top;right=r.right;bottom=r.bottom;}boolean intersect(Rect r){left=Math.max(left,r.left);top=Math.max(top,r.top);right=Math.min(right,r.right);bottom=Math.min(bottom,r.bottom);return !isEmpty();}}
 static class Window {int mode;Rect bounds=new Rect(0,0,3120,1440),app=new Rect(bounds),max=new Rect(bounds);int getWindowingMode(){return mode;}Rect getBounds(){return bounds;}Rect getAppBounds(){return app;}void setBounds(Rect r){bounds=new Rect(r);}void setAppBounds(Rect r){app=new Rect(r);}void setMaxBounds(Rect r){max=new Rect(r);}}
 static class Configuration {static final int ORIENTATION_LANDSCAPE=2,ORIENTATION_PORTRAIT=1,SCREENLAYOUT_SIZE_XLARGE=4,SCREENLAYOUT_SIZE_LARGE=3,SCREENLAYOUT_SIZE_MASK=15,SCREENLAYOUT_LONG_MASK=48,SCREENLAYOUT_LONG_YES=32,SCREENLAYOUT_LONG_NO=16;Window windowConfiguration=new Window();int densityDpi=600,screenWidthDp=832,screenHeightDp=384,smallestScreenWidthDp=384,orientation=2,screenLayout=2;}
 static class Parent {Configuration config=new Configuration();Parent(){config.windowConfiguration.mode=1;}Configuration getConfiguration(){return config;}}
 static class Display {Configuration getConfiguration(){return new Configuration();} Rect getBounds(){return new Rect(0,0,3120,1440);}}
 static class Activity {Object getDisplayContent(){return new Display();}Parent parent=new Parent();int prepares;Object getParent(){return parent;}Configuration getConfiguration(){return resolved;}void onConfigurationChanged(Configuration c){prepares++;resolve(this,c.windowConfiguration.mode);}int oldMode=6;Configuration requested=new Configuration(),resolved=new Configuration();int getWindowingMode(){return oldMode;}Configuration getRequestedOverrideConfiguration(){return requested;}Configuration getResolvedOverrideConfiguration(){return resolved;}}
 static class Log {static void i(String a,String b){}static void e(String a,String b,Throwable t){throw new AssertionError(b,t);}static void w(String a,String b,Throwable t){throw new AssertionError(b,t);}}
 static class XC_MethodHook {static class MethodHookParam {Object thisObject;Object[] args;Object result;boolean hasThrowable(){return false;}void setResult(Object r){result=r;}}protected void beforeHookedMethod(MethodHookParam p){}protected void afterHookedMethod(MethodHookParam p){}}
 static class XposedBridge {static Map<String,XC_MethodHook> hooks=new HashMap<>();static void hookAllMethods(Class<?> c,String n,XC_MethodHook h){hooks.put(n,h);}}
 static class XposedHelpers {
  static Class<?> findClass(String n,ClassLoader c){return Activity.class;}
  static Object getObjectField(Object o,String n){try{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}catch(Exception e){throw new RuntimeException(e);}}
  static Object callMethod(Object o,String n,Object... args){try{for(Method m:o.getClass().getDeclaredMethods())if(m.getName().equals(n)&&m.getParameterCount()==args.length){m.setAccessible(true);return m.invoke(o,args);}throw new NoSuchMethodException(n);}catch(Exception e){throw new RuntimeException(e);}}
 }
 static void resolve(Activity a,int incoming){Configuration parent=new Configuration();parent.windowConfiguration.mode=incoming;XC_MethodHook.MethodHookParam p=new XC_MethodHook.MethodHookParam();p.thisObject=a;p.args=new Object[]{parent};XposedBridge.hooks.get("resolveOverrideConfiguration").afterHookedMethod(p);}
 public static void main(String[] args){
  WorkspaceTabletMode.install(TabletTransitionRegression.class.getClassLoader(),(a,mode)->TabletWorkspacePolicy.applies(active,true,1,true,1,mode,owned));
  Activity promotion=new Activity();owned=false;resolve(promotion,1);
  check(promotion.oldMode==6,"fixture keeps old merged multi-window mode during resolution");
  check(promotion.resolved.densityDpi==384,"promotion keeps tablet density after side bit clears");
  check(promotion.resolved.smallestScreenWidthDp==600,"promotion retains tablet resource bucket");
  int viewport=MiStepLayout.of(3120,1440,true,600/160f).sideSourceWidth();
  check(promotion.resolved.screenWidthDp==TabletWorkspacePolicy.dp(viewport,384)&&promotion.resolved.screenHeightDp==600,"promotion retains viewport dp");
  check(promotion.resolved.windowConfiguration.bounds.width()==viewport,"promotion retains shared pane aspect viewport");
  Activity adoption=new Activity();adoption.oldMode=1;owned=true;resolve(adoption,6);
  check(adoption.resolved.densityDpi==384,"adoption retains identical resources");
  Activity foreign=new Activity();owned=false;resolve(foreign,6);check(foreign.resolved.densityDpi==600,"unowned multi-window unchanged");
  Activity nativeFreeform=new Activity();nativeFreeform.requested.windowConfiguration.mode=5;owned=true;resolve(nativeFreeform,1);check(nativeFreeform.resolved.densityDpi==600,"explicit native freeform override unchanged");
  Activity inactive=new Activity();active=false;resolve(inactive,1);check(inactive.resolved.densityDpi==600,"inactive or portrait scope unchanged");
  active=true;owned=false;
  Activity fresh=new Activity();fresh.oldMode=1;
  XC_MethodHook.MethodHookParam launch=new XC_MethodHook.MethodHookParam();launch.args=new Object[]{null,fresh,null,null,true};
  XposedBridge.hooks.get("tryRealStartActivityInner").beforeHookedMethod(launch);
  check(fresh.prepares==1&&fresh.resolved.densityDpi==384,"new page is tablet-configured before native launch snapshot");
  Activity free=new Activity();free.oldMode=5;launch.args[1]=free;XposedBridge.hooks.get("tryRealStartActivityInner").beforeHookedMethod(launch);
  check(free.prepares==0,"native freeform launch untouched");
  active=false;launch.args[1]=fresh;XposedBridge.hooks.get("tryRealStartActivityInner").beforeHookedMethod(launch);
  check(fresh.prepares==1,"inactive or portrait launch untouched");
  active=true;
  for(int mode:new int[]{1,6,5,2}) for(boolean side:new boolean[]{false,true}) {
   owned=side;Activity page=new Activity();page.oldMode=mode;page.parent.config.windowConfiguration.mode=mode;
   launch.args[1]=page;XposedBridge.hooks.get("tryRealStartActivityInner").beforeHookedMethod(launch);
   boolean expected=mode==1||mode==6&&side;
   check(page.prepares==(expected?1:0),"cold/new page launch covers all owned modes, excludes native freeform and PiP");
   if(expected) {
    check(page.resolved.densityDpi==384&&page.resolved.smallestScreenWidthDp==600,"first launch snapshot selects tablet resources");
    XposedBridge.hooks.get("tryRealStartActivityInner").beforeHookedMethod(launch);
    check(page.resolved.densityDpi==384,"subsequent launch preserves tablet selection");
   }
  }
  System.out.println("TabletTransitionRegression: "+checks+" checks passed");
 }
'''+production+'\n}\n'
test=out/'TabletTransitionRegression.java';test.write_text(harness,encoding='utf-8')
j=Path(os.environ['MISTEP_JAVA_BIN'])
subprocess.run([str(j/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),str(test),str(r/'module/src/main/java/dev/colorsetp/mistep/TabletWorkspacePolicy.java'),str(r/'module/src/main/java/dev/colorsetp/mistep/MiStepLayout.java')],check=True)
subprocess.run([str(j/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.TabletTransitionRegression'],check=True)
