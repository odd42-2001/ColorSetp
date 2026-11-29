from pathlib import Path
import re, subprocess, tempfile, os
root=Path(__file__).resolve().parents[1]
java=root/'module/src/main/java/dev/colorsetp/mistep'
actions=(java/'MiStepSystemActions.java').read_text(encoding='utf-8')
control=(java/'MiStepControlCenter.java').read_text(encoding='utf-8')
method=re.search(r'    private static String quickSettingLabel\(String spec\) \{.*?\n    }',actions,re.S).group()
specs=re.findall(r'String\[\] specs = \{(.*?)\};',control)
names=[n for group in specs for n in re.findall(r'"([^"\n]+)"',group)]
with tempfile.TemporaryDirectory() as temp:
 p=Path(temp)/'Check.java'
 checks=''.join('if(quickSettingLabel("'+n+'").isEmpty())throw new AssertionError();' for n in names)
 p.write_text('class Check{'+method+' public static void main(String[] a){'+checks+'System.out.println("All configured control labels resolve: '+str(len(names))+'");}}',encoding='utf-8')
 jdk=Path(os.environ['JAVA_HOME'])/'bin'
 subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8',str(p)],check=True)
 subprocess.run([str(jdk/'java.exe'),'-cp',temp,'Check'],check=True)
