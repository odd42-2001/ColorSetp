"""Exercise the actual event-driven status bar against view/lifecycle fakes."""
from pathlib import Path
import os, subprocess, sys
root=Path(__file__).resolve().parents[2]
out=Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
s=(root/'module/src/main/java/dev/colorsetp/mistep/WorkspaceStatusBar.java').read_text(encoding='utf-8')
production=s[s.index('final class WorkspaceStatusBar'):].replace('final class WorkspaceStatusBar','static final class WorkspaceStatusBar',1)
harness=r'''
package dev.colorsetp.mistep;
import java.util.*;
public class WorkspaceStatusIdleRegression {
 static int checks,delays;
 static void check(boolean b,String reason){checks++;if(!b)throw new AssertionError(reason);}
 static class Looper {static final Looper MAIN=new Looper();static Looper getMainLooper(){return MAIN;}static Looper myLooper(){return MAIN;}}
 static class Handler {Handler(Looper l){}boolean post(Runnable r){r.run();return true;}void postDelayed(Runnable r,long ms){delays++;}}
 static class Display {static final int DEFAULT_DISPLAY=0;int id;int getDisplayId(){return id;}}
 static class WindowManager {static class LayoutParams {static final int TYPE_STATUS_BAR=2000;int type=2000;}}
 static class ViewTreeObserver {
  interface OnPreDrawListener {boolean onPreDraw();}
  List<OnPreDrawListener> listeners=new ArrayList<>();boolean isAlive(){return true;}
  void addOnPreDrawListener(OnPreDrawListener x){listeners.add(x);}
  void removeOnPreDrawListener(OnPreDrawListener x){listeners.remove(x);}
  void frame(){for(OnPreDrawListener l:new ArrayList<>(listeners))l.onPreDraw();}
 }
 static class View {
  float alpha=.7f;Display display=new Display();Object attrs=new WindowManager.LayoutParams();ViewTreeObserver observer=new ViewTreeObserver();
  float getAlpha(){return alpha;}void setAlpha(float a){alpha=a;}Object getLayoutParams(){return attrs;}
  Display getDisplay(){return display;}ViewTreeObserver getViewTreeObserver(){return observer;}
 }
 static class WindowInspector {
  static List<View> views=new ArrayList<>();static java.util.function.Consumer<List<View>> listener;
  static void addGlobalWindowViewsListener(java.util.concurrent.Executor e,java.util.function.Consumer<List<View>> l){listener=l;}
  static List<View> getGlobalWindowViews(){return views;}
  static void update(View... v){views=Arrays.asList(v);listener.accept(views);}
 }
 static class MiStepHost {static boolean active,landscape,locked;static boolean hideLandscapeStatusBar(){return active&&landscape&&!locked;}}
 static class LandscapePanelReveal {static boolean expanded;static boolean isExpanded(){return expanded;}}
 public static void main(String[] args){
  View nativeBar=new View(),otherDisplay=new View(),otherType=new View();
  otherDisplay.display.id=1;((WindowManager.LayoutParams)otherType.attrs).type=2040;
  WindowInspector.views=Arrays.asList(nativeBar,otherDisplay,otherType);
  WorkspaceStatusBar.install();
  check(delays==0,"installation must not start polling");
  check(nativeBar.alpha==.7f,"idle native alpha unchanged");
  MiStepHost.active=true;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==.7f,"portrait workspace retains native status bar");
  MiStepHost.landscape=true;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==0f,"landscape entry hides status bar synchronously");
  LandscapePanelReveal.expanded=true;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==.7f,"native shade reveal restores bar while expanded");
  LandscapePanelReveal.expanded=false;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==0f,"native shade collapse hides landscape bar again");
  check(otherDisplay.alpha==.7f&&otherType.alpha==.7f,"only default-display status bar affected");
  nativeBar.alpha=.9f;nativeBar.observer.frame();check(nativeBar.alpha==0f,"native redraw remains hidden during workspace");
  MiStepHost.landscape=false;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==.7f,"rotate to portrait restores native alpha");
  nativeBar.alpha=.8f;MiStepHost.landscape=true;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==0f,"rotate back to landscape hides again");
  MiStepHost.locked=true;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==.8f,"locking restores the latest native alpha");
  MiStepHost.locked=false;WorkspaceStatusBar.stateChanged();
  check(nativeBar.alpha==0f,"active landscape resumes hiding");
  MiStepHost.active=false;WorkspaceStatusBar.stateChanged();
  nativeBar.alpha=.7f;MiStepHost.active=true;WorkspaceStatusBar.stateChanged();
  MiStepHost.active=false;WorkspaceStatusBar.stateChanged();check(nativeBar.alpha==.7f,"exit restores captured alpha without waiting for timer");
  MiStepHost.active=true;WorkspaceStatusBar.stateChanged();
  WindowInspector.update(otherDisplay,otherType);
  check(nativeBar.alpha==.7f&&nativeBar.observer.listeners.isEmpty(),"detached bar restored and listener removed");
  View replacement=new View();WindowInspector.update(replacement);
  check(replacement.alpha==0f,"replacement bar follows active state");
  MiStepHost.active=false;WorkspaceStatusBar.stateChanged();check(replacement.alpha==.7f,"screen off/exit restores replacement");
  check(delays==0,"all lifecycle changes require zero periodic callbacks");
  System.out.println("WorkspaceStatusIdleRegression: "+checks+" checks passed");
 }
'''+production+'\n}\n'
test=out/'WorkspaceStatusIdleRegression.java';test.write_text(harness,encoding='utf-8')
jdk=Path(os.environ['MISTEP_JAVA_BIN'])
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),str(test)],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.WorkspaceStatusIdleRegression'],check=True)
