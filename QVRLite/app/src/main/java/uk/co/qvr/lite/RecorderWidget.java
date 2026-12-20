// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.util.TypedValue;
import android.widget.RemoteViews;
import org.json.*;

/** An icon-sized widget whose user-tap PendingIntent starts the camera service directly. */
public final class RecorderWidget extends AppWidgetProvider {
  public static void refresh(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, RecorderWidget.class))) update(c, m, id);
  }

  public static void update(Context c, AppWidgetManager m, int id) {
    String preset = AppSettings.prefs(c).getString("widget_" + id, "back");
    JSONObject icon = IconStore.get(c, preset);
    String type = icon.optString("type", "back");
    Bundle options = m.getAppWidgetOptions(id);
    int availableWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
        availableHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
    int labelHeight = (int) Math.ceil(18 * c.getResources().getConfiguration().fontScale);
    int size =
        WidgetSizing.iconDp(
            icon.optInt("widget_scale", 100), availableWidth, availableHeight, labelHeight);
    int legacySize = WidgetSizing.legacyBucket(size);
    RemoteViews v =
        new RemoteViews(
            c.getPackageName(),
            Build.VERSION.SDK_INT >= 31
                ? R.layout.recorder_widget
                : legacySize == 56
                    ? R.layout.recorder_widget_small
                    : legacySize == 72 ? R.layout.recorder_widget : R.layout.recorder_widget_large);
    if (Build.VERSION.SDK_INT >= 31) {
      v.setViewLayoutWidth(R.id.widget_icon, size, TypedValue.COMPLEX_UNIT_DIP);
      v.setViewLayoutHeight(R.id.widget_icon, size, TypedValue.COMPLEX_UNIT_DIP);
    }

    Bitmap b = IconStore.bitmap(c, icon);
    boolean active = RecordingService.busy && !type.equals("open");
    if (active) {
      Canvas canvas = new Canvas(b);
      Paint p = new Paint(3);
      p.setColor(0xffe64452);
      float unit = IconStore.BITMAP_SIZE / 192f;
      canvas.drawCircle(157 * unit, 35 * unit, 27 * unit, p);
      p.setColor(Color.WHITE);
      canvas.drawRect(147 * unit, 25 * unit, 167 * unit, 45 * unit, p);
    }
    v.setImageViewBitmap(R.id.widget_icon, b);
    v.setTextViewText(R.id.widget_label, icon.optString("name", IconStore.defaultName(preset)));
    v.setContentDescription(
        R.id.widget_icon,
        icon.optString("name") + (active ? Str.t(R.string.tap_to_stop_and_save) : Str.t(R.string.tap_to_start)));
    Intent i;
    PendingIntent click;
    if (type.equals("open")) {
      i = new Intent(c, MainActivity.class);
      click =
          PendingIntent.getActivity(
              c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    } else {
      i =
          new Intent(c, RecordingService.class)
              .setAction(RecordingService.TOGGLE)
              .putExtra("preset", preset)
              .setData(Uri.parse("qvr://widget/" + id));
      click =
          PendingIntent.getForegroundService(
              c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    v.setOnClickPendingIntent(R.id.widget_root, click);
    m.updateAppWidget(id, v);
  }

  @Override
  public void onAppWidgetOptionsChanged(
      Context c, AppWidgetManager manager, int id, Bundle options) {
    super.onAppWidgetOptionsChanged(c, manager, id, options);
    update(c, manager, id);
  }

  @Override
  public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    for (int id : ids) update(c, m, id);
  }

  @Override
  public void onReceive(Context c, Intent i) {
    super.onReceive(c, i);
    if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) refresh(c);

    if ("uk.co.qvr.lite.WIDGET_PINNED".equals(i.getAction())) {
      int id =
          i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
      if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
        AppSettings.prefs(c).edit().putString("widget_" + id, i.getStringExtra("preset")).apply();
        update(c, AppWidgetManager.getInstance(c), id);
      }
    }
  }

  @Override
  public void onDeleted(Context c, int[] ids) {
    android.content.SharedPreferences.Editor e = AppSettings.prefs(c).edit();
    for (int id : ids) e.remove("widget_" + id);
    e.apply();
  }
}
