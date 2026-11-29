package dev.colorsetp.mistep;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import de.robv.android.xposed.XposedHelpers;

final class RecentAppsPopup {
    private static FrameLayout popup;
    private static android.view.WindowManager manager;
    static boolean isShowing(){return popup!=null;}
    static void dismiss(){FrameLayout old=popup;popup=null;if(old!=null){try{manager.removeViewImmediate(old);}catch(Throwable ignored){}}}
    static FrameLayout showPanel(Context c,View content,int heightDp){
        dismiss();float d=c.getResources().getDisplayMetrics().density;
        FrameLayout window=new FrameLayout(c){
            @Override public boolean dispatchKeyEvent(android.view.KeyEvent e){if(e.getKeyCode()==android.view.KeyEvent.KEYCODE_BACK){if(e.getAction()==android.view.KeyEvent.ACTION_UP)dismiss();return true;}return super.dispatchKeyEvent(e);}
        };
        window.setBackgroundColor(0x88000000);window.setClickable(true);window.setFocusableInTouchMode(true);
        window.setOnClickListener(v->dismiss());content.setClickable(true);content.setElevation(16*d);
        FrameLayout.LayoutParams card=new FrameLayout.LayoutParams(Math.min((int)(340*d),c.getResources().getDisplayMetrics().widthPixels-(int)(32*d)),Math.min((int)(heightDp*d),c.getResources().getDisplayMetrics().heightPixels-(int)(80*d)),Gravity.CENTER);
        window.addView(content,card);
        android.view.WindowManager.LayoutParams params=new android.view.WindowManager.LayoutParams(-1,-1,android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,android.graphics.PixelFormat.TRANSLUCENT);
        params.setTitle("ColorSetpRecentApps");params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=3;HostWindowPolicy.configure(params);
        manager=c.getSystemService(android.view.WindowManager.class);
        manager.addView(window,params);popup=window;window.requestFocus();
        return window;
    }
    private static final class Entry {int id;String pkg,label;Drawable icon;}
    static void show(Context c, View anchor) {
        if(isShowing()){dismiss();return;}
        float d=c.getResources().getDisplayMetrics().density;
        LinearLayout content=new LinearLayout(c);content.setOrientation(1);content.setPadding((int)(12*d),(int)(12*d),(int)(12*d),(int)(12*d));
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xfff6f8fb);bg.setCornerRadius(24*d);content.setBackground(bg);
        TextView heading=new TextView(c);heading.setText("最近使用的应用");heading.setTextSize(18);heading.setTextColor(0xff18283b);content.addView(heading);
        TextView loading=new TextView(c);loading.setText("正在读取最近任务…");loading.setPadding(0,(int)(16*d),0,0);content.addView(loading);
        FrameLayout window=showPanel(c,content,400);
        new Thread(()->{
            List<Entry> entries=new ArrayList<>();
            try{
                ActivityManager am=c.getSystemService(ActivityManager.class);
                List<?> tasks=(List<?>)XposedHelpers.callMethod(am,"getRecentTasks",32,0);
                HashSet<String> seen=new HashSet<>();
                for(Object task:tasks){
                    ActivityManager.RecentTaskInfo info=(ActivityManager.RecentTaskInfo)task;
                    android.content.ComponentName component=info.baseIntent==null?null:info.baseIntent.getComponent();
                    if(component==null)continue;
                    String pkg=component.getPackageName();
                    if(ColorOsHomePolicy.isHome(pkg) || pkg.equals("com.android.systemui") || !seen.add(pkg))continue;
                    Entry e=new Entry();e.id=info.taskId;e.pkg=pkg;
                    android.content.pm.ApplicationInfo app=c.getPackageManager().getApplicationInfo(pkg,0);
                    e.label=String.valueOf(app.loadLabel(c.getPackageManager()));e.icon=app.loadIcon(c.getPackageManager());entries.add(e);
                    if(entries.size()>=12)break;
                }
            }catch(Throwable error){android.util.Log.w("ColorSetpRecent","Recent tasks unavailable",error);}
            new Handler(Looper.getMainLooper()).post(()->{
                if(popup!=window)return;content.removeView(loading);
                if(entries.isEmpty()){loading.setText("暂无最近应用");content.addView(loading);return;}
                ScrollView scroll=new ScrollView(c);LinearLayout rows=new LinearLayout(c);rows.setOrientation(1);scroll.addView(rows);
                for(Entry e:entries){
                    LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,(int)(8*d),0,(int)(8*d));
                    ImageView icon=new ImageView(c);icon.setImageDrawable(e.icon);row.addView(icon,new LinearLayout.LayoutParams((int)(36*d),(int)(36*d)));
                    TextView label=new TextView(c);label.setText(e.label);label.setTextColor(0xff18283b);label.setTextSize(16);label.setPadding((int)(12*d),0,0,0);row.addView(label);
                    row.setOnClickListener(v->{dismiss();MiStepHost.launchRecentTask(e.id,e.pkg);});rows.addView(row,new LinearLayout.LayoutParams(-1,(int)(56*d)));
                }
                content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            });
        },"ColorSetpRecentLoader").start();
    }
}
