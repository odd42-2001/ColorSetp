"""Offline production-method wiring tests; never builds an APK or accesses a device.

Only five HostEntry methods are extracted verbatim. The production recovery, lease,
dispatch, and reflection-helper classes compile unchanged. WMS/Android/Xposed and
native writes are controlled in-process fakes, NOT evidence of Android behavior.
"""
from pathlib import Path
import hashlib
import json
import os
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
project = root.parents[1]
src = root / 'module/src/main/java/dev/colorsetp/mistep'
evidence = Path(sys.argv[1]) if len(sys.argv) > 1 else project / '03-测试数据/workspace-recovery-wiring'
evidence.mkdir(parents=True, exist_ok=True)
work_root = project / '09-临时/workspace-recovery-wiring'
work_root.mkdir(parents=True, exist_ok=True)
work = Path(tempfile.mkdtemp(prefix='run-', dir=work_root))
source = (src / 'HostEntry.java').read_text(encoding='utf-8-sig')


def method(signature):
    start = source.index(signature)
    brace = source.index('{', start)
    depth, pos, state = 1, brace + 1, 'code'
    while depth:
        ch = source[pos]
        nxt = source[pos:pos + 2]
        if state == 'line':
            if ch == '\n':
                state = 'code'
        elif state == 'block':
            if nxt == '*/':
                state = 'code'
                pos += 1
        elif state in ('"', "'"):
            if ch == '\\':
                pos += 1
            elif ch == state:
                state = 'code'
        elif nxt == '//':
            state = 'line'
            pos += 1
        elif nxt == '/*':
            state = 'block'
            pos += 1
        elif ch in ('"', "'"):
            state = ch
        elif ch == '{':
            depth += 1
        elif ch == '}':
            depth -= 1
        pos += 1
    return source[start:pos]


names = ['dispatchCurrentZoom', 'workspaceLeaseTuple', 'requestWorkspaceZoomCheck',
         'checkWorkspaceZoom', 'rememberWorkspaceZoomLocked']
methods = []
for name in names:
    candidates = [line for line in source.splitlines()
                  if line.startswith('    private static ') and (' ' + name + '(') in line]
    if len(candidates) != 1:
        raise RuntimeError('ambiguous method: ' + name)
    methods.append(method(candidates[0]))

production = ['HostEntry.java', 'ZoomStateRecovery.java', 'WorkspaceZoomRecovery.java',
              'ZoomChannelState.java', 'ZoomCommand.java', 'ZoomAnimCommand.java',
              'ZoomDispatch.java', 'NativeFreeformStartGate.java']
sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest()
before = {n: sha(src / n) for n in production}
template = Path(__file__).with_name('WorkspaceRecoveryRegression.java.in').read_text(encoding='utf8')
if template.count('__PRODUCTION_METHODS__') != 1:
    raise RuntimeError('missing/ambiguous extraction placeholder')
wrapper = template.replace('__PRODUCTION_METHODS__', '\n\n'.join(methods))
wrapper_file = work / 'WorkspaceRecoveryRegression.java'
wrapper_file.write_text(wrapper, encoding='utf8')

stubs = {
    'android/os/SystemClock.java': '''package android.os;
public final class SystemClock { public static long now=10000L;
public static long uptimeMillis(){return now;} }''',
    'android/view/WindowManager.java': '''package android.view;
public interface WindowManager { public static class LayoutParams {
public static final int TYPE_APPLICATION_OVERLAY=2038;
public String packageName; public int type; public CharSequence title;
public CharSequence getTitle(){return title;} } }''',
    'de/robv/android/xposed/XposedHelpers.java': '''package de.robv.android.xposed;
public final class XposedHelpers {
public static Object getObjectField(Object o,String n){
try { for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass()) {
try {var f=c.getDeclaredField(n);f.setAccessible(true);return f.get(o);}
catch(NoSuchFieldException absent){} } throw new NoSuchFieldException(n);
} catch(ReflectiveOperationException e){throw new IllegalStateException(e);} }
public static float getFloatField(Object o,String n){return ((Number)getObjectField(o,n)).floatValue();}
public static boolean getBooleanField(Object o,String n){return (Boolean)getObjectField(o,n);}
public static Object callMethod(Object o,String n,Object... a){
try { for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass()) for(var m:c.getDeclaredMethods())
if(m.getName().equals(n)&&m.getParameterCount()==a.length){m.setAccessible(true);return m.invoke(o,a);}
throw new NoSuchMethodException(n);
} catch(ReflectiveOperationException e){throw new IllegalStateException(e);} }
}''',
}
stub_files = []
for name, text in stubs.items():
    path = work / 'stubs' / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding='utf8')
    stub_files.append(path)
classes = work / 'classes'
classes.mkdir()
compiled = [src / n for n in production if n != 'HostEntry.java']
commands = [
    ['javac', '--release', '17', '-encoding', 'UTF-8', '-d', str(classes)] +
    [str(p) for p in stub_files + compiled + [wrapper_file]],
    ['java', '-ea', '-cp', str(classes), 'dev.colorsetp.mistep.WorkspaceRecoveryRegression'],
]
report = {'work': str(work), 'production_inputs_sha256': before,
          'extracted_methods': {n: hashlib.sha256(m.encode()).hexdigest()
                                for n, m in zip(names, methods)},
          'uses_android_wms_fakes': True, 'apk_built': False, 'installed': False}
all_logs = []
exit_code = 0
for i, cmd in enumerate(commands):
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            text=True, timeout=45)
    log = result.stdout
    (evidence / ('compile.log' if i == 0 else 'results.txt')).write_text(log, encoding='utf8')
    all_logs.append(log)
    print(log, end='', flush=True)
    if result.returncode:
        exit_code = result.returncode
        break
report['production_inputs_unchanged'] = before == {n: sha(src / n) for n in production}
if not report['production_inputs_unchanged']:
    exit_code = 1
report['exit_code'] = exit_code
(evidence / 'evidence.json').write_text(json.dumps(report, ensure_ascii=False, indent=2)+'\n', encoding='utf8')
(evidence / 'RESULT.txt').write_text('PASS\n' if exit_code == 0 else 'FAIL\n', encoding='utf8')
print('Evidence: ' + str(evidence))
sys.exit(exit_code)
