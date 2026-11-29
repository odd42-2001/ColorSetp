import os, sys, subprocess
from pathlib import Path
root=Path(__file__).resolve().parents[2]
out=Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/tests/startup-jvm'
files={
'de/robv/android/xposed/XposedBridge.java':'package de.robv.android.xposed;public class XposedBridge { public static void log(String s){} }',
'android/os/Looper.java':'package android.os; public class Looper { public static Looper getMainLooper(){return new Looper();} }',
'android/os/Handler.java':'package android.os; import java.util.*; public class Handler { public static final ArrayDeque<Runnable> queue=new ArrayDeque<>(); public Handler(Looper l){} public boolean postDelayed(Runnable r,long d){queue.add(r);return true;} public static void next(){queue.remove().run();} }',
'android/os/UserManager.java':'package android.os; public class UserManager { public boolean isUserUnlocked(){return true;} }',
'android/net/Uri.java':'package android.net; public class Uri { public static Uri parse(String s){return new Uri();} }',
'android/database/Cursor.java':'package android.database; public class Cursor implements AutoCloseable { public int enabled; public Cursor(int e){enabled=e;} public boolean moveToFirst(){return true;} public int getInt(int c){return enabled;} public void close(){} }',
'android/content/ContentResolver.java':'package android.content; import android.database.Cursor;import android.net.Uri; public class ContentResolver { public int enabled=1; public boolean missing; public Cursor query(Uri u,Object a,Object b,Object c,Object d){return missing?null:new Cursor(enabled);} }',
'android/content/SharedPreferences.java':'package android.content; public class SharedPreferences { public int boot=-2; public Boolean enabled;public boolean contains(String k){return enabled!=null;}public boolean getBoolean(String k,boolean d){return enabled==null?d:enabled;}public SharedPreferences putBoolean(String k,boolean v){enabled=v;return this;} public int getInt(String k,int d){return boot;} public SharedPreferences edit(){return this;} public SharedPreferences putInt(String k,int v){boot=v;return this;} public void apply(){} }',
'android/content/Context.java':'package android.content;public class Context {public static final String USER_SERVICE="user";public final ContentResolver resolver=new ContentResolver();public final SharedPreferences prefs=new SharedPreferences(); public Object getSystemService(String s){return new android.os.UserManager();}public ContentResolver getContentResolver(){return resolver;}public SharedPreferences getSharedPreferences(String n,int m){return prefs;} }',
'android/provider/Settings.java':'package android.provider;public class Settings {public static class Global {public static int boot=73;public static int getInt(Object r,String k,int d){return boot;} } }',
'android/util/Log.java':'package android.util;public class Log {public static int i(String t,String s){return 0;}public static int w(String t,String s){return 0;}public static int w(String t,String s,Throwable e){return 0;} }',
'dev/colorsetp/mistep/MiStepEntryGuard.java':'package dev.colorsetp.mistep;final class MiStepEntryGuard { static boolean allowed;static boolean canOpen(Object c){return allowed;} }',
'dev/colorsetp/mistep/MiStepHost.java':'package dev.colorsetp.mistep;final class MiStepHost {static boolean active;static boolean hostSceneActive(){return active;} }',
'dev/colorsetp/mistep/StartupRegression.java':'''package dev.colorsetp.mistep;
import android.os.Handler; import android.content.Context;
public class StartupRegression {
 static int checks,opens; static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 static Context reset()throws Exception{Handler.queue.clear();var p=ColorSetpAutoStart.class.getDeclaredField("pending");p.setAccessible(true);p.set(null,false);MiStepHost.active=false;MiStepEntryGuard.allowed=false;opens=0;return new Context();}
 public static void main(String[]a)throws Exception{
  Context c=reset();ColorSetpAutoStart.afterUnlock(c,()->opens++);ColorSetpAutoStart.afterUnlock(c,()->opens++);
  check(Handler.queue.size()==1,"duplicate unlock scheduled twice");Handler.next();
  check(opens==0&&c.prefs.boot==-2,"opened or marked while locked");
  MiStepEntryGuard.allowed=true;Handler.next();
  check(opens==1&&c.prefs.boot==-2,"marked before host visible");Handler.next();
  check(opens==1,"pending open toggled workspace closed");MiStepHost.active=true;Handler.next();
  check(c.prefs.boot==73&&Handler.queue.isEmpty(),"visible workspace not acknowledged");
  ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();check(opens==1,"started twice in same boot");
  c=reset();MiStepEntryGuard.allowed=true;c.resolver.enabled=0;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==0&&Handler.queue.isEmpty(),"disabled preference ignored");
  c=reset();MiStepEntryGuard.allowed=true;c.resolver.missing=true;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==0&&!Handler.queue.isEmpty(),"provider startup race not retried");c.resolver.missing=false;Handler.next();check(opens==1,"provider recovery failed");
  c=reset();ColorSetpAutoStart.afterUnlock(c,()->opens++);for(int i=0;i<61;i++)Handler.next();
  check(opens==0&&Handler.queue.isEmpty(),"locked polling not bounded");MiStepEntryGuard.allowed=true;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==1,"later unlock cannot retry after bounded wait");
  c=reset();MiStepEntryGuard.allowed=true;c.prefs.boot=73;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==0,"previous boot counter should be acknowledged before update");
  android.provider.Settings.Global.boot=74;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==1&&c.prefs.boot==73,"boot-completed event did not recover late counter update");
  MiStepHost.active=true;Handler.next();check(c.prefs.boot==74,"new boot was not acknowledged");
  ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();check(opens==1,"duplicate boot event toggled host");
  c=reset();MiStepEntryGuard.allowed=true;c.prefs.enabled=true;c.resolver.missing=true;
  ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==1,"ColorOS blocked provider still prevented synchronized auto-start");
  c=reset();MiStepEntryGuard.allowed=true;c.prefs.enabled=false;c.resolver.enabled=1;
  ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(opens==0&&Handler.queue.isEmpty(),"synchronized disabled setting was overridden by stale provider");
  c=reset();MiStepEntryGuard.allowed=true;ColorSetpAutoStart.afterUnlock(c,()->opens++);Handler.next();
  check(Boolean.TRUE.equals(c.prefs.enabled),"legacy preference did not migrate to host storage");
  System.out.println("Actual startup delayed-unlock checks="+checks+" passed");
 }
}'''
}
for path,text in files.items():
 p=out/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text,encoding='utf-8')
jdk=Path(os.environ['MISTEP_JAVA_BIN'])
sources=[str(out/p) for p in files]+[str(root/'module/src/main/java/dev/colorsetp/mistep/ColorSetpAutoStart.java')]
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),*sources],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.StartupRegression'],check=True)
