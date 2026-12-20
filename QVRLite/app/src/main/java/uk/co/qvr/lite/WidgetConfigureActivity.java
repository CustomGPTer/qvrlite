// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.appwidget.*;
import android.content.*;
import android.os.*;
import org.json.*;

public final class WidgetConfigureActivity extends ProtectedActivity {
  private int widgetId;

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    widgetId =
        getIntent()
            .getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
    setResult(RESULT_CANCELED);
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) finish();
  }

  @Override
  protected void render() {
    page(Str.t(R.string.choose_recording_icon), true);
    note(Str.t(R.string.select_a_saved_icon_set_up_2));
    JSONArray items = IconStore.all(this);
    for (int n = 0; n < items.length(); n++) {
      JSONObject o = items.optJSONObject(n);
      if (o == null) continue;
      row(
          "camera",
          o.optString("name"),
          Str.t(R.string.tap_to_use_this_icon),
          () -> {
            AppSettings.prefs(this)
                .edit()
                .putString("widget_" + widgetId, o.optString("id", "back"))
                .apply();
            RecorderWidget.update(this, AppWidgetManager.getInstance(this), widgetId);
            setResult(
                RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
            finish();
          });
    }
  }
}
