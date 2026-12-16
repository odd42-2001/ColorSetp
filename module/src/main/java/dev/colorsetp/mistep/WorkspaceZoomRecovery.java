package dev.colorsetp.mistep;

import android.view.WindowManager;
import java.util.Map;
import de.robv.android.xposed.XposedHelpers;

/** Read-only reflection helpers. Every tree/spec read requires the real WM global lock. */
final class WorkspaceZoomRecovery {
    private WorkspaceZoomRecovery() {}

    static void requireLock(Object lock) {
        if (lock == null || !Thread.holdsLock(lock))
            throw new IllegalStateException("workspace zoom observation requires the WM global lock");
    }

    static Object hostLocked(Object display, Object lock) {
        requireLock(lock);
        Object service = XposedHelpers.getObjectField(display, "mWmService");
        Object windows = XposedHelpers.getObjectField(service, "mWindowMap");
        if (!(windows instanceof Map)) return null;
        for (Object window : ((Map<?, ?>) windows).values()) {
            if (window == null || XposedHelpers.callMethod(window, "getDisplayContent") != display) continue;
            WindowManager.LayoutParams attrs = (WindowManager.LayoutParams)
                    XposedHelpers.getObjectField(window, "mAttrs");
            if (attrs != null && "com.android.systemui".equals(attrs.packageName)
                    && attrs.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    && "MiStepHost".contentEquals(attrs.getTitle())
                    && Boolean.TRUE.equals(XposedHelpers.callMethod(window, "isVisible"))) return window;
        }
        return null;
    }

    /** Local policy queries only; Binder/service admission is sampled outside this lock. */
    static boolean awakeUnlockedLocked(Object display, Object lock) {
        requireLock(lock);
        if (XposedHelpers.getBooleanField(display, "mSleeping")) return false;
        Object service = XposedHelpers.getObjectField(display, "mWmService");
        Object policy = XposedHelpers.getObjectField(service, "mPolicy");
        return Boolean.FALSE.equals(XposedHelpers.callMethod(policy, "isKeyguardLocked"));
    }

    static float[] tupleLocked(Object display, Object lock) {
        requireLock(lock);
        Object spec = XposedHelpers.getObjectField(display, "mMagnificationSpec");
        return spec == null ? new float[]{1f, 0f, 0f} : new float[]{
                XposedHelpers.getFloatField(spec, "scale"),
                XposedHelpers.getFloatField(spec, "offsetY"),
                XposedHelpers.getFloatField(spec, "offsetX")};
    }
}
