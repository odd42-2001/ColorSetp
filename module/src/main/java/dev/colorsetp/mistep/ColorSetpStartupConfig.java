package dev.colorsetp.mistep;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/** Push the user's choice while our settings activity is foreground.
 * SystemUI keeps its own private copy, so boot never needs to start our app.
 * The receiving side requires our signature permission; arbitrary apps cannot set it. */
final class ColorSetpStartupConfig {
    static final String ACTION="dev.colorsetp.mistep.STARTUP_CONFIG";
    static final String PERMISSION="com.colorsetp.permission.CONFIGURE_STARTUP";
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static int generation;
    static void publish(Context context,boolean enabled){
        send(context.getApplicationContext(),enabled,++generation,0);
    }
    private static void send(Context context,boolean enabled,int token,int attempt){
        if(token!=generation || attempt>=10)return;
        Intent intent=new Intent(ACTION).setPackage("com.android.systemui").putExtra("enabled",enabled);
        context.sendOrderedBroadcast(intent,null,new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){
                if(getResultCode()==Activity.RESULT_OK){
                    android.util.Log.i("ColorSetpStartup","Preference synchronized enabled="+enabled);
                }else{
                    main.postDelayed(()->send(context,enabled,token,attempt+1),2000);
                }
            }
        },main,Activity.RESULT_CANCELED,null,null);
    }
}
