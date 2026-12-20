// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;

/** Visible permission setup, opened deliberately from QVRLite rather than by a recording icon. */
public final class RecordingSetupActivity extends UiActivity {
  private final Handler ui = new Handler(Looper.getMainLooper());
  private boolean requested = false, foreground = false;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    page(Str.t(R.string.set_up_recording), true);
    note(
        Str.t(R.string.allow_camera_and_microphone_access_here_2));
    setResult(RESULT_CANCELED);
  }

  @Override
  public void onResume() {
    super.onResume();
    foreground = true;
    if (!requested) begin();
  }

  @Override
  public void onPause() {
    foreground = false;
    super.onPause();
  }

  private void begin() {
    ArrayList<String> permissions = new ArrayList<>();
    String mode =
        "main".equals(getIntent().getStringExtra("preset"))
            ? AppSettings.prefs(this).getString("capture_mode", "video")
            : "video";
    if (!mode.equals("audio")
        && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
      permissions.add(Manifest.permission.CAMERA);
    if ((mode.equals("audio")
            || (mode.equals("video") && AppSettings.prefs(this).getBoolean("audio", true)))
        && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.RECORD_AUDIO);
    if (permissions.isEmpty()) {
      setResult(RESULT_OK);
      finish();
      return;
    }
    requested = true;
    requestPermissions(permissions.toArray(new String[0]), 70);
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(code, permissions, results);
    requested = false;
    for (int result : results)
      if (result != PackageManager.PERMISSION_GRANTED) {
        toast(
            Str.t(R.string.recording_permission_was_not_granted_allow));
        finish();
        return;
      }
    ui.post(
        () -> {
          if (foreground) begin();
        });
  }
}
