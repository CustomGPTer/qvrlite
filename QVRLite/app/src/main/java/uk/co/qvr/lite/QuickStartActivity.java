// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.Toast;

/**
 * Transparent launcher entry. It never inflates a recorder/control page or requests permissions.
 * Widgets bypass this activity entirely. Explicit permission setup lives in RecordingSetupActivity.
 */
public final class QuickStartActivity extends Activity {
  private final Handler ui = new Handler(Looper.getMainLooper());
  private boolean attempted = false, redirecting = false;
  private long beforeHandoff, deadline;
  private final Runnable handoff =
      new Runnable() {
        public void run() {
          if (isFinishing() || isDestroyed()) return;
          if (RecordingService.startRequestsHandled != beforeHandoff) {
            finish();
            return;
          }
          if (SystemClock.elapsedRealtime() >= deadline) {
            Toast.makeText(
                    QuickStartActivity.this,
                    Str.t(R.string.open_qvrlite_to_check_recording_status),
                    Toast.LENGTH_SHORT)
                .show();
            finish();
            return;
          }
          ui.postDelayed(this, 16);
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().setWindowAnimations(0);
    if (Build.VERSION.SDK_INT >= 34) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    } else overridePendingTransition(0, 0);
    // Keep the old component name so already pinned recording shortcuts are fixed on update.
    if (getIntent().getBooleanExtra("setup_only", false)) {
      redirecting = true;
      Intent setup =
          new Intent(this, RecordingSetupActivity.class)
              .putExtra("preset", getIntent().getStringExtra("preset"))
              .addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT);
      startActivity(setup);
      finish();
      return;
    }
    // Only QVRLite's own icons carry the launch key; ignore launches from any other app.
    if (!IconStore.trusted(this, getIntent())) {
      redirecting = true;
      finish();
    }
  }

  @Override
  public void onResume() {
    super.onResume();
    if (!redirecting && !attempted) {
      attempted = true;
      begin();
    }
  }

  private void begin() {
    // Stopping an active session does not need any new permissions or visible controls.
    if (RecordingService.busy) {
      startService(new Intent(this, RecordingService.class).setAction(RecordingService.STOP));
      finish();
      return;
    }
    String mode =
        "main".equals(getIntent().getStringExtra("preset"))
            ? AppSettings.prefs(this).getString("capture_mode", "video")
            : "video";
    boolean camera =
        mode.equals("audio")
            || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    boolean microphone =
        !(mode.equals("audio")
                || (mode.equals("video") && AppSettings.prefs(this).getBoolean("audio", true)))
            || checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    if (!camera || !microphone) {
      Toast.makeText(this, Str.t(R.string.open_qvrlite_once_and_allow_camera), Toast.LENGTH_LONG)
          .show();
      finish();
      return;
    }
    try {
      beforeHandoff = RecordingService.startRequestsHandled;
      // Start from the resumed activity; remain until the service acknowledges foreground startup.
      startForegroundService(AppSettings.capture(this, getIntent().getStringExtra("preset")));
      deadline = SystemClock.elapsedRealtime() + 5000;
      ui.post(handoff);
    } catch (Exception e) {
      Toast.makeText(this, Str.f(R.string.could_not_start_recording_2, e.getMessage()), Toast.LENGTH_LONG)
          .show();
      finish();
    }
  }

  @Override
  public void finish() {
    super.finish();
    if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    else overridePendingTransition(0, 0);
  }

  @Override
  public void onDestroy() {
    ui.removeCallbacks(handoff);
    super.onDestroy();
  }
}
