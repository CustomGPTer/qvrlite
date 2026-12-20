#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
import pathlib,os,subprocess
root=pathlib.Path(__file__).resolve().parents[1];out=root/'build-tests';out.mkdir(exist_ok=True)
source=root/'app/src/main/java/uk/co/qvr/lite';tests=root/'app/src/test/java/uk/co/qvr/lite'
files=[root/'build-sdk/generated/uk/co/qvr/lite/R.java',tests/'Str.java',source/'RecordingListPolicy.java',source/'SettingsHelp.java',tests/'RecordingListPolicyTest.java',source/'CapturePolicy.java',source/'SettingsScrollState.java',source/'WidgetSizing.java',tests/'CapturePolicyTest.java',tests/'InterfacePolicyTest.java']
ecj=os.environ.get('ECJ_JAR')
cmd=['java','-jar',ecj,'-1.8','-nowarn','-d',str(out)] if ecj else ['javac','--release','8','-d',str(out)]
subprocess.run(cmd+list(map(str,files)),check=True)
for name in ['CapturePolicyTest','InterfacePolicyTest','RecordingListPolicyTest']:subprocess.run(['java','-Dqvr.strings='+str(root/'app/src/main/res/values/strings.xml'),'-cp',str(out),'uk.co.qvr.lite.'+name],check=True)
