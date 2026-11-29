package dev.colorsetp.mistep;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** User-selected VPN providers; connection authority stays with their real QS tile. */
final class VpnPopup {
    static final class Entry {String pkg,spec,label;}
    static void show(Context c){
        SharedPreferences prefs=c.getSharedPreferences("colorsetp-vpn",0);
        String pkg=prefs.getString("package",""),spec=prefs.getString("tile","");
        LinearLayout card=card(c);TextView title=text(c,"VPN 加速器",20);card.addView(title);
        TextView app=text(c,"尚未选择应用",16);app.setPadding(0,dp(c,12),0,dp(c,8));card.addView(app);
        try{if(!pkg.isEmpty())app.setText(c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg,0)));}catch(Exception e){pkg="";}
        TextView status=text(c,"选择应用后使用它的系统快捷开关",12);card.addView(status);
        Button toggle=new Button(c);toggle.setText("等待系统开关");toggle.setEnabled(false);card.addView(toggle,new LinearLayout.LayoutParams(-1,dp(c,52)));
        Button choose=new Button(c);choose.setText(pkg.isEmpty()?"选择加速器应用":"更换应用 / 快捷开关");card.addView(choose,new LinearLayout.LayoutParams(-1,dp(c,48)));choose.setOnClickListener(v->choose(c));
        FrameLayout window=RecentAppsPopup.showPanel(c,card,260);
        if(pkg.isEmpty())return;
        if(spec.isEmpty()){status.setText("该应用未提供 QS 开关，无法从此处直接连接。可选择其他应用。");toggle.setText("不支持快捷切换");return;}
        if(!MiStepSystemActions.isConfiguredTile(spec)){status.setText("请先在系统控制中心的编辑页添加该应用磁贴，再回来使用。");toggle.setText("尚未添加系统磁贴");return;}
        status.setText("状态由所选应用的系统磁贴提供");
        Runnable release=MiStepSystemActions.observeQuickSetting(spec,state->{
            if(!window.isAttachedToWindow())return;
            toggle.setEnabled(state.state!=0);toggle.setText(state.state==2?"关闭加速":state.state==1?"开启加速":"开关暂不可用");
            String label=state.state==2?"已开启":state.state==1?"未开启":"等待应用就绪";
            if(state.nativeState!=null)try{Object s=de.robv.android.xposed.XposedHelpers.getObjectField(state.nativeState,"secondaryLabel");if(s!=null&&!s.toString().isEmpty())label=s.toString();}catch(Throwable ignored){}
            status.setText(label);
        });
        window.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){release.run();}});
        toggle.setOnClickListener(v->MiStepSystemActions.toggleQuickSetting(c,spec));
    }
    static void choose(Context c){
        LinearLayout card=card(c);card.addView(text(c,"选择加速器和快捷开关",18));TextView note=text(c,"读取已安装的 VPN 应用与系统磁贴…",12);card.addView(note);
        FrameLayout window=RecentAppsPopup.showPanel(c,card,400);
        new Thread(()->{
            List<Entry> entries=new ArrayList<>();
            try{
                PackageManager pm=c.getPackageManager();
                for(PackageInfo pi:pm.getInstalledPackages(PackageManager.GET_SERVICES)){
                    if(pi.applicationInfo==null||!pi.applicationInfo.enabled||pi.services==null)continue;
                    boolean vpn=false;List<ServiceInfo> tiles=new ArrayList<>();
                    for(ServiceInfo service:pi.services){if(!service.enabled)continue;if("android.permission.BIND_VPN_SERVICE".equals(service.permission))vpn=true;if("android.permission.BIND_QUICK_SETTINGS_TILE".equals(service.permission))tiles.add(service);}
                    if(!vpn && tiles.isEmpty())continue;
                    String label=String.valueOf(pm.getApplicationLabel(pi.applicationInfo));
                    for(ServiceInfo service:tiles){Entry e=new Entry();e.pkg=pi.packageName;e.label=label+" · "+service.loadLabel(pm);e.spec="custom("+new ComponentName(e.pkg,service.name).flattenToShortString()+")";entries.add(e);}
                    if(vpn&&tiles.isEmpty()){Entry e=new Entry();e.pkg=pi.packageName;e.spec="";e.label=label+" · 未提供快捷开关";entries.add(e);}
                }
                entries.sort(Comparator.comparing(e->e.label));
            }catch(Throwable e){android.util.Log.w("ColorSetpVPN","Provider discovery failed",e);}
            new Handler(Looper.getMainLooper()).post(()->{
                if(!window.isAttachedToWindow())return;note.setText(entries.isEmpty()?"未找到可用的 VPN 应用或磁贴":"请选择加速器对应的磁贴；其他系统磁贴也会列出。");
                ScrollView scroll=new ScrollView(c);LinearLayout list=new LinearLayout(c);list.setOrientation(1);scroll.addView(list);card.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
                for(Entry e:entries){TextView row=text(c,e.label,14);row.setPadding(0,dp(c,12),0,dp(c,12));row.setOnClickListener(v->{c.getSharedPreferences("colorsetp-vpn",0).edit().putString("package",e.pkg).putString("tile",e.spec).apply();show(c);});list.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            });
        },"ColorSetpVpnDiscovery").start();
    }
    static LinearLayout card(Context c){LinearLayout v=new LinearLayout(c);v.setOrientation(1);v.setPadding(dp(c,18),dp(c,16),dp(c,18),dp(c,16));GradientDrawable g=new GradientDrawable();g.setColor(0xfff6f8fb);g.setCornerRadius(dp(c,24));v.setBackground(g);return v;}
    static TextView text(Context c,String value,int size){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(0xff243244);return t;}
    static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
}
