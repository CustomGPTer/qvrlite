#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Build without Gradle using official SDK tools + pinned Eclipse Java compiler.
No third-party runtime dependencies are packaged. See README for prerequisites."""
import os,sys,pathlib,subprocess,zipfile,shutil,hashlib,xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
sdk=pathlib.Path(os.environ['ANDROID_HOME']);bt=sdk/'build-tools'/'37.0.0'
if not bt.exists(): bt=sdk/'android-37.0' # Archive extraction layout in the build environment.
platform=pathlib.Path(os.environ.get('ANDROID_PLATFORM_JAR',str(sdk/'platforms'/'android-37.2'/'android.jar')))
ecj_value=os.environ.get('ECJ_JAR');ecj=pathlib.Path(ecj_value) if ecj_value else None
out=root/'build-sdk';out.mkdir(exist_ok=True)
def run(*args):subprocess.run([str(x) for x in args],check=True,cwd=root)
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml');manifest.getroot().set('package','uk.co.qvr.lite');manifest.write(out/'AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
run(bt/'aapt2','compile','--dir',root/'app/src/main/res','-o',out/'resources.zip')
run(bt/'aapt2','link','-o',out/'resources.apk','--manifest',out/'AndroidManifest.xml','-I',platform,'--java',out/'generated','--min-sdk-version','29','--target-sdk-version','37','--version-code','7','--version-name','1.0.6-beta1',out/'resources.zip')
sources=list((root/'app/src/main/java').rglob('*.java'))+list((out/'generated').rglob('*.java'))
classes=out/'classes';shutil.rmtree(classes,ignore_errors=True);classes.mkdir()
if ecj:
 run('java','-jar',ecj,'-1.8','-encoding','UTF-8','-nowarn','-classpath',platform,'-d',classes,*sources)
else:
 # JDK runtime images can expose javac through its main class even when no javac launcher is installed.
 run('java','com.sun.tools.javac.Main','-source','8','-target','8','-encoding','UTF-8','-Xlint:-options','-classpath',platform,'-d',classes,*sources)
with zipfile.ZipFile(out/'classes.jar','w') as z:
 for p in sorted(classes.rglob('*.class')):z.write(p,p.relative_to(classes))
run('java','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29','--lib',platform,'--output',out,out/'classes.jar')
shutil.copyfile(out/'resources.apk',out/'unsigned.apk')
with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as z:z.write(out/'classes.dex','classes.dex')
run(bt/'zipalign','-f','-P','16','4',out/'unsigned.apk',out/'aligned.apk')
key=os.environ.get('QVR_KEYSTORE');password_file=os.environ.get('QVR_PASSWORD_FILE')
if key and password_file:
 apk=out/'QVRLite.apk'
 run('java','-jar',bt/'lib/apksigner.jar','sign','--ks',key,'--ks-key-alias',os.environ.get('QVR_KEY_ALIAS','qvr-modern'),'--ks-pass','file:'+password_file,'--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','true','--out',apk,out/'aligned.apk')
 run('java','-jar',bt/'lib/apksigner.jar','verify','--verbose','--print-certs','--min-sdk-version','23',apk)
 run(bt/'zipalign','-c','-P','16','-v','4',apk)
 print('APK:',apk);print('SHA-256:',hashlib.sha256(apk.read_bytes()).hexdigest())
else:print('Unsigned APK:',out/'aligned.apk','(set QVR_KEYSTORE and QVR_PASSWORD_FILE to sign)')
