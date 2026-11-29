package dev.colorsetp.mistep;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Color Setp port: standalone controls; no miui.systemui.plugin resources or views. */
final class MiStepOs4Controls {
    private static int failures = 8;
    static void install(ClassLoader loader) { }
    static View tile(Context c, String label, Runnable action) { return tile(c,label,action,false); }
    static View tile(Context c, String label, Runnable action, boolean iconOnly) {
        FrameLayout root = new FrameLayout(c);
        TextView text = new TextView(c); text.setText(label);text.setTextSize(iconOnly?10:11);
        text.setTextColor(0xff263344);text.setGravity(Gravity.CENTER);text.setMaxLines(2);
        root.addView(text,new FrameLayout.LayoutParams(-1,-1));root.setTag(text);
        root.setContentDescription(label);root.setOnClickListener(v->action.run());
        root.setBackground(shape(c,false));return root;
    }
    static void state(View tile, Object state) {
        if(state==null)return;
        if (tile instanceof ColorOsNativeControls.NativeTile) { ((ColorOsNativeControls.NativeTile)tile).update(state); return; }
        try {
            boolean active = state instanceof Boolean ? (Boolean)state : XposedHelpers.getIntField(state,"state")==2;
            if(tile instanceof WorkspaceActionTile){((WorkspaceActionTile)tile).setActive(active);return;}
            tile.setBackground(shape(tile.getContext(),active));
        } catch(Throwable e){failed("tile state",e);}
    }
    static Object simpleState(Context c,String label,boolean active,String... icons){return active;}
    static GradientDrawable shape(Context c,boolean active) {
        GradientDrawable d = new GradientDrawable();d.setColor(active?0xfff1f2f6:0xffbfc1c9);
        d.setCornerRadius(dp(c,28));return d;
    }
    static final class Slider {
        final FrameLayout root;
        final SeekBar slider;
        final TextView text;
        Slider(Context c,String title,String unusedIcon) {
            root=new FrameLayout(c);root.setBackground(shape(c,false));
            text=new TextView(c);text.setText(title);text.setTextColor(Color.WHITE);text.setTextSize(9);
            text.setGravity(Gravity.CENTER);text.setMaxLines(2);
            root.addView(text,new FrameLayout.LayoutParams(-1,dp(c,32),Gravity.TOP));
            slider=new SeekBar(c);slider.setContentDescription(title);slider.setRotation(-90);
            slider.setProgressTintList(ColorStateList.valueOf(0xffb8ecd7));
            slider.setThumbTintList(ColorStateList.valueOf(0xffecfff7));
            root.addView(slider,new FrameLayout.LayoutParams(dp(c,100),dp(c,36),Gravity.CENTER));
            root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                int length=Math.max(dp(c,32),b-t-dp(c,48));
                if(slider.getLayoutParams().width!=length){
                    FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(length,dp(c,36),Gravity.CENTER);
                    lp.topMargin=dp(c,20);slider.setLayoutParams(lp);
                }
            });
        }
        void updateProgressShape(){ }
        void value(int value,String label){slider.setProgress(value);text.setText(label);}
        void release(){slider.setOnSeekBarChangeListener(null);}
    }
    static int cornerRadius(Context c){return dp(c,18);}
    static void failed(String label,Throwable error){if(failures-->0)XposedBridge.log("ColorSetp: controls "+label+": "+error);}
    private static int dp(Context c,float x){return Math.round(x*c.getResources().getDisplayMetrics().density);}
}
