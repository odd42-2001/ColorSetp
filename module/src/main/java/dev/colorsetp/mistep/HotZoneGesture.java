package dev.colorsetp.mistep;

import android.content.Context;
import android.graphics.Point;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.WindowManager;
import java.lang.reflect.Proxy;
import de.robv.android.xposed.XposedHelpers;

/** Spy channel: taps retain their original target. Only an accepted swipe pilfers. */
public final class HotZoneGesture {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static HotZoneGesture instance;
    private final Context context;
    private final Runnable trigger;
    private final CornerSwipe swipe = new CornerSwipe();
    private final LandscapeShadeSwipe shadeSwipe = new LandscapeShadeSwipe();
    private final Point gestureSize = new Point();
    private final WindowManager windowManager;
    private float density;
    private int gestureRotation, touchSlop;
    private long claimedDownTime = Long.MIN_VALUE, releasedDownTime = Long.MIN_VALUE;
    private Object monitor, receiver;
    private boolean enabled;
    private float downX,downY,lastX,lastY;
    private int sideSlot=-1;
    private boolean held,cornerActive,closing;
    private boolean exitTapCandidate;
    private long lastExitTapTime;
    private float lastExitTapX, lastExitTapY;
    private final Runnable hold = () -> {
        if(sideSlot<1 || !enabled || !MiStepHost.beginHeldSideGesture(sideSlot)) return;
        if(!pilferPointers()){MiStepHost.cancelHeldSideGesture();return;}
        held=true;
    };

    private HotZoneGesture(Context context, Runnable trigger) {
        this.context = context;
        this.trigger = trigger;
        windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }
    public static void install(Context context, Runnable trigger) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            MAIN.post(() -> install(context, trigger));
            return;
        }
        if (instance != null) return;
        HotZoneGesture g = new HotZoneGesture(context, trigger);
        try {
            ClassLoader cl = context.getClassLoader();
            Class<?> compat = XposedHelpers.findClass(
                    "com.android.systemui.shared.system.InputMonitorCompat", cl);
            Class<?> listener = XposedHelpers.findClass(
                    "com.android.systemui.shared.system.InputChannelCompat$InputEventListener", cl);
            g.monitor = XposedHelpers.newInstance(compat, "MiStepGesture", 0);
            Object proxy = Proxy.newProxyInstance(listener.getClassLoader(), new Class<?>[]{listener},
                    (self, method, args) -> {
                        // Target receiver ACKs after returning. Never throw out of this callback.
                        try {
                            if ("onInputEvent".equals(method.getName()) && args != null
                                    && args.length == 1 && args[0] instanceof MotionEvent) {
                                g.onMotion((MotionEvent) args[0]);
                            } else if ("toString".equals(method.getName())) return "MiStepGestureListener";
                            else if ("hashCode".equals(method.getName())) return System.identityHashCode(self);
                            else if ("equals".equals(method.getName())) return self == args[0];
                        } catch (Throwable error) {
                            g.reset();
                            log("gesture callback stopped: " + error);
                        }
                        return null;
                    });
            g.receiver = XposedHelpers.callMethod(g.monitor, "getInputReceiver",
                    Looper.getMainLooper(), Choreographer.getInstance(), proxy);
            if (g.receiver == null) throw new IllegalStateException("no receiver");
            g.enabled = true;
            instance = g;
            CornerPanelGate.install();
            log("gesture spy installed; no touch overlay; tap pass-through enabled");
        } catch (Throwable error) {
            g.dispose();
            log("gesture spy unavailable: " + error);
        }
    }
    private void onMotion(MotionEvent e) {
        if(RecentAppsPopup.isShowing()){reset();return;}
        int action=e.getActionMasked();
        if(!enabled || (action == MotionEvent.ACTION_DOWN
                && !Integer.valueOf(0).equals(XposedHelpers.callMethod(e,"getDisplayId")))
                || !e.isFromSource(InputDevice.SOURCE_TOUCHSCREEN))return;
        if(action==MotionEvent.ACTION_DOWN)MiStepClipboard.dismissOutside(e.getRawX(),e.getRawY());
        if(action==MotionEvent.ACTION_DOWN){
            reset();
            // Geometry is stable for this stream; rotation rebinds the receiver.
            // Avoid a Display query, Point allocation and service lookup on every MOVE.
            windowManager.getDefaultDisplay().getRealSize(gestureSize);
            gestureRotation = windowManager.getDefaultDisplay().getRotation();
            density=context.getResources().getDisplayMetrics().density;
            touchSlop=android.view.ViewConfiguration.get(context).getScaledTouchSlop();
            downX=lastX=e.getRawX();downY=lastY=e.getRawY();
            closing=MiStepHost.hostSceneActive();
            shadeSwipe.down(closing && !LandscapePanelReveal.isExpanded(),e.getPointerCount(),
                    e.getPointerId(0),lastX,lastY,gestureSize.x,gestureSize.y,density);
            exitTapCandidate=MiStepHost.landscapeExitArea(lastX,lastY);
            sideSlot=MiStepHost.sideSlotAt(lastX,lastY);
            boolean corner = lastY < 80*density && (lastX < 80*density
                    || lastX >= gestureSize.x-80*density);
            if (!corner && sideSlot < 1 && !exitTapCandidate && !shadeSwipe.isCandidate()) return;
            if(!MiStepEntryGuard.canOpen(context)){reset();return;}
            if(sideSlot>0){MAIN.postDelayed(hold,200);return;}
            swipe.down(e.getPointerId(0),e.getPointerCount(),lastX,lastY,e.getEventTime(),gestureSize.x,gestureSize.y,
                    gestureRotation,Math.round(80*density),Math.round(10*density),Math.round(8*density));
            return;
        }
        if (sideSlot < 1 && !exitTapCandidate && !cornerActive && !swipe.isCandidate() && !shadeSwipe.isCandidate()) return;
        lastX=e.getRawX();lastY=e.getRawY();
        if(action==MotionEvent.ACTION_CANCEL || action==MotionEvent.ACTION_POINTER_DOWN || action==MotionEvent.ACTION_POINTER_UP){reset();return;}
        if(action==MotionEvent.ACTION_MOVE){
            if(!cornerActive && shadeSwipe.move(e.getPointerCount(),e.getPointerId(0),lastX,lastY)) {
                if(pilferPointers()) {
                    boolean controls=LandscapeShadeSwipe.opensControls(downX,gestureSize.x);
                    releaseCornerToSystem(e.getDownTime());reset();LandscapePanelReveal.open(context,controls);return;
                }
            }
            if(sideSlot>0){
                if(!held && Math.hypot(lastX-downX,lastY-downY)>touchSlop){
                    MAIN.removeCallbacks(hold);sideSlot=-1;
                }
                return;
            }
            if(!cornerActive && releasedDownTime != e.getDownTime()
                    && swipe.move(e.getPointerId(0),e.getPointerCount(),lastX,lastY,e.getEventTime(),
                            gestureSize.x,gestureSize.y,gestureRotation)){
                if (!claimCorner(e.getDownTime(), swipe.sign())) reset();
            }
        }else if(action==MotionEvent.ACTION_UP){
            MAIN.removeCallbacks(hold);
            if (exitTapCandidate && !cornerActive && !held
                    && MiStepHost.landscapeExitArea(lastX,lastY)
                    && Math.hypot(lastX-downX,lastY-downY) <= 12*density) {
                long now=e.getEventTime();
                if (lastExitTapTime>0 && now-lastExitTapTime<=android.view.ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(lastX-lastExitTapX,lastY-lastExitTapY)<=32*density) {
                    lastExitTapTime=0;
                    MiStepHost.exitFromLandscapeGesture();
                } else { lastExitTapTime=now; lastExitTapX=lastX; lastExitTapY=lastY; }
            }
            if(held && Math.hypot(lastX-downX,lastY-downY)>=24*density){
                MiStepHost.finishHeldSideGesture(lastX,lastY);
            }
            reset();
        }
    }
    static boolean admitsPanelGesture() {
        HotZoneGesture g = instance;
        return g != null && g.enabled && !RecentAppsPopup.isShowing()
                && MiStepEntryGuard.canOpen(g.context);
    }
    static boolean cornerClaimed(long downTime) {
        return instance != null && instance.claimedDownTime == downTime;
    }
    static void releaseCornerToSystem(long downTime) {
        if (instance != null && instance.claimedDownTime != downTime)
            instance.releasedDownTime = downTime;
    }
    static boolean claimCorner(long downTime, int sign) {
        HotZoneGesture g = instance;
        if (g == null || !g.enabled || g.releasedDownTime == downTime) return false;
        if (g.claimedDownTime == downTime) return true;
        if (!MiStepEntryGuard.canOpen(g.context) || !g.pilferPointers()) return false;
        g.claimedDownTime = downTime;
        g.cornerActive = true;
        if (!MiStepHost.hostSceneActive()) MiStepHost.setPendingMainSide(sign > 0);
        log("corner claimed side=" + sign + " downTime=" + downTime);
        g.trigger.run();
        return true;
    }
    private boolean pilferPointers() {
        try {
            Object platform = XposedHelpers.getObjectField(monitor, "mInputMonitor");
            XposedHelpers.callMethod(platform, "pilferPointers");
            return true;
        } catch (Throwable error) {
            log("pilfer failed; no trigger: " + error);
            return false;
        }
    }

    private void reset() {
        MAIN.removeCallbacks(hold);
        MiStepHost.cancelHeldSideGesture();
        sideSlot=-1;held=false;cornerActive=false;exitTapCandidate=false;
        swipe.reset();
        shadeSwipe.reset();
    }
    public static boolean isAttached() {
        return instance != null && instance.enabled && instance.receiver != null;
    }
    /** Rebind the spy surface after rotation so its input transform matches the display. */
    static void onDisplayGeometryChanged() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            MAIN.post(HotZoneGesture::onDisplayGeometryChanged);
            return;
        }
        HotZoneGesture old = instance;
        if (old == null) return;
        Context ctx = old.context;
        Runnable callback = old.trigger;
        old.dispose();
        instance = null;
        install(ctx, callback);
        log("gesture spy rebound after display rotation");
    }
    public static void raiseAll(Context context) {
        WorkspaceStatusBar.stateChanged();
        if (instance != null) { instance.reset(); instance.enabled = true; }
    }
    public static void suspend() {
        WorkspaceStatusBar.stateChanged();
        if (instance != null) { instance.enabled = false; instance.reset(); }
    }
    private void dispose() {
        enabled = false;
        reset();
        if (receiver != null) {
            try { XposedHelpers.callMethod(receiver, "dispose"); }
            catch (Throwable e) { log("receiver dispose: " + e); }
            finally { receiver = null; }
        }
        if (monitor != null) {
            try { XposedHelpers.callMethod(monitor, "dispose"); }
            catch (Throwable e) { log("monitor dispose: " + e); }
            finally { monitor = null; }
        }
    }
    private static void log(String message) { android.util.Log.i("MiStepProbe", message); }
}
