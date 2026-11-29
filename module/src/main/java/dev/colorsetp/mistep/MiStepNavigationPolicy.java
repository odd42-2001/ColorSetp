package dev.colorsetp.mistep;

final class MiStepNavigationPolicy {
    private MiStepNavigationPolicy() {}

    static boolean shouldSuspend(String reason) {
        return false; // Home/Recents change the main task; only explicit exit closes the workspace.
    }
}
