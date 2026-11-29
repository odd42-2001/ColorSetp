package dev.colorsetp.mistep;

import android.content.*;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import de.robv.android.xposed.XposedHelpers;

/** Reference layout with independent native OS4 tiles and vertical sliders. */
final class MiStepControlCenter extends FrameLayout {
    private final Context context;
    private final AudioManager audio;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final View[] cells = new View[4];
    private final FrameLayout firstPage;
    private final View connectivityCard;
    private final ArrayList<Runnable> releases = new ArrayList<>();
    private final ArrayList<Rect> cutouts = new ArrayList<>();
    private final TextView model;
    private final View scanner;
    private MiStepOs4Controls.Slider volume, brightness;
    private final View nativeVolume, nativeBrightness;
    private boolean listening, updating, volumeTracking, brightnessTracking;
    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { refreshValues(); }
    };
    private final ContentObserver brightnessObserver = new ContentObserver(main) {
        public void onChange(boolean selfChange) { refreshValues(); }
    };
    private final DisplayManager.DisplayListener brightnessDisplayListener = new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) {}
        public void onDisplayRemoved(int id) {}
        public void onDisplayChanged(int id) { if (listening && id == Display.DEFAULT_DISPLAY) refreshValues(); }
    };

    MiStepControlCenter(Context context) {
        super(context);
        this.context = context;
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        setClipChildren(true);
        setClipToPadding(true);
        firstPage = new FrameLayout(context);
        addView(firstPage, new FrameLayout.LayoutParams(-1, -1));
        connectivityCard = new View(context);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(0xb2353f49);
        panel.setCornerRadius(MiStepOs4Controls.cornerRadius(context));
        panel.setStroke(dp(.5f), 0x26ffffff);
        connectivityCard.setBackground(panel);
        connectivityCard.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        firstPage.addView(connectivityCard);
        String[] specs = {"wifi", "cell", "bt", "location"};
        for (int i = 0; i < cells.length; i++) {
            cells[i] = ColorOsNativeControls.tile(context, specs[i]);
            firstPage.addView(cells[i]);
        }
        model = new TextView(context);
        model.setText(deviceName());
        model.setTextColor(HyperOsStyle.textPrimary(context));
        model.setTextSize(10);
        model.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        model.setGravity(Gravity.CENTER);
        model.setIncludeFontPadding(false);
        model.setMaxLines(3);
        model.setAutoSizeTextTypeUniformWithConfiguration(8, 10, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        model.setContentDescription("机型：" + model.getText());
        firstPage.addView(model);
        scanner = new WorkspaceActionTile(context, false, this::openScanner);
        firstPage.addView(scanner);
        nativeVolume = ColorOsNativeControls.slider(context, false);
        nativeBrightness = ColorOsNativeControls.slider(context, true);
        firstPage.addView(nativeVolume);
        firstPage.addView(nativeBrightness);
        try {
            MiStepOs4Controls.state(scanner, MiStepOs4Controls.simpleState(context, "最近应用", false,
                    "ic_qr_code_scanner", "ic_qs_qr_code_scanner", "ic_qs_scanner"));
        } catch (Throwable e) { MiStepOs4Controls.failed("scanner icon", e); }
        refreshValues();
    }
    private View tile(String label, Runnable action) {
        return tile(label, action, false);
    }
    private View tile(String label, Runnable action, boolean iconOnly) {
        try { return MiStepOs4Controls.tile(context, label, action, iconOnly); }
        catch (Throwable e) {
            MiStepOs4Controls.failed("tile " + label, e);
            TextView unavailable = new TextView(context);
            unavailable.setText(iconOnly ? "—" : label + "\n系统控件未就绪");
            unavailable.setTextSize(10);
            unavailable.setTextColor(HyperOsStyle.textSecondary(context));
            unavailable.setGravity(Gravity.CENTER);
            unavailable.setContentDescription(label + "系统控件未就绪");
            return unavailable;
        }
    }
    void setWallpaper(Bitmap bitmap, int width, int height) {
        // Native views own their material; the parent already draws wallpaper.
    }
    private void openScanner() { RecentAppsPopup.show(getContext(), scanner); }
    Rect codeBounds() {
        return new Rect(scanner.getLeft(),scanner.getTop(),scanner.getRight(),scanner.getBottom());
    }
    void coverCodeButtons(boolean covered, boolean animate) {
        for (View button : new View[]{scanner}) {
            button.animate().cancel();
            if (animate) button.animate().alpha(covered ? 0f : 1f).setDuration(covered ? 180 : 140).start();
            else button.setAlpha(covered ? 0f : 1f);
        }
    }
    void setCutouts(List<Rect> bounds, int originX, int originY) {
        cutouts.clear();
        for (Rect rect : bounds) { Rect local = new Rect(rect); local.offset(-originX, -originY); cutouts.add(local); }
        requestLayout();
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        ControlCenterGeometry g = new ControlCenterGeometry(width, height, dp(8));
        FrameLayout.LayoutParams card = new FrameLayout.LayoutParams(g.networkWidth, g.networkWidth);
        card.topMargin = g.cardTop;
        connectivityCard.setLayoutParams(card);
        connectivityCard.setVisibility(View.GONE);
        int half=Math.max(1,(g.controlsHeight-dp(8))/2);
        int networkCell = Math.max(1,(g.networkWidth-dp(8))/2);
        for(int i=0;i<4;i++)size(cells[i],(i%2)*(networkCell+dp(8)),
                (i/2)*(half+dp(8)),networkCell,half);
        int middleLeft=g.networkWidth+dp(8);
        int middleWidth=Math.max(1,g.volumeLeft-middleLeft-dp(8));
        model.setVisibility(View.GONE);
        int recentSize=Math.min(middleWidth,g.controlsHeight);
        size(scanner,middleLeft+(middleWidth-recentSize)/2,
                (g.controlsHeight-recentSize)/2,recentSize,recentSize);
        size(nativeBrightness, g.volumeLeft, 0, g.sliderWidth, g.controlsHeight);
        size(nativeVolume, g.brightnessLeft, 0, g.sliderWidth, g.controlsHeight);
        super.onMeasure(widthSpec, heightSpec);
    }

    private void size(View view, int x, int y, int width, int height) {
        int localTop = 0;
        // Reserve only the intersecting camera cell, never a full-width status-bar band.
        for (Rect hole : cutouts)
            if (hole.left < x + width && hole.right > x && hole.bottom > y && hole.top < y + height)
                localTop = Math.max(localTop, Math.min(height - 1, hole.bottom - y + dp(3)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.max(1, width), Math.max(1, height - localTop));
        lp.leftMargin = x; lp.topMargin = y + localTop;
        view.setLayoutParams(lp);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (listening) return;
        listening = true;
        String[] specs = {"wifi", "cell", "bt", "location"};
        for (int i = 0; i < specs.length; i++) {
            View cell = cells[i];
            try {
                releases.add(MiStepSystemActions.observeQuickSetting(specs[i], state -> {
                    try {
                        if (listening && !(cell instanceof TextView)) MiStepOs4Controls.state(cell, state.nativeState);
                    } catch (Throwable error) { MiStepOs4Controls.failed("control state", error); }
                }));
            } catch (Throwable error) { MiStepOs4Controls.failed("observe control " + specs[i], error); }
        }
        try {
            context.registerReceiver(volumeReceiver, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"), Context.RECEIVER_EXPORTED);
            releases.add(() -> context.unregisterReceiver(volumeReceiver));
        } catch (Throwable e) { MiStepOs4Controls.failed("volume observer", e); }
        try {
            context.getContentResolver().registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, brightnessObserver);
            context.getContentResolver().registerContentObserver(Settings.System.getUriFor("screen_brightness_float"), false, brightnessObserver);
            releases.add(() -> context.getContentResolver().unregisterContentObserver(brightnessObserver));
        } catch (Throwable e) { MiStepOs4Controls.failed("brightness observer", e); }
        try {
            DisplayManager displays = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
            // The native controller uses EVENT_FLAG_DISPLAY_BRIGHTNESS (32), including range changes.
            XposedHelpers.callMethod(displays, "registerDisplayListener", brightnessDisplayListener, main, 32L);
            releases.add(() -> displays.unregisterDisplayListener(brightnessDisplayListener));
        } catch (Throwable e) { MiStepOs4Controls.failed("brightness display observer", e); }
        refreshValues();
        de.robv.android.xposed.XposedBridge.log("[Mi Step] OS4 top controls attached model=" + deviceName()
                + " volume=" + (volume == null ? "none" : volume.slider.getClass().getName())
                + " brightness=" + (brightness == null ? "none" : brightness.slider.getClass().getName()));
    }
    @Override protected void onDetachedFromWindow() {
        listening = false;
        for (Runnable release : releases) try { release.run(); } catch (Throwable e) { MiStepOs4Controls.failed("release", e); }
        releases.clear();
        volumeTracking = brightnessTracking = false;
        for (View cell : cells) if (!(cell instanceof TextView)) try { XposedHelpers.callMethod(cell, "recycle"); } catch (Throwable ignored) {}
        if (!(scanner instanceof TextView)) try { XposedHelpers.callMethod(scanner, "recycle"); } catch (Throwable ignored) {}
        super.onDetachedFromWindow();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) { refreshValues(); }
    }
    private void refreshValues() {
        updating = true;
        try {
            if (volume != null && audio != null && !volumeTracking) {
                int value = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                volume.value(value, "音量 " + Math.round(value * 100f / Math.max(1, volume.slider.getMax())) + "%");
            }
            if (brightness != null && !brightnessTracking) {
                DisplayManager displays = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
                int gamma = MiStepBrightness.read(displays).progress(brightnessUtils());
                brightness.value(gamma, "亮度 " + Math.round(gamma * 100f / Math.max(1, brightness.slider.getMax())) + "%");
            }
        } catch (Throwable e) { MiStepOs4Controls.failed("refresh", e); }
        finally { updating = false; }
    }
    private Class<?> brightnessUtils() {
        return ColorOsBrightnessCurve.class;
    }
    private void setBrightness(int value) {
        try {
            DisplayManager displays = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
            MiStepBrightness.read(displays).write(displays, brightnessUtils(), value);
        } catch (Throwable e) { MiStepOs4Controls.failed("brightness", e); }
    }
    private String deviceName() {
        try {
            Class<?> properties = Class.forName("android.os.SystemProperties");
            for (String property : new String[]{"ro.product.marketname", "ro.product.vendor.marketname", "ro.product.system.marketname"}) {
                String name = (String) XposedHelpers.callStaticMethod(properties, "get", property, "");
                if (name != null && !name.trim().isEmpty()) return name.trim();
            }
        } catch (Throwable ignored) {}
        return Build.MODEL;
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
