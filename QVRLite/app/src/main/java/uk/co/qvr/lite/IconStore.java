// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import java.io.*;
import java.util.*;
import org.json.*;

public final class IconStore {
  /** The resource of an icon's default name, or 0 for the app's own name. */
  private static int defaultNameId(String id) {
    if (id.equals("open")) return 0;
    if (id.equals("front")) return R.string.front_camera_recorder;
    if (id.equals("back")) return R.string.back_camera_recorder;
    return R.string.video_recorder;
  }

  public static String defaultName(String id) {
    int r = defaultNameId(id);
    return r == 0 ? "QVRLite" : Str.t(r);
  }

  /** True when a saved name is still a default name in any of the app's languages, so it follows the app language. */
  static boolean isDefaultName(String id, String name) {
    int r = defaultNameId(id);
    if (r == 0) return name.equals("QVRLite");
    for (String tag : Str.LANGUAGES) if (name.equals(Str.in(tag, r))) return true;
    return false;
  }

  /** Puts recording icons, the app icon menu and widgets into the current language. */
  public static void languageChanged(Context c) {
    try {
      ShortcutManager m = c.getSystemService(ShortcutManager.class);
      LinkedHashMap<String, ShortcutInfo> all = new LinkedHashMap<>();
      for (ShortcutInfo s : m.getPinnedShortcuts()) all.put(s.getId(), s);
      for (ShortcutInfo s : m.getDynamicShortcuts()) all.put(s.getId(), s);
      ArrayList<ShortcutInfo> updates = new ArrayList<>();
      for (ShortcutInfo s : all.values()) {
        Intent i = s.getIntent();
        if (i == null || i.getComponent() == null || !c.getPackageName().equals(i.getComponent().getPackageName())) continue;
        updates.add(info(c, get(c, s.getId())));
      }
      if (!updates.isEmpty()) m.updateShortcuts(updates);
    } catch (Exception ignored) {
    }
    RecorderWidget.refresh(c);
  }

  public static JSONObject get(Context c, String id) {
    try {
      JSONObject all = new JSONObject(AppSettings.prefs(c).getString("icon_configs", "{}"));
      JSONObject o = all.optJSONObject(id);
      if (o != null) {
        String name = o.optString("name", "");
        if (!name.isEmpty() && isDefaultName(id, name)) o.put("name", defaultName(id));
        return o;
      }
      return new JSONObject()
          .put("id", id)
          .put("type", id)
          .put("name", defaultName(id))
          .put("image", "");
    } catch (Exception e) {
      return new JSONObject();
    }
  }

  public static void save(Context c, JSONObject item) throws Exception {
    JSONObject all = new JSONObject(AppSettings.prefs(c).getString("icon_configs", "{}"));
    all.put(item.getString("id"), item);
    if (!AppSettings.prefs(c).edit().putString("icon_configs", all.toString()).commit())
      throw new IOException(Str.t(R.string.icon_settings_could_not_be_saved));
    RecorderWidget.refresh(c);
  }

  public static JSONArray all(Context c) {
    JSONArray out = new JSONArray();
    LinkedHashSet<String> ids =
        new LinkedHashSet<>(Arrays.asList("open", "current", "back", "front"));
    try {
      JSONObject a = new JSONObject(AppSettings.prefs(c).getString("icon_configs", "{}"));
      Iterator<String> i = a.keys();
      while (i.hasNext()) ids.add(i.next());
      for (String id : ids) out.put(get(c, id));
    } catch (Exception ignored) {
    }
    return out;
  }

  public static final int BITMAP_SIZE = 384;

  public static Bitmap bitmap(Context c, JSONObject item) {
    Bitmap photo = BuiltInIcons.bitmap(c, item.optString("builtin", ""));
    String path = item.optString("image", "");
    if (photo == null && !path.isEmpty())
      try {
        File file = new File(path);
        if (file.getCanonicalPath()
            .startsWith(new File(c.getFilesDir(), "icons").getCanonicalPath() + File.separator))
          photo = BitmapFactory.decodeFile(path);
      } catch (Exception ignored) {
      }
    Bitmap result = Bitmap.createBitmap(BITMAP_SIZE, BITMAP_SIZE, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(result);
    Paint paint = new Paint(3);
    if (photo != null) {
      // Preserve the selected artwork and transparency; no forced green frame or circular crop.
      float factor =
          Math.min(BITMAP_SIZE / (float) photo.getWidth(), BITMAP_SIZE / (float) photo.getHeight());
      float w = photo.getWidth() * factor, h = photo.getHeight() * factor;
      canvas.drawBitmap(
          photo,
          null,
          new RectF(
              (BITMAP_SIZE - w) / 2,
              (BITMAP_SIZE - h) / 2,
              (BITMAP_SIZE + w) / 2,
              (BITMAP_SIZE + h) / 2),
          paint);
      photo.recycle();
    } else {
      paint.setColor(0xff087f70);
      canvas.drawRoundRect(6, 6, BITMAP_SIZE - 6, BITMAP_SIZE - 6, 88, 88, paint);
      String type = item.optString("type", "current");
      UiActivity.Symbol glyph =
          new UiActivity.Symbol(
              type.equals("back")
                  ? "backcam"
                  : type.equals("front") ? "front" : "camera",
              Color.WHITE);
      glyph.setBounds(88, 88, 296, 296);
      glyph.draw(canvas);
    }
    return result;
  }

  public static void setImage(Context c, JSONObject item, Bitmap image) throws Exception {
    File folder = new File(c.getFilesDir(), "icons");
    if (!folder.isDirectory() && !folder.mkdirs())
      throw new IOException(Str.t(R.string.cannot_create_icons_folder));
    File f = new File(folder, item.getString("id") + ".png");
    Bitmap scaled = Bitmap.createBitmap(BITMAP_SIZE, BITMAP_SIZE, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(scaled);
    float factor =
        Math.max((float) BITMAP_SIZE / image.getWidth(), (float) BITMAP_SIZE / image.getHeight());
    float w = image.getWidth() * factor, h = image.getHeight() * factor;
    canvas.drawBitmap(
        image,
        null,
        new RectF(
            (BITMAP_SIZE - w) / 2,
            (BITMAP_SIZE - h) / 2,
            (BITMAP_SIZE + w) / 2,
            (BITMAP_SIZE + h) / 2),
        new Paint(3));
    try (FileOutputStream out = new FileOutputStream(f)) {
      scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
      out.getFD().sync();
    }
    scaled.recycle();
    item.remove("builtin");
    item.put("image", f.getAbsolutePath());
    save(c, item);
  }

  public static final String LAUNCH_KEY = "launch_key";

  /** Random per-install key carried by QVRLite's own icons; other apps cannot read or guess it. */
  public static synchronized String launchKey(Context c) {
    android.content.SharedPreferences p = AppSettings.prefs(c);
    String key = p.getString("launch_key", "");
    if (key.length() < 32) {
      byte[] b = new byte[24];
      new java.security.SecureRandom().nextBytes(b);
      key = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
      p.edit().putString("launch_key", key).commit();
    }
    return key;
  }

  /** True only for launches from QVRLite's own home-screen icons. */
  public static boolean trusted(Context c, Intent i) {
    String given = i == null ? null : i.getStringExtra(LAUNCH_KEY);
    if (given == null) return false;
    return java.security.MessageDigest.isEqual(
        given.getBytes(java.nio.charset.StandardCharsets.UTF_8),
        launchKey(c).getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  /**
   * Adds the launch key to icons pinned by earlier versions, so they keep working. Runs once per
   * app version; only the intent is changed, labels and pictures are kept.
   */
  public static void refreshPinned(Context c) {
    android.content.SharedPreferences p = AppSettings.prefs(c);
    long version;
    try {
      version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
    } catch (Exception e) {
      return;
    }
    if (p.getLong("shortcuts_keyed_for", 0) == version) return;
    try {
      ShortcutManager m = c.getSystemService(ShortcutManager.class);
      LinkedHashMap<String, ShortcutInfo> all = new LinkedHashMap<>();
      for (ShortcutInfo s : m.getPinnedShortcuts()) all.put(s.getId(), s);
      for (ShortcutInfo s : m.getDynamicShortcuts()) all.put(s.getId(), s);
      ArrayList<ShortcutInfo> updates = new ArrayList<>();
      for (ShortcutInfo s : all.values()) {
        Intent i = s.getIntent();
        if (i == null || i.getComponent() == null) continue;
        if (!i.getComponent().getClassName().equals(QuickStartActivity.class.getName())) continue;
        if (trusted(c, i)) continue;
        Intent keyed = new Intent(i).putExtra(LAUNCH_KEY, launchKey(c));
        updates.add(new ShortcutInfo.Builder(c, s.getId()).setIntent(keyed).build());
      }
      if (updates.isEmpty() || m.updateShortcuts(updates))
        p.edit().putLong("shortcuts_keyed_for", version).apply();
    } catch (Exception ignored) {
    }
  }

  public static Intent launch(Context c, JSONObject item) {
    String type = item.optString("type", "current");
    if (type.equals("open")) return new Intent(c, MainActivity.class).setAction(Intent.ACTION_VIEW);
    return new Intent(c, QuickStartActivity.class)
        .setAction(Intent.ACTION_VIEW)
        .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        .putExtra("preset", item.optString("id", type))
        .putExtra(LAUNCH_KEY, launchKey(c));
  }

  public static ShortcutInfo info(Context c, JSONObject item) {
    String name = item.optString("name", "QVRLite");
    return new ShortcutInfo.Builder(c, item.optString("id", "current"))
        .setShortLabel(name.length() > 24 ? name.substring(0, 24) : name)
        .setLongLabel(name)
        .setIcon(Icon.createWithBitmap(bitmap(c, item)))
        .setIntent(launch(c, item))
        .build();
  }

  public static void seed(Context c) {
    if (AppSettings.prefs(c).getBoolean("dynamic_seeded", false)) return;
    try {
      ShortcutManager m = c.getSystemService(ShortcutManager.class);
      ArrayList<ShortcutInfo> list = new ArrayList<>();
      for (String id : new String[] {"back", "front", "current"})
        if (list.size() < m.getMaxShortcutCountPerActivity()) list.add(info(c, get(c, id)));
      m.setDynamicShortcuts(list);
      AppSettings.prefs(c).edit().putBoolean("dynamic_seeded", true).apply();
    } catch (Exception ignored) {
    }
  }
}
