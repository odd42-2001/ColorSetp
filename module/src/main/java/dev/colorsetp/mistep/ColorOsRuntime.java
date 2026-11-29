package dev.colorsetp.mistep;
import android.os.Build;
import de.robv.android.xposed.XposedHelpers;

/** This experimental port only installs hooks on the intended ROM family and API. */
final class ColorOsRuntime {
    static boolean isTarget() {
        if (Build.VERSION.SDK_INT != 37) return false;
        try {
            Class<?> properties = Class.forName("android.os.SystemProperties");
            String version = (String) XposedHelpers.callStaticMethod(properties, "get",
                    "ro.build.version.oplusrom", "");
            return version.startsWith("V17.") || version.startsWith("17.");
        } catch (Throwable unsupported) { return false; }
    }
}
