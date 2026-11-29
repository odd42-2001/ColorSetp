import os,sys,subprocess
from pathlib import Path
root=Path(__file__).resolve().parents[2]
out=Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/tests/hook-diagnostics-jvm'
out.mkdir(parents=True,exist_ok=True)
jdk=Path(os.environ['MISTEP_JAVA_BIN'])
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','--release','17','-d',str(out),str(Path(__file__).with_name('HookDiagnosticTest.java')),str(root/'module/src/main/java/dev/colorsetp/mistep/HookDiagnostics.java')],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'dev.colorsetp.mistep.HookDiagnosticTest'],check=True)
