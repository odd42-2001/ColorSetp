package dev.colorsetp.mistep;

/** Known system HOME packages. Caller UID and exact task/token checks remain upstream. */
final class ColorOsHomePolicy {
    static boolean isHome(String packageName) {
        return "com.android.launcher".equals(packageName)
                || "com.oplus.launcher".equals(packageName)
                || "com.oppo.launcher".equals(packageName)
                || "com.miui.home".equals(packageName);
    }
    static boolean containsHome(String[] packages) {
        if (packages != null) for (String name : packages) if (isHome(name)) return true;
        return false;
    }
}
