package dev.colorsetp.mistep;

import android.content.res.Configuration;
import android.graphics.Rect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.BiPredicate;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Reflow owned app windows using tablet resources, retaining native window/input ownership. */
final class WorkspaceTabletMode {
    private static BiPredicate<Object,Integer> eligible;
    private static final Set<Object> configured = Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static boolean refreshing, enabled;
    private static int lastRotation=-1, lastWidth, lastHeight;

    static void install(ClassLoader loader, BiPredicate<Object,Integer> scope) {
        eligible=scope;
        // Resolve the new page before the native launch transaction snapshots its
        // configuration. Attachment may have resolved it before display ownership
        // was available; repairing it after onCreate schedules an avoidable relaunch.
        Class<?> supervisor=XposedHelpers.findClass("com.android.server.wm.ActivityTaskSupervisor",loader);
        XposedBridge.hookAllMethods(supervisor,"tryRealStartActivityInner",new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(p.args.length<2) return;
                prepareLaunch(p.args[1]);
            }
        });
        Class<?> activity=XposedHelpers.findClass("com.android.server.wm.ActivityRecord",loader);
        for(String name:new String[]{"getRequestedConfigurationOrientation","getMinAspectRatio","getMaxAspectRatio"}) {
            XposedBridge.hookAllMethods(activity,name,new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if(!applies(p.thisObject)) return;
                    if(name.equals("getRequestedConfigurationOrientation")) p.setResult(0);
                    else p.setResult(0f);
                }
            });
        }
        XposedBridge.hookAllMethods(activity,"shouldIgnoreOrientationRequests",new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(applies(p.thisObject)) p.setResult(true);
            }
        });
        XposedBridge.hookAllMethods(activity,"resolveFixedOrientationConfiguration",new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(applies(p.thisObject)) p.setResult(null);
            }
        });
        XposedBridge.hookAllMethods(activity,"getAppCompatDisplayInsets",new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(applies(p.thisObject)) p.setResult(null);
            }
        });
        XposedBridge.hookAllMethods(activity,"shouldCreateAppCompatDisplayInsets",new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if(applies(p.thisObject)) p.setResult(false);
            }
        });
        XposedBridge.hookAllMethods(activity,"resolveOverrideConfiguration",new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if(p.hasThrowable() || p.args.length!=1
                        || !(p.args[0] instanceof Configuration parent)) return;
                try {
                    // getWindowingMode() still reports the previous merged mode here.
                    // Resolve ownership from the incoming parent and this activity's
                    // explicit override, before ConfigurationContainer merges the result.
                    Object window=XposedHelpers.getObjectField(parent,"windowConfiguration");
                    Object requested=XposedHelpers.callMethod(p.thisObject,"getRequestedOverrideConfiguration");
                    Object requestedWindow=XposedHelpers.getObjectField(requested,"windowConfiguration");
                    int mode=TabletWorkspacePolicy.resolvingMode(
                            (Integer)XposedHelpers.callMethod(requestedWindow,"getWindowingMode"),
                            (Integer)XposedHelpers.callMethod(window,"getWindowingMode"));
                    if(eligible!=null && eligible.test(p.thisObject,mode)) apply(p.thisObject,parent);
                }
                catch(Throwable e) { android.util.Log.e("MiStepProbe","tablet configuration unavailable",e); }
            }
        });
    }
    private static void prepareLaunch(Object activity) {
        if(!applies(activity)) return;
        try {
            Object parent=XposedHelpers.callMethod(activity,"getParent");
            if(parent==null) return;
            // Use the normal configuration merge. Never falsify the app's handled
            // configChanges or suppress a legitimate lifecycle callback.
            XposedHelpers.callMethod(activity,"onConfigurationChanged",
                    XposedHelpers.callMethod(parent,"getConfiguration"));
            Configuration ready=(Configuration)XposedHelpers.callMethod(activity,"getConfiguration");
            android.util.Log.i("MiStepProbe","tablet launch prepared density="+ready.densityDpi
                    +" dp="+ready.screenWidthDp+"x"+ready.screenHeightDp);
        } catch(Throwable e) { android.util.Log.w("MiStepProbe","tablet launch preparation unavailable",e); }
    }
    private static boolean applies(Object activity) {
        try { return eligible!=null && eligible.test(activity,
                (Integer)XposedHelpers.callMethod(activity,"getWindowingMode")); } catch(Throwable e) { return false; }
    }
    private static void apply(Object activity, Configuration parent) {
        Configuration resolved=(Configuration)XposedHelpers.callMethod(activity,"getResolvedOverrideConfiguration");
        Object parentWindow=XposedHelpers.getObjectField(parent,"windowConfiguration");
        Object display=XposedHelpers.callMethod(activity,"getDisplayContent");
        Rect physical=new Rect((Rect)XposedHelpers.callMethod(display,"getBounds"));
        Configuration displayConfig=(Configuration)XposedHelpers.callMethod(display,"getConfiguration");
        if(physical.isEmpty()) return;
        MiStepLayout geometry=MiStepLayout.of(physical.width(),physical.height(),true,displayConfig.densityDpi/160f);
        Rect bounds=new Rect(0,0,geometry.sideSourceWidth(),physical.height());
        Rect app=new Rect(bounds);
        int density=TabletWorkspacePolicy.density(bounds.width(),bounds.height(),displayConfig.densityDpi);
        if(density<=0) return;
        Object window=XposedHelpers.getObjectField(resolved,"windowConfiguration");
        XposedHelpers.callMethod(window,"setBounds",bounds);
        XposedHelpers.callMethod(window,"setAppBounds",app);
        XposedHelpers.callMethod(window,"setMaxBounds",bounds);
        resolved.densityDpi=density;
        resolved.screenWidthDp=TabletWorkspacePolicy.dp(app.width(),density);
        resolved.screenHeightDp=TabletWorkspacePolicy.dp(app.height(),density);
        resolved.smallestScreenWidthDp=TabletWorkspacePolicy.dp(Math.min(bounds.width(),bounds.height()),density);
        resolved.orientation=bounds.width()>bounds.height()?Configuration.ORIENTATION_LANDSCAPE:Configuration.ORIENTATION_PORTRAIT;
        int size=resolved.smallestScreenWidthDp>=720?Configuration.SCREENLAYOUT_SIZE_XLARGE:Configuration.SCREENLAYOUT_SIZE_LARGE;
        int longer=Math.max(resolved.screenWidthDp,resolved.screenHeightDp),shorter=Math.min(resolved.screenWidthDp,resolved.screenHeightDp);
        resolved.screenLayout=(resolved.screenLayout & ~(Configuration.SCREENLAYOUT_SIZE_MASK|Configuration.SCREENLAYOUT_LONG_MASK))
                |size|(longer*3>=shorter*5?Configuration.SCREENLAYOUT_LONG_YES:Configuration.SCREENLAYOUT_LONG_NO);
        if(configured.add(activity)) android.util.Log.i("MiStepProbe","tablet window "+bounds+" density="+density
                +" dp="+resolved.screenWidthDp+"x"+resolved.screenHeightDp+" sw="+resolved.smallestScreenWidthDp);
    }
    /** Called under the WM lock at scene/rotation boundaries, never per surface frame. */
    static void refresh(Object display, boolean active, int rotation, Rect bounds) {
        if(eligible==null || refreshing || enabled==active && lastRotation==rotation
                && lastWidth==bounds.width() && lastHeight==bounds.height()) return;
        enabled=active;lastRotation=rotation;lastWidth=bounds.width();lastHeight=bounds.height();
        refreshing=true;
        try {
            Set<Object> candidates=Collections.newSetFromMap(new IdentityHashMap<>());
            candidates.addAll(configured);
            if(active) XposedHelpers.callMethod(display,"forAllActivities",(Consumer<Object>)a->{if(applies(a)) candidates.add(a);},true);
            for(Object a:new ArrayList<>(candidates)) {
                try {
                    Object parent=XposedHelpers.callMethod(a,"getParent");
                    if(parent!=null) {
                        XposedHelpers.callMethod(a,"onConfigurationChanged",XposedHelpers.callMethod(parent,"getConfiguration"));
                        XposedHelpers.callMethod(a,"ensureActivityConfiguration");
                    }
                } catch(Throwable e) { android.util.Log.w("MiStepProbe","tablet refresh skipped detached activity",e); }
                if(!applies(a)) configured.remove(a);
            }
        } catch(Throwable e) { android.util.Log.w("MiStepProbe","tablet refresh unavailable",e); }
        finally { refreshing=false; }
    }
}
