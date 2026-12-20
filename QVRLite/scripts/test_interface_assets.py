#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Asset and compiled wiring checks. Does not claim rendered Samsung widget/lifecycle testing."""
import pathlib,subprocess,os,shutil,re,hashlib,zipfile,xml.etree.ElementTree as ET
from PIL import Image
root=pathlib.Path(__file__).resolve().parents[1];manifest=(root/'assets/icon-pack/manifest.tsv').read_text().splitlines();pairs=[line.split('\t') for line in manifest]
assert len(pairs)==10 and len({k for k,n in pairs})==10
hashes=set()
for key,name in pairs:
 p=root/'app/src/main/res/drawable-nodpi'/('pack_'+key+'.png');art=Image.open(p).convert('RGBA');assert art.size==(512,512)
 box=art.getchannel('A').getbbox();assert box and box[2]-box[0]>=490 and box[3]-box[1]>=490,('Artwork contains excess padding',key)
 hashes.add(hashlib.sha256(p.read_bytes()).hexdigest());assert (root/'assets/icon-pack'/(key+'.svg')).exists()
assert len(hashes)==10
print('PASS ten distinct editable icons, 512px PNGs and nearly full-size rounded-square artwork')
with zipfile.ZipFile(root/'build-sdk/QVRLite.apk') as z:
 pngs=[n for n in z.namelist() if '/pack_' in n and n.endswith('.png')];assert len(pngs)==10
print('PASS all ten icon assets are packaged in the APK')
ns='{http://schemas.android.com/apk/res/android}';widget=ET.parse(root/'app/src/main/res/layout/recorder_widget.xml').getroot();image=widget.find('ImageView');label=widget.find('TextView')
assert widget.get(ns+'padding')=='0dp' and image.get(ns+'layout_width')=='72dp' and image.get(ns+'layout_height')=='72dp'
assert label.get(ns+'textSize')=='14sp'
print('PASS larger 72dp normal widget, no outer padding and readable label size')
javap=shutil.which('javap') or str(pathlib.Path(os.environ['JAVA_HOME'])/'bin/javap')
def code(name):return subprocess.run([javap,'-c','-p','-classpath',str(root/'build-sdk/classes'),'uk.co.qvr.lite.'+name],capture_output=True,text=True,check=True).stdout
def method(text,name):
 headers=list(re.finditer(r'^  (?:public|protected|private).*\);$',text,re.M))
 for n,h in enumerate(headers):
  if re.search(r'\b'+name+r'\(',h.group()):return text[h.end():headers[n+1].start() if n+1<len(headers) else len(text)]
 raise AssertionError(name+' missing')
renderer=method(code('IconStore'),'bitmap');assert 'Canvas.clipPath' not in renderer and 'Canvas.drawCircle' not in renderer and 'BuiltInIcons.bitmap' in renderer
print('PASS selected artwork uses built-in resources without forced circular cropping or green frame')
w=code('RecorderWidget');assert 'WidgetSizing.iconDp' in w and 'setViewLayoutWidth' in w and 'setViewLayoutHeight' in w and 'onAppWidgetOptionsChanged' in w
assert 'android.intent.action.MY_PACKAGE_REPLACED' in w
print('PASS widget sizing is applied, recalculated on resize and refreshed after package update')
editor=code('ShortcutEditorActivity');assert 'BuiltInIcons.IDS' in editor and 'builtInPicker' in editor and 'widget_scale' in editor
assert 'chooseCameraForIcon' in editor and 'camera_label' in editor and 'camera_front' in editor
print('PASS built-in picker, per-icon size slider and per-icon camera/lens selector are wired')
app=code('AppSettings');assert 'camera_selection_note' in app and 'CameraCatalog.defaultForSide' in app
icons=code('IconStore');assert 'optString:(Ljava/lang/String;Ljava/lang/String;)' in icons and 'preset' in icons
assert 'putExtra' in icons
print('PASS icon camera choice reaches capture with same-side fallback reporting')
s=code('SettingsActivity');pause=method(s,'onPause');assert pause.index('rememberScroll')<pause.index('onPause:')
assert 'restoreScrollAfterLayout' in s and 'settings_visit' in s
u=code('UiActivity');launch=method(u,'startActivityForResult');assert '262144' in launch and 'android.intent.category.HOME' in launch
assert 'AppSettings.leaveForHome' in method(u,'onUserLeaveHint')
print('PASS settings captures position before pause; child launches and Home use separate visit behaviour')
