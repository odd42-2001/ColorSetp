package dev.colorsetp.mistep;
public final class HookDiagnosticTest {
 public static void main(String[] args) {
  if(!"full".equals(HookDiagnostics.normalize("")))throw new AssertionError("default");
  if(!"full".equals(HookDiagnostics.normalize("unexpected")))throw new AssertionError("unknown");
  for(String p:new String[]{"android","com.android.systemui","com.android.settings"}) {
   if(HookDiagnostics.enabled("off",p))throw new AssertionError("off "+p);
   if(!HookDiagnostics.enabled("full",p))throw new AssertionError("full "+p);
  }
  if(!HookDiagnostics.enabled("server-only","android"))throw new AssertionError("server");
  if(HookDiagnostics.enabled("server-only","com.android.systemui"))throw new AssertionError("ui");
  System.out.println("Hook diagnostic gate: 10 checks passed");
 }
}
