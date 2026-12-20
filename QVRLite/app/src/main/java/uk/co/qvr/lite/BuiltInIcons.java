// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/**
 * Original packaged icon artwork. This selector changes appearance only, never the camera/action.
 */
public final class BuiltInIcons {
  public static final String[] IDS = {
    "shopping",
    "car",
    "clock",
    "house",
    "electricity",
    "calculator",
    "calendar",
    "notes",
    "music",
    "weather"
  };
  public static final int[] NAMES = {
    R.string.shopping,
    R.string.car,
    R.string.clock,
    R.string.house,
    R.string.electricity,
    R.string.calculator,
    R.string.calendar,
    R.string.notes,
    R.string.music,
    R.string.weather
  };
  private static final int[] RES = {
    R.drawable.pack_shopping,
    R.drawable.pack_car,
    R.drawable.pack_clock,
    R.drawable.pack_house,
    R.drawable.pack_electricity,
    R.drawable.pack_calculator,
    R.drawable.pack_calendar,
    R.drawable.pack_notes,
    R.drawable.pack_music,
    R.drawable.pack_weather
  };

  public static Bitmap bitmap(Context c, String id) {
    for (int n = 0; n < IDS.length; n++)
      if (IDS[n].equals(id)) return BitmapFactory.decodeResource(c.getResources(), RES[n]);
    return null;
  }

  public static String name(String id) {
    for (int n = 0; n < IDS.length; n++) if (IDS[n].equals(id)) return Str.t(NAMES[n]);
    return Str.t(R.string.default_text);
  }
}
