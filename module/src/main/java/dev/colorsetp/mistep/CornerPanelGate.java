package dev.colorsetp.mistep;

import android.graphics.Point;
import android.view.Display;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.WeakHashMap;

/** Arbitrate native shade MOVE events before either panel can expand. */
final class CornerPanelGate {
    private static boolean installed;
    private static final WeakHashMap<View, Stream> streams = new WeakHashMap<>();
    private static final class Stream {
        final CornerSwipe swipe = new CornerSwipe();
        final Point size = new Point();
        long downTime;
        int rotation;
        boolean cancelled;
    }

    static void install() {
        if (installed) return;
        try {
            XposedHelpers.findAndHookMethod(View.class, "dispatchPointerEvent", MotionEvent.class,
                    new XC_MethodHook(60) {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    View view = (View) p.thisObject;
                    if (!(view.getLayoutParams() instanceof WindowManager.LayoutParams attrs)
                            || (attrs.type != WindowManager.LayoutParams.TYPE_STATUS_BAR
                                && attrs.type != 2040)) return;
                    MotionEvent event = (MotionEvent) p.args[0];
                    if (!event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) return;
                    Display display = view.getDisplay();
                    if (display == null || display.getDisplayId() != Display.DEFAULT_DISPLAY) return;
                    try { dispatch(p, view, display, event); }
                    catch (Throwable error) {
                        streams.remove(view);
                        HotZoneGesture.releaseCornerToSystem(event.getDownTime());
                        android.util.Log.w("MiStepProbe", "corner panel gate released", error);
                    }
                }
            });
            installed = true;
            android.util.Log.i("MiStepProbe", "corner panel gate installed: diagonal/shade exclusive");
        } catch (Throwable error) {
            android.util.Log.w("MiStepProbe", "corner panel gate unavailable", error);
        }
    }

    private static void dispatch(XC_MethodHook.MethodHookParam p, View view, Display display,
            MotionEvent event) throws Throwable {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            streams.remove(view);
            if (!HotZoneGesture.admitsPanelGesture()) return;
            Stream stream = new Stream();
            display.getRealSize(stream.size);
            stream.rotation = display.getRotation();
            stream.downTime = event.getDownTime();
            float density = view.getResources().getDisplayMetrics().density;
            stream.swipe.down(event.getPointerId(0), event.getPointerCount(),
                    event.getRawX(), event.getRawY(), event.getEventTime(),
                    stream.size.x, stream.size.y, stream.rotation,
                    Math.round(80*density), Math.round(10*density), Math.round(8*density));
            if (stream.swipe.isCandidate()) streams.put(view, stream);
            // Native DOWN is retained for normal taps/long presses. Only the
            // undecided slop-sized MOVEs are held; no event injection or replay.
            return;
        }
        Stream stream = streams.get(view);
        if (stream == null || stream.downTime != event.getDownTime()) return;
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
            streams.remove(view);
            if (stream.cancelled) p.setResult(true);
            return;
        }
        if (action != MotionEvent.ACTION_MOVE) {
            streams.remove(view);
            HotZoneGesture.releaseCornerToSystem(stream.downTime);
            return;
        }
        boolean claimed = HotZoneGesture.cornerClaimed(stream.downTime);
        if (!claimed) {
            boolean accepted = stream.swipe.move(event.getPointerId(0), event.getPointerCount(),
                    event.getRawX(), event.getRawY(), event.getEventTime(),
                    stream.size.x, stream.size.y, display.getRotation());
            if (accepted) claimed = HotZoneGesture.claimCorner(stream.downTime, stream.swipe.sign());
            if (!claimed && !stream.swipe.isCandidate()) {
                streams.remove(view);
                HotZoneGesture.releaseCornerToSystem(stream.downTime);
                return; // Downward motion continues through the native panel unchanged.
            }
        }
        if (claimed && !stream.cancelled) {
            stream.cancelled = true;
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            try { XposedBridge.invokeOriginalMethod(p.method, view, new Object[]{cancel}); }
            finally { cancel.recycle(); }
        }
        p.setResult(true);
    }
}
