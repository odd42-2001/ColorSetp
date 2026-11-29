package dev.colorsetp.mistep;

import android.content.Context;
import android.view.View;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Creates independent ColorOS views using the ROM's own controller dependencies.
 * Never reparents a view from the system shade or changes its listening tokens. */
final class ColorOsNativeControls {
    private static final String VOLUME = "com.oplus.systemui.qs.base.seek.OplusQsVolumeSliderController";
    private static final String BRIGHTNESS = "com.oplus.systemui.qs.slider.OplusQsBrightnessSliderController";
    private static final String BACKEND = "com.android.systemui.qs.deprecated.brightness.BrightnessController";
    private static final Map<String, Template> templates = new HashMap<>();
    private static final ThreadLocal<Boolean> cloning = new ThreadLocal<>();
    private static boolean installed;
    private static final class Template {
        Constructor<?> constructor;
        Object[] dependencies;
        Class<?> viewType;
        Context context;
    }
    static void install(ClassLoader loader) {
        if (installed) return;
        installed = true;
        try {
            Class<?> seek=XposedHelpers.findClass("com.oplus.systemui.qs.base.seek.OplusQsVerticalSeekBar",loader);
            XposedHelpers.findAndHookMethod(seek,"isThemeApplied",new XC_MethodHook(){
                protected void beforeHookedMethod(MethodHookParam p){if(Boolean.TRUE.equals(XposedHelpers.getAdditionalInstanceField(p.thisObject,"colorsetp-owned")))p.setResult(false);}
            });
            XposedBridge.hookAllMethods(seek,"updateColor",new XC_MethodHook(){
                protected void afterHookedMethod(MethodHookParam p){if(Boolean.TRUE.equals(XposedHelpers.getAdditionalInstanceField(p.thisObject,"colorsetp-owned")))styleSlider(p.thisObject);}
            });
        }catch(Throwable e){MiStepOs4Controls.failed("scoped slider appearance",e);}
        for (String name : new String[]{VOLUME, BRIGHTNESS, BACKEND}) {
            try {
                Class<?> type = XposedHelpers.findClass(name, loader);
                XposedBridge.hookAllConstructors(type, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (p.hasThrowable() || Boolean.TRUE.equals(cloning.get())) return;
                        Template t = new Template();
                        t.constructor = (Constructor<?>)p.method;
                        t.dependencies = p.args.clone();
                        int replace = name.equals(BACKEND) ? 1 : 0;
                        if (!name.equals(BACKEND)) {
                            if (!(p.args[0] instanceof View)) return;
                            View original = (View)p.args[0];
                            t.viewType = original.getClass();
                            t.context = original.getContext();
                        }
                        t.dependencies[replace] = null;
                        synchronized (templates) { templates.put(name, t); }
                        XposedBridge.log("ColorSetp native dependency ready: " + name);
                    }
                });
            } catch (Throwable e) { MiStepOs4Controls.failed("native capture " + name, e); }
        }
    }
    static View tile(Context context, String spec) { return new NativeTile(context, spec); }
    static View slider(Context context, boolean brightness) { return new NativeSlider(context, brightness); }
    private static void styleSlider(Object slider){
        XposedHelpers.setBooleanField(slider,"isThemeDisabled",true);
        XposedHelpers.setBooleanField(slider,"isSupportMixColor",false);
        XposedHelpers.setBooleanField(slider,"showBackgroundStroke",false);
        XposedHelpers.callMethod(slider,"setInactiveTrackDrawable",(Object)null);
        XposedHelpers.callMethod(slider,"setSeekBarBackgroundColor",android.content.res.ColorStateList.valueOf(0xffbfc1c9));
        XposedHelpers.callMethod(slider,"setProgressColor",android.content.res.ColorStateList.valueOf(0xfff1f2f6));
    }

    static final class NativeTile extends FrameLayout {
        final String spec;
        View nativeView;
        View nativeGlyph;
        Object state;
        android.graphics.drawable.GradientDrawable surface;
        int surfaceColor;
        void style(){
            if(nativeView==null)return;
            int status=state==null?1:XposedHelpers.getIntField(state,"state");
            int color=0xffbfc1c9;
            if(surface==null || color!=surfaceColor){surfaceColor=color;surface=new android.graphics.drawable.GradientDrawable();surface.setColor(color);surface.setCornerRadius(28*getResources().getDisplayMetrics().density);}
            if(nativeView.getBackground()!=surface)nativeView.setBackground(surface);
            View internal=(View)XposedHelpers.callMethod(nativeView,"getBg");
            if(internal.getBackground()!=null)internal.setBackground(null);
            View iconFrame=(View)XposedHelpers.callMethod(nativeView,"getIconFrame");
            if(iconFrame.getBackground()!=null)iconFrame.setBackground(null);
            if(nativeGlyph!=null){nativeGlyph.setScaleX(.72f);nativeGlyph.setScaleY(.72f);}
            tintText(nativeView);
        }
        void tintText(View v){if(v instanceof TextView && v.getVisibility()!=View.GONE)v.setVisibility(View.GONE);if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)tintText(g.getChildAt(i));}}
        NativeTile(Context context, String spec) {
            super(context); this.spec = spec;
            setClipChildren(false);
            try {
                Object tile = MiStepSystemActions.requireTile(spec);
                ClassLoader loader = context.getClassLoader();
                String prefix="com.oplus.systemui.plugins.qs.customize.view.tile.";
                boolean wide=false;
                Object span=XposedHelpers.newInstance(XposedHelpers.findClass("com.oplusos.systemui.common.model.SpanSize",loader),wide?2:1,1);
                // Stock QS icon renderer; omit the extra preview circle, retain ROM icons.
                Object icon=XposedHelpers.newInstance(XposedHelpers.findClass(prefix+"OplusQSIconView",loader),context,span,false);
                nativeGlyph=(View)XposedHelpers.callMethod(icon,"getIconView");
                XposedHelpers.callMethod(icon,"setIconScaleRatio",.72f);
                Object label=XposedHelpers.newInstance(XposedHelpers.findClass(prefix+"QsLabelView",loader),context);
                nativeView=(View)XposedHelpers.newInstance(XposedHelpers.findClass(prefix+"OplusQSResizeableTileView"+(wide?"TwoXOne":"OneXOne"),loader),context,icon,label);
                XposedHelpers.callMethod(nativeView, "init", tile);
                nativeView.setContentDescription("wifi".equals(spec)?"Wi-Fi":"cell".equals(spec)?"移动数据":"location".equals(spec)?"定位":"蓝牙");
                addView(nativeView, new LayoutParams(-1, -1));
                update(XposedHelpers.callMethod(tile, "getState"));
                nativeView.getViewTreeObserver().addOnPreDrawListener(()->{style();return true;});
                XposedHelpers.callMethod(icon,"disableTheme",false);
                XposedBridge.log("ColorSetp native tile created: " + spec);
            } catch (Throwable e) { unavailable(this, "系统磁贴未就绪"); MiStepOs4Controls.failed("native tile " + spec, e); }
        }
        void update(Object state) {
            this.state = state;
            if (nativeView != null && state != null) try {
                XposedHelpers.callMethod(nativeView, "onStateChanged", state);
            } catch (Throwable e) { MiStepOs4Controls.failed("native state " + spec, e); }
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (nativeView != null) try { XposedHelpers.callMethod(nativeView, "setListening", true); }
            catch (Throwable e) { MiStepOs4Controls.failed("native tile listen", e); }
        }
        @Override protected void onDetachedFromWindow() {
            if (nativeView != null) try { XposedHelpers.callMethod(nativeView, "setListening", false); }
            catch (Throwable e) { MiStepOs4Controls.failed("native tile stop", e); }
            super.onDetachedFromWindow();
        }
    }
    static final class NativeSlider extends FrameLayout {
        final boolean brightness;
        Object controller, backend;
        boolean listening;
        int tries;
        final Runnable retry = this::prepare;
        NativeSlider(Context context, boolean brightness) {
            super(context); this.brightness = brightness;
            setClipChildren(false);
            unavailable(this, (brightness ? "亮度" : "音量") + "\n等待系统控件");
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); tries = 0; prepare(); }
        private void prepare() {
            if (!isAttachedToWindow()) return;
            if (controller != null) { start(); return; }
            Template ui, data;
            synchronized (templates) { ui = templates.get(brightness ? BRIGHTNESS : VOLUME); data = templates.get(BACKEND); }
            if (ui == null || brightness && data == null) {
                if (++tries <= 30) postDelayed(retry, 1000);
                return;
            }
            try {
                cloning.set(true);
                // Inflate the same icon layout supplied by the native XML attributes.
                View view = (View)XposedHelpers.newInstance(ui.viewType, ui.context);
                String iconName=brightness?"oplus_qs_brightness_toggle_view":"oplus_qs_volume_toggle_view";
                int iconId=ui.context.getResources().getIdentifier(iconName,"layout","com.android.systemui");
                if(iconId==0)throw new IllegalStateException("Missing native icon "+iconName);
                View toggle=(View)XposedHelpers.callMethod(view,"generateToggleViewInner",iconId);
                XposedHelpers.callMethod(view,"setToggleView",toggle);
                Object[] args = ui.dependencies.clone(); args[0] = view;
                ui.constructor.setAccessible(true);
                controller = ui.constructor.newInstance(args);
                if (brightness) {
                    Object[] backendArgs = data.dependencies.clone(); backendArgs[1] = controller;
                    data.constructor.setAccessible(true);
                    backend = data.constructor.newInstance(backendArgs);
                }
                XposedHelpers.callMethod(controller, "init");
                removeAllViews(); addView(view, new LayoutParams(-1, -1));
                start();
                // Both use the same unthemed ColorOS capsule; icon semantics stay distinct.
                Object slider=XposedHelpers.callMethod(view,"getSlider");
                XposedHelpers.setAdditionalInstanceField(slider,"colorsetp-owned",true);
                XposedHelpers.setBooleanField(slider,"isThemeDisabled",true);
                XposedHelpers.callMethod(slider,"updateColor",false,false);
                XposedHelpers.callMethod(toggle,"disableTheme",true);
                styleSlider(slider);
                view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                    android.widget.FrameLayout.LayoutParams lp=(android.widget.FrameLayout.LayoutParams)toggle.getLayoutParams();
                    int iconSize=Math.max(1,Math.round((r-l)*.42f));
                    int margin=Math.max(1,Math.round((r-l)*.22f));
                    if(lp.width!=iconSize || lp.height!=iconSize || lp.bottomMargin!=margin){
                        lp.width=lp.height=iconSize;lp.bottomMargin=margin;lp.gravity=android.view.Gravity.BOTTOM|android.view.Gravity.CENTER_HORIZONTAL;
                        toggle.setPadding(0,0,0,0);toggle.setScaleX(1);toggle.setScaleY(1);toggle.setLayoutParams(lp);
                    }
                });
                XposedBridge.log("ColorSetp native slider created: " + (brightness ? "brightness" : "volume")
                        + " view=" + view.getClass().getName());
            } catch (Throwable e) {
                stop(); controller = null; backend = null;
                removeAllViews(); unavailable(this, "系统控件不可用");
                MiStepOs4Controls.failed("native slider", e);
            } finally { cloning.remove(); }
        }
        private void start() {
            if (listening || controller == null) return;
            listening = true;
            try {
                XposedHelpers.callMethod(controller, "setListening", true);
                if (backend != null) XposedHelpers.callMethod(backend, "registerCallbacks");
            } catch (Throwable e) { MiStepOs4Controls.failed("native slider start", e); stop(); }
        }
        private void stop() {
            if (!listening) return;
            listening = false;
            if (backend != null) try { XposedHelpers.callMethod(backend, "unregisterCallbacks"); }
            catch (Throwable e) { MiStepOs4Controls.failed("brightness stop", e); }
            if (controller != null) try { XposedHelpers.callMethod(controller, "setListening", false); }
            catch (Throwable e) { MiStepOs4Controls.failed("slider stop", e); }
        }
        @Override protected void onDetachedFromWindow() {
            removeCallbacks(retry); stop(); super.onDetachedFromWindow();
        }
    }
    private static void unavailable(FrameLayout root, String message) {
        TextView hint = new TextView(root.getContext());
        hint.setText(message); hint.setGravity(Gravity.CENTER); hint.setTextSize(10);
        hint.setTextColor(0xff505865); root.addView(hint, new FrameLayout.LayoutParams(-1, -1));
    }
}
