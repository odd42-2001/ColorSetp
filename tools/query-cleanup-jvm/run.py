"""Small r2-only JVM test. No APK/build script/device/old regression execution."""
from pathlib import Path
import ast
import hashlib
import json
import subprocess
import tempfile
import sys

root = Path(__file__).resolve().parents[2]
project = root.parents[1]
src = root / 'module/src/main/java/dev/colorsetp/mistep'
evidence = project / '03-测试数据/query-cleanup-r2'
work_root = project / '09-临时/query-cleanup-r2'
evidence.mkdir(parents=True, exist_ok=True)
work_root.mkdir(parents=True, exist_ok=True)
work = Path(tempfile.mkdtemp(prefix='jvm-', dir=work_root))
inputs = sorted((root / 'module/src').rglob('*.java')) + sorted(root.rglob('build*.sh'))
sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest()
before = {str(p.relative_to(root)): sha(p) for p in inputs}
source = (src / 'HostEntry.java').read_text(encoding='utf-8-sig')

def extract(name):
    signatures = [line for line in source.splitlines() if line.startswith('    private static ') and (' ' + name + '(') in line]
    if len(signatures) != 1:
        raise RuntimeError('ambiguous method: ' + name)
    start = source.index(signatures[0])
    brace = source.index('{', start)
    depth, pos, state = 1, brace + 1, 'code'
    while depth:
        ch, nxt = source[pos], source[pos:pos+2]
        if state == 'line':
            if ch == '\n': state = 'code'
        elif state == 'block':
            if nxt == '*/': state = 'code'; pos += 1
        elif state in ('"', "'"):
            if ch == '\\': pos += 1
            elif ch == state: state = 'code'
        elif nxt == '//': state = 'line'; pos += 1
        elif nxt == '/*': state = 'block'; pos += 1
        elif ch in ('"', "'"): state = ch
        elif ch == '{': depth += 1
        elif ch == '}': depth -= 1
        pos += 1
    return source[start:pos]

names = ['identityMagnificationSpec', 'preserveWorkspaceQueryCleanupLocked', 'workspaceLeaseTuple']
methods = [extract(n) for n in names]
template = Path(__file__).with_name('QueryCleanupRegression.java.in').read_text()
assert template.count('__PRODUCTION_METHODS__') == 1
wrapper = work / 'QueryCleanupRegression.java'
wrapper.write_text(template.replace('__PRODUCTION_METHODS__', '\n\n'.join(methods)))
# Read ONLY the literal fake definitions, never import/run the old 154-check runner.
reference = root / 'tools/workspace-recovery-jvm/run.py'
tree = ast.parse(reference.read_text())
assignment = next(n for n in tree.body if isinstance(n, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'stubs' for t in n.targets))
stubs = ast.literal_eval(assignment.value)
files = []
for name, text in stubs.items():
    p = work / 'stubs' / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text)
    files.append(p)
production = ['AccessibilityQueryCleanup.java', 'ZoomStateRecovery.java', 'WorkspaceZoomRecovery.java', 'ZoomChannelState.java', 'ZoomCommand.java', 'ZoomAnimCommand.java']
classes = work / 'classes'
classes.mkdir()
commands = [
    ['javac', '--release', '17', '-encoding', 'UTF-8', '-d', str(classes)] + [str(p) for p in files + [src / n for n in production] + [wrapper]],
    ['java', '-ea', '-cp', str(classes), 'dev.colorsetp.mistep.QueryCleanupRegression'],
]
report = {'scope': 'query-cleanup-r2 only', 'work': str(work), 'commands': commands,
          'verbatim_extracted_methods_sha256': {n: hashlib.sha256(m.encode()).hexdigest() for n, m in zip(names, methods)},
          'production_and_build_inputs_sha256': before,
          'uses_android_wms_xposed_fakes': True, 'old_regression_run': False,
          'apk_built': False, 'installed': False}
exit_code = 0
for i, command in enumerate(commands):
    result = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, timeout=40)
    (evidence / ('compile.log' if i == 0 else 'results.txt')).write_text(result.stdout)
    print(result.stdout, end='', flush=True)
    if result.returncode:
        exit_code = result.returncode
        break
report['production_and_build_inputs_unchanged'] = before == {str(p.relative_to(root)): sha(p) for p in inputs}
if not report['production_and_build_inputs_unchanged']: exit_code = 1
report['exit_code'] = exit_code
(evidence / 'evidence.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
(evidence / 'RESULT.txt').write_text('PASS\n' if exit_code == 0 else 'FAIL\n')
print('PRODUCTION_AND_BUILD_UNCHANGED=' + str(report['production_and_build_inputs_unchanged']))
print('Evidence: ' + str(evidence))
sys.exit(exit_code)
