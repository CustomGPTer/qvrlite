// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.*;

public final class RecorderTile extends TileService {
  @Override
  public void onStartListening() {
    super.onStartListening();
    Tile t = getQsTile();
    if (t != null) {
      t.setState(RecordingService.busy ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
      t.setLabel(RecordingService.busy ? Str.t(R.string.qvrlite_recording) : Str.t(R.string.open_qvrlite));
      t.updateTile();
    }
  }

  // The Intent overload is required on API 29–33; the PendingIntent overload was added at API 34.
  @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
  @Override
  public void onClick() {
    super.onClick();
    Intent i =
        new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    if (Build.VERSION.SDK_INT >= 34)
      startActivityAndCollapse(
          PendingIntent.getActivity(
              this, 23, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    else startActivityAndCollapse(i);
  }
}
