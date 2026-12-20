#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Check compiled Lite removal boundaries and independent Android identity."""
from pathlib import Path
import os,re,shutil,subprocess,xml.etree.ElementTree as ET,zipfile
p=Path(__file__).resolve().parents[1]
javap=str(p.parents[1]/'toolchain/jdk/bin/javap')
if not os.path.exists(javap): javap=shutil.which('javap') or str(Path(os.environ.get('JAVA_HOME',''))/'bin/javap')
def _texts():
 # On-screen text now lives in strings.xml; map the resource ids each class loads back to their English text.
 ids=dict(re.findall(r'public static final int (\w+)=(0x[0-9a-f]+);',(p/'build-sdk/generated/uk/co/qvr/lite/R.java').read_text()))
 xml=ET.parse(p/'app/src/main/res/values/strings.xml').getroot()
 return {int(ids[e.get('name')],16):(e.text or '').replace("\\'","'") for e in xml.findall('string') if e.get('name') in ids}
TEXTS=_texts()
def code(name):
 c=subprocess.check_output([javap,'-c','-p','-classpath',str(p/'build-sdk/classes'),'uk.co.qvr.lite.'+name],text=True)
 used=[TEXTS[int(v)] for v in re.findall(r'// int (\d+)',c) if int(v) in TEXTS]
 return c+'\n'+'\n'.join('// String '+t for t in used)
ns='{http://schemas.android.com/apk/res/android}'
a=ET.parse(p/'app/src/main/AndroidManifest.xml').getroot().find('application')
assert a.get(ns+'label')=='QVRLite'
assert a.find('provider').get(ns+'authorities')=='uk.co.qvr.lite.recordings'
assert '.FlashlightActivity' not in {x.get(ns+'name') for x in a.findall('activity')}
service=code('RecordingService')
for unwanted in ['setTorchMode','FLASH_MODE_TORCH','toggleTorch','Vibrator','VibrationEffect','MediaActionSound','LocationManager','setLocation:','makePreview','attachPreview','notification_title','repeat_fix','wb_on','wb_mode']:
 assert unwanted not in service,unwanted
assert 'QVRLite' in service and 'CONTROL_AWB_MODE' in service and 'setVideoEncodingBitRate' in service
print('PASS Lite engine has no flashlight, recording vibration/sound, location tagging or live-preview path')

stop = service[service.index('private void finishClip('):service.index('private static java.lang.String describe(')]
assert stop.index('Method closeCameraInput:') < stop.index('android/media/MediaRecorder.stop:')
assert 'CameraCaptureSession.stopRepeating:' in service and 'CameraDevice.close:' in service
print('PASS Camera2 input closes before encoder stop to protect file finalisation')

settings=code('SettingsActivity')
for unwanted in ['Flashlight','Vibrate when','Shutter sound','Fix wide angle lens not working','Preview mode','Custom notification bar','Store location data','String Bitrate','String White balance','String Exposure','Fix repeat recording not working','String Quick Video Recorder','String Video Recorder','String Back Camera Recorder','String Front Camera Recorder']:
 assert unwanted not in settings,unwanted
for keep in ['Pause and resume','Camera API','Autofocus mode','Noise reduction algorithm','Video stabilization','Show Timer','Video resolution','Frame rate','Video encoder','Audio bitrate','Audio sample rate','Color effect','Night vision','Dash cam mode','Make A New Shortcut','Dynamic Shortcut Manager','Back camera widget','Front camera widget','Hide video from system','Verify user']:
 assert keep in settings,keep
print('PASS selected settings are removed and retained feature controls remain compiled')
for name in ['MainActivity','IconStore','RecorderWidget','WidgetConfigureActivity','ShortcutEditorActivity','SettingsHelp','AppSettings']:
 c=code(name)
 assert 'Flashlight' not in c and 'FlashlightActivity' not in c and 'setTorchMode' not in c,name
assert 'TextureView' not in code('MainActivity')
print('PASS no flashlight entry point remains in main screen, icon editor, widgets, help or application startup')
with zipfile.ZipFile(p/'build-sdk/QVRLite.apk') as z:
 dex=z.read('classes.dex')
 assert b'Luk/co/qvr/lite/RecordingService;' in dex
 assert b'Luk/co/qvr/offline/' not in dex
 assert b'FlashlightActivity' not in dex
 assert not any(x.startswith('lib/') for x in z.namelist())
print('PASS APK uses separate Lite classes and needs no CPU-specific native libraries')
