package dev.colorsetp.mistep;

import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Hide status-bar rendering only in landscape workspace; restore native alpha otherwise. */
final class WorkspaceStatusBar {
    private static final Map<View, Entry> roots = new IdentityHashMap<>();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static boolean installed;
    private static final class Entry implements ViewTreeObserver.OnPreDrawListener {
        final View view;
        boolean hidden;
        float alpha;
        Entry(View view) { this.view = view; }
        void update() {
            boolean hide = MiStepHost.hideLandscapeStatusBar() && !LandscapePanelReveal.isExpanded();
            if (hide) {
                if (!hidden) { alpha = view.getAlpha(); hidden = true; }
                if (view.getAlpha() != 0f) view.setAlpha(0f);
            } else if (hidden) { hidden = false; view.setAlpha(alpha); }
        }
        public boolean onPreDraw() { update(); return true; }
        void release() {
            if (hidden) view.setAlpha(alpha);
            if (view.getViewTreeObserver().isAlive()) view.getViewTreeObserver().removeOnPreDrawListener(this);
        }
    }
    static void install() {
        if (installed) return; installed = true;
        main.post(() -> {
            WindowInspector.addGlobalWindowViewsListener(main::post, WorkspaceStatusBar::include);
            include(WindowInspector.getGlobalWindowViews());
        });
    }
    /** Scene/zoom/screen callbacks replace the permanent four-times-a-second timer. */
    static void stateChanged() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post(WorkspaceStatusBar::stateChanged);
            return;
        }
        for (Entry entry : roots.values()) entry.update();
    }
    private static void include(List<View> views) {
        for (View old : new java.util.ArrayList<>(roots.keySet())) {
            if (!views.contains(old)) roots.remove(old).release();
        }
        for (View view : views) {
            if (!(view.getLayoutParams() instanceof WindowManager.LayoutParams p)
                    || p.type != WindowManager.LayoutParams.TYPE_STATUS_BAR
                    || view.getDisplay() == null || view.getDisplay().getDisplayId() != Display.DEFAULT_DISPLAY
                    || roots.containsKey(view)) continue;
            Entry entry = new Entry(view); roots.put(view, entry);
            view.getViewTreeObserver().addOnPreDrawListener(entry); entry.update();
        }
    }
}
