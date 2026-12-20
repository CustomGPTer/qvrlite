#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Compiled route and theme checks for unwanted QVRLite shortcut control-screen rendering.
This does not measure a Samsung launcher's own animations or prove camera capture.
"""
import pathlib,os,re,subprocess,shutil,xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
javap=shutil.which('javap') or str(pathlib.Path(os.environ['JAVA_HOME'])/'bin/javap')
def bytecode(name):return subprocess.run([javap,'-c','-p','-classpath',str(root/'build-sdk/classes'),'uk.co.qvr.lite.'+name],capture_output=True,text=True,check=True).stdout
ns='{http://schemas.android.com/apk/res/android}'
app=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot().find('application')
components={n.get(ns+'name'):n for n in app.findall('activity')}
quick=components['.QuickStartActivity'];assert quick.get(ns+'theme')=='@style/QuickActionTheme';assert quick.get(ns+'taskAffinity')=='';assert quick.get(ns+'excludeFromRecents')=='true'
styles=ET.parse(root/'app/src/main/res/values/styles.xml').getroot();theme=next(x for x in styles.findall('style') if x.get('name')=='QuickActionTheme');attrs={i.get('name'):i.text for i in theme.findall('item')}
assert attrs['android:windowIsTranslucent']=='true' and attrs['android:windowBackground']=='@android:color/transparent'
assert attrs['android:backgroundDimEnabled']=='false' and attrs['android:windowDisablePreview']=='true' and attrs['android:windowAnimationStyle']=='@null'
assert 'windowNoDisplay' not in ''.join(attrs.keys()),'Do not replace resumed handoff with a non-visible/no-display activity'
print('PASS recording shortcut theme is transparent, has no dim, disables starting preview and app window animations')
code=bytecode('QuickStartActivity');assert 'extends android.app.Activity' in code
for forbidden in ['setContentView','Preparing recording controls','Recording control','Method page:','requestPermissions:','setTheme:']:
 assert forbidden not in code,forbidden
assert 'startForegroundService:' in code and 'RecordingService.startRequestsHandled' in code
assert 'RecordingService.recording' not in code,'Shortcut must finish on service handoff, not wait for full camera startup'
print('PASS compiled shortcut creates no QVRLite control page or permission dialog and finishes after foreground-service handoff')
service=bytecode('RecordingService');start=service.index('public int onStartCommand(');end=service.index('private void failure(',start);startpath=service[start:end]
assert startpath.index('Method startForeground:')<startpath.index('Field startRequestsHandled:')
print('PASS service acknowledgement occurs after typed foreground startup')
widget=bytecode('RecorderWidget');assert 'PendingIntent.getForegroundService:' in widget and 'QuickStartActivity' not in widget
assert 'preset' in widget
print('PASS recording widgets route directly to foreground service without shortcut activity')
assert components['.RecordingSetupActivity'].get(ns+'exported')=='false'
assert 'RecordingSetupActivity' in bytecode('MainActivity') and 'RecordingSetupActivity' in bytecode('ShortcutEditorActivity')
print('PASS visible permission setup is separate and opened from app controls')
assert '.FlashlightActivity' not in components
print('PASS no flashlight activity is declared')
