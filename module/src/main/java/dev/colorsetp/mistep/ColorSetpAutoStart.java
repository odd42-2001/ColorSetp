package dev.colorsetp.mistep;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;
import android.provider.Settings;

final class ColorSetpAutoStart {
    private static boolean pending;
    private static final Handler main=new Handler(Looper.getMainLooper());
    static void afterUnlock(Context context,Runnable open){
        if(pending || context==null)return;
        pending=true;
        trace("Startup check scheduled");
        main.postDelayed(()->attempt(context,open,0,false),800);
    }
    private static void attempt(Context context,Runnable open,int count,boolean requested){
        if(count>=60){pending=false;trace("Startup deferred; waiting for next boot/unlock event");return;}
        // USER_PRESENT can precede KeyguardManager's final unlocked state on ColorOS.
        // Retry without ever admitting the workspace above the lock screen.
        if(!MiStepEntryGuard.canOpen(context)){if(count%15==0)trace("Waiting for unlocked interactive device attempt="+count);retry(context,open,count,requested);return;}
        UserManager users=(UserManager)context.getSystemService(Context.USER_SERVICE);
        if(users==null || !users.isUserUnlocked()){retry(context,open,count,requested);return;}
        int boot=Settings.Global.getInt(context.getContentResolver(),"boot_count",-1);
        if(boot<0){retry(context,open,count,requested);return;}
        if(context.getSharedPreferences("colorsetp-startup",0).getInt("boot",-2)==boot){pending=false;trace("Already acknowledged boot="+boot);return;}
        android.content.SharedPreferences local=context.getSharedPreferences("colorsetp-startup",0);
        if(local.contains("auto_start")){
            if(!local.getBoolean("auto_start",false)){pending=false;trace("Auto-start preference disabled");return;}
        }else try(Cursor cursor=context.getContentResolver().query(Uri.parse("content://com.colorsetp.preferences/startup"),null,null,null,null)){
            if(cursor==null || !cursor.moveToFirst()){if(count%15==0)trace("Preference provider unavailable attempt="+count);retry(context,open,count,requested);return;}
            boolean enabled=cursor.getInt(0)==1;
            local.edit().putBoolean("auto_start",enabled).apply();
            if(!enabled){pending=false;trace("Auto-start preference disabled");return;}
        }catch(Throwable e){android.util.Log.w("ColorSetpStartup","Preference unavailable; retrying",e);retry(context,open,count,requested);return;}
        if(MiStepHost.hostSceneActive()){
            context.getSharedPreferences("colorsetp-startup",0).edit().putInt("boot",boot).apply();
            pending=false;
            trace("Workspace visible after unlock boot="+boot);return;
        }
        if(!requested){
            try{open.run();requested=true;trace("Opening after unlock boot="+boot);}
            catch(Throwable e){android.util.Log.w("ColorSetpStartup","Open failed; retrying",e);}
        }
        retry(context,open,count,requested);
    }
    private static void retry(Context context,Runnable open,int count,boolean requested){
        main.postDelayed(()->attempt(context,open,count+1,requested),1000);
    }
    private static void trace(String message){
        android.util.Log.i("ColorSetpStartup",message);
        de.robv.android.xposed.XposedBridge.log("ColorSetpStartup: "+message);
    }
}
