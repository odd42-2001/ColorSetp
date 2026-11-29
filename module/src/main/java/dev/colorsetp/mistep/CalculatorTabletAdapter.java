package dev.colorsetp.mistep;

import android.content.res.Configuration;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Scoped adapter for the verified ColorOS calculator's fixed-size tablet keys. */
final class CalculatorTabletAdapter {
    private static final String KEY="colorsetp.calculator.grid";
    // Raw field names verified in Calculator 17.2.14, not JADX's renamed aliases.
    private static final String[] FIELDS={"f","c","K","L","y","x","z0","A0"};
    static void install(ClassLoader cl) {
        try {
            Class<?> grid=XposedHelpers.findClass("com.android.calculator2.ui.widget.CalculatorTabletGrid",cl);
            XposedHelpers.findAndHookMethod(grid,"onMeasure",int.class,int.class,new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    State state=(State)XposedHelpers.getAdditionalInstanceField(p.thisObject,KEY);
                    if(state!=null)state.restore();
                }
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if(p.hasThrowable())return;
                    State state=(State)XposedHelpers.getAdditionalInstanceField(p.thisObject,KEY);
                    if(state==null){
                        state=new State((ViewGroup)p.thisObject);
                        XposedHelpers.setAdditionalInstanceField(p.thisObject,KEY,state);
                    }
                    state.apply();
                }
            });
        } catch(Throwable error){XposedBridge.log("ColorSetp calculator adapter unavailable: "+error);}
    }
    private static final class State implements View.OnAttachStateChangeListener {
        final ViewGroup grid;
        final int[] saved=new int[FIELDS.length];
        boolean changed,disabled,checked,observing;
        String lastCommand;
        final android.database.ContentObserver observer=new android.database.ContentObserver(
                new android.os.Handler(android.os.Looper.getMainLooper())) {
            @Override public void onChange(boolean self) {
                String encoded=Settings.Global.getString(grid.getContext().getContentResolver(),"colorsetp_zoom");
                String command=encoded==null?"":encoded.substring(encoded.indexOf('|')+1);
                // Lease heartbeats change only the timestamp; never remeasure for those.
                if(!command.equals(lastCommand)){lastCommand=command;grid.requestLayout();}
            }
        };
        State(ViewGroup grid){this.grid=grid;grid.addOnAttachStateChangeListener(this);
            if(grid.isAttachedToWindow())onViewAttachedToWindow(grid);}
        @Override public void onViewAttachedToWindow(View view){
            if(observing)return;
            try{grid.getContext().getContentResolver().registerContentObserver(
                    Settings.Global.getUriFor("colorsetp_zoom"),false,observer);observing=true;}
            catch(Throwable error){XposedBridge.log("ColorSetp calculator observer unavailable: "+error);}
        }
        @Override public void onViewDetachedFromWindow(View view){
            if(observing){grid.getContext().getContentResolver().unregisterContentObserver(observer);observing=false;}
        }
        void restore(){
            if(!changed)return;
            try{for(int i=0;i<FIELDS.length;i++)XposedHelpers.setIntField(grid,FIELDS[i],saved[i]);}
            catch(Throwable error){disabled=true;XposedBridge.log("ColorSetp calculator restore: "+error);}
            changed=false;
        }
        void apply(){
            if(disabled)return;
            try {
                if(!checked){
                    disabled=!"17.2.14".equals(grid.getContext().getPackageManager()
                            .getPackageInfo("com.coloros.calculator",0).versionName);
                    checked=true;if(disabled)return;
                    for(String field:FIELDS)XposedHelpers.getIntField(grid,field);
                }
                Configuration c=grid.getResources().getConfiguration();
                if(c.orientation!=Configuration.ORIENTATION_LANDSCAPE||c.smallestScreenWidthDp<550)return;
                long now=System.currentTimeMillis();
                if(!MiStepImePolicy.suppressAutomaticFloating(Settings.Global.getString(
                        grid.getContext().getContentResolver(),"colorsetp_zoom"),
                        now-android.os.SystemClock.elapsedRealtime(),now))return;
                if(Boolean.TRUE.equals(XposedHelpers.callMethod(grid,"getOpenHistory")))return;
                int rows=((Number)XposedHelpers.callMethod(grid,"getRowCount")).intValue();
                int cols=((Number)XposedHelpers.callMethod(grid,"getColumnCount")).intValue();
                int w=grid.getMeasuredWidth(),h=grid.getMeasuredHeight();
                if(rows!=5||cols!=7||w<=0||h<=0)return;
                float density=grid.getResources().getDisplayMetrics().density;
                int gap=Math.max(1,Math.round(Math.min(12*density,h*.025f)));
                int inset=Math.max(gap,Math.round(Math.min(24*density,w*.025f)));
                int keyW=(w-2*inset-(cols-1)*gap)/cols;
                int keyH=(h-2*gap-(rows-1)*gap)/rows;
                if(keyW<=0||keyH<=0)return;
                for(int i=0;i<FIELDS.length;i++)saved[i]=XposedHelpers.getIntField(grid,FIELDS[i]);
                int[] values={keyW,keyH,inset,inset,gap,gap,gap,gap};
                changed=true;
                for(int i=0;i<FIELDS.length;i++)XposedHelpers.setIntField(grid,FIELDS[i],values[i]);
                int ws=View.MeasureSpec.makeMeasureSpec(keyW,View.MeasureSpec.EXACTLY);
                int hs=View.MeasureSpec.makeMeasureSpec(keyH,View.MeasureSpec.EXACTLY);
                for(int i=0;i<grid.getChildCount();i++)grid.getChildAt(i).measure(ws,hs);
            } catch(Throwable error){restore();disabled=true;XposedBridge.log("ColorSetp calculator adapter declined: "+error);}
        }
    }
}
