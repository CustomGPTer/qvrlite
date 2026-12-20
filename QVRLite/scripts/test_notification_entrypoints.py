#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Inspect compiled start paths for the notification-denial regression.
This is bytecode validation, not an Android runtime recording test.
"""
import os,pathlib,re,subprocess,shutil
root=pathlib.Path(__file__).resolve().parents[1]
javap=shutil.which('javap')
if not javap and os.environ.get('JAVA_HOME'):
 candidate=pathlib.Path(os.environ['JAVA_HOME'])/'bin/javap'
 if candidate.exists():javap=str(candidate)
if not javap:raise RuntimeError('Install a JDK with javap on PATH or set JAVA_HOME')
checks=[('RecordingService','onStartCommand'),('MainActivity','startFromMain'),('QuickStartActivity','begin'),('RecordingSetupActivity','begin'),('ShortcutEditorActivity','hasPermissions')]
for name,method in checks:
 result=subprocess.run([str(javap),'-c','-p','-classpath',str(root/'build-sdk/classes'),'uk.co.qvr.lite.'+name],capture_output=True,text=True,check=True).stdout
 headers=list(re.finditer(r'^  (?:public|protected|private).*\);$',result,re.M))
 body=None
 for i,h in enumerate(headers):
  if re.search(r'\b'+method+r'\(',h.group()):body=result[h.end():headers[i+1].start() if i+1<len(headers) else len(result)];break
 assert body is not None,(name,method,'missing compiled method')
 assert 'POST_NOTIFICATIONS' not in body and 'areNotificationsEnabled' not in body,(name,method,'notification gate in recording start path')
 assert 'android.permission.CAMERA' in body and 'android.permission.RECORD_AUDIO' in body,(name,method,'recording permission checks removed')
 if name=='RecordingService':assert 'startForeground:' in body,'Foreground service notification must still be supplied to Android'
 print('PASS',name+'.'+method+': camera/microphone checks retained; no notification permission gate')
settings=subprocess.run([str(javap),'-c','-p','-classpath',str(root/'build-sdk/classes'),'uk.co.qvr.lite.SettingsActivity'],capture_output=True,text=True,check=True).stdout
assert 'android.settings.APP_NOTIFICATION_SETTINGS' in settings
print('PASS Notifications control opens Android app notification settings')
