#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Structural checks; does not claim runtime or cryptographic verification.
Cryptographic verification must use Android SDK apksigner verify."""
import sys,zipfile,hashlib,pathlib,xml.etree.ElementTree as E
apk=pathlib.Path(sys.argv[1]);root=pathlib.Path(__file__).resolve().parents[1]
manifest=E.parse(root/'app/src/main/AndroidManifest.xml').getroot();ns='{http://schemas.android.com/apk/res/android}'
assert 'targetSdk 37' in (root/'app/build.gradle').read_text()
assert 'minSdk 29' in (root/'app/build.gradle').read_text()
permissions={e.get(ns+'name') for e in manifest.findall('uses-permission')}
assert 'android.permission.INTERNET' not in permissions
assert permissions=={'android.permission.CAMERA','android.permission.RECORD_AUDIO','android.permission.POST_NOTIFICATIONS','android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_CAMERA','android.permission.FOREGROUND_SERVICE_MICROPHONE','android.permission.WAKE_LOCK','android.permission.ACCESS_NOTIFICATION_POLICY'}
app=manifest.find('application')
for component in list(app):
 if component.tag in ('activity','service','receiver','provider'):assert component.get(ns+'exported') in ('true','false'),component.attrib
for component in app.findall('service'):
 if component.get(ns+'name')=='.RecordingService':assert component.get(ns+'exported')=='false' and component.get(ns+'foregroundServiceType')=='camera|microphone|shortService'
provider=app.find('provider')
assert provider.get(ns+'exported')=='false' and provider.get(ns+'grantUriPermissions')=='true'
assert not any('ACCESSIBILITY' in p or 'QUERY_ALL_PACKAGES' in p for p in permissions)
with zipfile.ZipFile(apk) as z:
 assert z.testzip() is None
 assert len(z.namelist())==len(set(z.namelist()))
 assert 'classes.dex' in z.namelist() and z.read('classes.dex').startswith(b'dex\n')
 assert not any(n.endswith(('.so','.p12','.jks','.keystore')) for n in z.namelist())
print('PASS manifest policy, ZIP integrity, unique entries, DEX, no native libraries/private keys')
print('SHA-256',hashlib.sha256(apk.read_bytes()).hexdigest())
