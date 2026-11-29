package dev.colorsetp.mistep;

/** Root-controlled, process-start-only diagnostic mode. Does not change user settings. */
final class HookDiagnostics {
    private HookDiagnostics() {}
    static String mode() {
        try {
            Class<?> type=Class.forName("android.os.SystemProperties");
            String value=(String)type.getMethod("get",String.class,String.class)
                    .invoke(null,"persist.colorsetp.diag","");
            return normalize(value);
        } catch (ReflectiveOperationException | RuntimeException ignored) { return "full"; }
    }
    static String normalize(String value) {
        return "off".equals(value) || "server-only".equals(value) ? value : "full";
    }
    static boolean enabled(String mode,String pkg) {
        return !"off".equals(mode) && (!"server-only".equals(mode) || "android".equals(pkg));
    }
}
