// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.AlertDialog;
import android.view.WindowManager;

/** No protected content is inflated before the PIN gate; returning from background relocks. */
public abstract class ProtectedActivity extends UiActivity {
  private boolean unlocked = false;
  private AlertDialog gate;

  protected abstract void render();

  protected boolean mayDisplay() {
    return !AppSettings.prefs(this).getBoolean("verify", false) || unlocked;
  }

  @Override
  public void onResume() {
    super.onResume();
    if (AppSettings.prefs(this).getBoolean("verify", false)) {
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
      if (!unlocked) {
        page(Str.t(R.string.qvrlite_locked), true);
        note(Str.t(R.string.unlock_to_access_settings_and_recordings));
        gate =
            Security.unlock(
                this,
                () -> {
                  unlocked = true;
                  render();
                });
        return;
      }
    } else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    render();
  }

  @Override
  public void onStop() {
    super.onStop();
    if (gate != null) {
      gate.setOnCancelListener(null);
      gate.dismiss();
      gate = null;
    }
    if (AppSettings.prefs(this).getBoolean("verify", false)) {
      unlocked = false;
      page(Str.t(R.string.qvrlite_locked), true);
    }
  }
}
