package dev.colorsetp.mistep;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.IdentityHashMap;
import java.util.Map;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
/** Observe native shade lifetime; temporary reveal never changes application insets. */
final class LandscapePanelReveal {
    private static final Map<Object,Boolean> panels=new IdentityHashMap<>();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static boolean pending;
    private static int generation;
    static boolean isExpanded(){return pending||panels.containsValue(Boolean.TRUE);}
    static void install(ClassLoader loader) {
        for(String name:new String[]{"com.android.systemui.shade.NotificationShadeWindowControllerImpl",
                "com.android.systemui.shade.ShadeExpansionStateManager"}) {
            Class<?> type=XposedHelpers.findClassIfExists(name,loader);
            if(type==null)continue;
            String method=name.endsWith("Impl")?"setPanelVisible":"onPanelExpansionChanged";
            XposedBridge.hookAllMethods(type,method,new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if(p.hasThrowable()||p.args.length==0)return;
                    boolean visible=p.args[0] instanceof Boolean?(Boolean)p.args[0]
                            :p.args[0] instanceof Float&&(Float)p.args[0]>.001f;
                    if(p.args.length>1&&Boolean.TRUE.equals(p.args[1]))visible=true;
                    panels.put(p.thisObject,visible);if(visible)pending=false;
                    WorkspaceStatusBar.stateChanged();
                }
            });
        }
    }
    static void open(Context context,boolean controls) {
        if(isExpanded()||!MiStepHost.hideLandscapeStatusBar())return;
        final int ticket=++generation;
        pending=true;WorkspaceStatusBar.stateChanged();
        try {
            Object status=context.getSystemService("statusbar");
            if(controls) XposedHelpers.callMethod(status,"expandSettingsPanel",(Object)null);
            else XposedHelpers.callMethod(status,"expandNotificationsPanel");
            android.util.Log.i("MiStepProbe","landscape top swipe opened native "+(controls?"controls":"notifications"));
        }catch(Throwable e){
            pending=false;WorkspaceStatusBar.stateChanged();
            android.util.Log.w("MiStepProbe","native notifications unavailable",e);
        }
        main.postDelayed(()->{if(generation==ticket){pending=false;WorkspaceStatusBar.stateChanged();}},2000L);
    }
}
