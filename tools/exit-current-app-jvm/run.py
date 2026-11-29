"""Run actual workspace-exit entry and parking methods with task lifecycle fakes."""
from pathlib import Path
import os,sys,subprocess
root=Path(__file__).resolve().parents[2];out=Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
source=(root/'module/src/main/java/dev/colorsetp/mistep/MiStepHost.java').read_text(encoding='utf-8')
def method(signature):
    start=source.index(signature);brace=source.index('{',start);end=brace+1;depth=1
    while depth:depth+=(source[end]=='{')-(source[end]=='}');end+=1
    return source[start:end]
methods='\n'.join(method(s) for s in ['    private void parkNext(int index)', '    static void exitFromLandscapeGesture()'])
exit_body=method('                @Override public void onExit()').replace('@Override ','')
harness=r'''
package dev.colorsetp.mistep;
import java.util.function.Consumer;
public class ExitCurrentAppRegression {
 static int checks;static void check(boolean v,String reason){checks++;if(!v)throw new AssertionError(reason);}
 static class View {static final int GONE=8;int visibility;void setVisibility(int value){visibility=value;}}
 static class Layout {boolean landscape=true;}
 static class Slot {boolean occupied,parked;Object taskToken;}
 static class MiStepHost {
  static final int ACTIVE=1,SUSPENDED=2,RESUMING=3,SLOT_COUNT=4;
  static MiStepHost sInstance;
  int scene=ACTIVE,sceneEpoch=7,returns,mainTask=101,resumes;boolean mirror=true,fail;
  View root=new View();Layout layout=new Layout();Slot[]slots={new Slot(),new Slot(),new Slot(),new Slot()};String reason;
  void setMirrorLayerVisible(boolean visible){mirror=visible;}
  void publishDesktopSideTasks(){}void log(String s){}String describeTasks(){return "fixture";}
  void suspendSession(String r){reason=r;}
  void setWorkspaceAlpha(float a){}void writeZoom(boolean b){}void setZoomState(boolean b){}
  void resumeNext(int i,long e){resumes++;}
  void returnToSystem(Slot slot,boolean foreground,Runnable success,Consumer<String> failure){
   check(!foreground,"side tasks must be returned behind the current main app");
   if(fail){failure.accept("fixture failure");return;}
   returns++;slot.parked=true;success.run();
  }
'''+methods+exit_body+r'''
 }
 public static void main(String[]args){
  MiStepHost h=new MiStepHost();h.parkNext(1);
  check(h.scene==MiStepHost.SUSPENDED&&h.root.visibility==View.GONE&&!h.mirror,"empty exit removes workspace");
  check(h.mainTask==101,"empty exit preserves current main identity");
  h=new MiStepHost();for(int i=1;i<4;i++){h.slots[i].occupied=true;h.slots[i].taskToken=new Object();}h.parkNext(1);
  check(h.returns==3,"all side tasks returned alive");
  check(h.mainTask==101&&h.scene==MiStepHost.SUSPENDED,"populated exit preserves current main");
  h=new MiStepHost();h.slots[1].occupied=true;h.slots[1].taskToken=new Object();h.fail=true;h.parkNext(1);
  check(h.scene==MiStepHost.RESUMING&&h.resumes==1,"failed side handback restores workspace instead of losing tasks");
  h=new MiStepHost();h.onExit();check("explicit-exit-current-app".equals(h.reason),"toolbar/double-tap delegates current-app exit");
  MiStepHost.sInstance=h;MiStepHost.exitFromLandscapeGesture();check("landscape-double-tap-exit".equals(h.reason),"landscape double tap uses same suspend flow");
  h.reason=null;h.layout.landscape=false;MiStepHost.exitFromLandscapeGesture();check(h.reason==null,"landscape gate preserves portrait entry");
  System.out.println("ExitCurrentAppRegression: "+checks+" checks passed");
 }
}
'''
test=out/'ExitCurrentAppRegression.java';test.write_text(harness,encoding='utf-8')
jdk=Path(os.environ['MISTEP_JAVA_BIN'])
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),str(test)],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.ExitCurrentAppRegression'],check=True)
