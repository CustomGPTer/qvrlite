# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
import pathlib,subprocess,zipfile,shutil,os
p=pathlib.Path(__file__).resolve().parents[1];b=p/'build-validation';b.mkdir(exist_ok=True);sdk=pathlib.Path(os.environ['ANDROID_HOME']);bt=sdk/'build-tools/37.0.0';jar=pathlib.Path(os.environ.get('ANDROID_PLATFORM_JAR',str(sdk/'platforms/android-37.2/android.jar')))
if not bt.exists():bt=sdk/'android-37.0'
def run(*a):subprocess.run(list(map(str,a)),check=True)
run(bt/'aapt2','link','-o',b/'resource.apk','--manifest',p/'validation/AndroidManifest.xml','-I',jar)
run('java','-jar',os.environ['ECJ_JAR'],'-1.8','-nowarn','-classpath',str(jar)+':'+str(p/'build-sdk/classes'),'-d',b/'classes',p/'validation/SmokeInstrumentation.java')
with zipfile.ZipFile(b/'classes.jar','w') as z:
 for f in (b/'classes').rglob('*.class'):z.write(f,f.relative_to(b/'classes'))
run('java','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--min-api','29','--lib',jar,'--classpath',p/'build-sdk/classes.jar','--output',b,b/'classes.jar')
shutil.copyfile(b/'resource.apk',b/'unsigned.apk')
with zipfile.ZipFile(b/'unsigned.apk','a') as z:z.write(b/'classes.dex','classes.dex')
run(bt/'zipalign','-f','4',b/'unsigned.apk',b/'aligned.apk')
run('java','-jar',bt/'lib/apksigner.jar','sign','--ks',os.environ['QVR_KEYSTORE'],'--ks-key-alias','qvr-modern','--ks-pass','file:'+os.environ['QVR_PASSWORD_FILE'],'--out',b/'validation.apk',b/'aligned.apk')
