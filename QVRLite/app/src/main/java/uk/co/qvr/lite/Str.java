// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;
import android.os.SystemClock;
import java.util.concurrent.ConcurrentHashMap;

/** On-screen text, read from res/values/strings.xml or the phone language's translation. */
public final class Str {
  private static volatile Context app;

  private Str() {}

  /** Called once from AppSettings.attachBaseContext, before any other QVRLite code runs. */
  static void init(Context c) {
    app = c;
  }

  public static String t(int id) {
    return context().getString(id);
  }

  public static String f(int id, Object... args) {
    return context().getString(id, args);
  }

  /** Display word for an internal camera side value ("back" or "front"). */
  public static String side(String side) {
    return "front".equals(side) ? t(R.string.side_front) : "back".equals(side) ? t(R.string.side_back) : side;
  }

  /** "Preparing …" status for an internal capture mode ("video", "photo" or "audio"). */
  public static String preparing(String mode) {
    return "photo".equals(mode) ? t(R.string.preparing_photo) : "audio".equals(mode) ? t(R.string.preparing_audio) : t(R.string.preparing_video);
  }

  /** Display word for an internal lens kind ("ultra-wide", "telephoto" or "main"). */
  public static String lensKind(String kind) {
    return "ultra-wide".equals(kind) ? t(R.string.lens_ultra_wide) : "telephoto".equals(kind) ? t(R.string.lens_telephoto) : t(R.string.lens_main);
  }

  private static volatile Context localized;
  private static volatile String localizedTag = "";

  /** Languages the app has text for, in the order shown in Settings > Language. Keep res/xml/locales_config.xml in step. */
  static final String[] LANGUAGES = {"en", "zh-CN", "de", "es", "fr", "pt-BR", "ru", "hi"};

  /** Each language's name written in that language, matching LANGUAGES. */
  private static final String[] LANGUAGE_NAMES = {
    "English", "简体中文", "Deutsch", "Español", "Français", "Português (Brasil)", "Русский", "हिन्दी"
  };

  /** The in-app choice: "" follows the phone (and Android's App languages); a tag from LANGUAGES fixes the app language. */
  static String language() {
    return AppSettings.prefs(base()).getString("app_language", "");
  }

  /** The language name shown in Settings, written in its own language. */
  static String languageLabel(String tag) {
    for (int n = 0; n < LANGUAGES.length; n++) if (LANGUAGES[n].equals(tag)) return LANGUAGE_NAMES[n];
    return t(R.string.automatic_phone_language);
  }

  private static Context base() {
    Context c = app;
    if (c == null) throw new IllegalStateException("QVRLite text requested before start-up");
    return c;
  }

  /** The language Android has set for this app (App languages, Android 13+); "" when it follows the phone. */
  private static volatile String appTags;
  private static volatile long appTagsAt;

  /** Re-read Android's app language before the next text lookup; called as each screen opens. */
  static void recheck() {
    appTags = null;
  }

  private static String appTags(Context c) {
    String t = appTags;
    long now = SystemClock.elapsedRealtime();
    if (t == null || now - appTagsAt > 5000) {
      t = Build.VERSION.SDK_INT >= 33 ? Api33.appLocales(c) : "";
      appTags = t;
      appTagsAt = now;
    }
    return t;
  }

  private static final class Api33 {
    static String appLocales(Context c) {
      try {
        android.app.LocaleManager m = c.getSystemService(android.app.LocaleManager.class);
        return m == null ? "" : m.getApplicationLocales().toLanguageTags();
      } catch (Exception e) {
        return "";
      }
    }
  }

  /** The language tag the app's text is currently shown in, such as "zh-CN" or "en-GB". */
  static String current() {
    return context().getResources().getConfiguration().getLocales().get(0).toLanguageTag();
  }

  private static final ConcurrentHashMap<String, Context> fixed = new ConcurrentHashMap<>();

  /** A text in a given language (a tag from LANGUAGES), whatever language the app is shown in. */
  static String in(String tag, int id) {
    Context l = fixed.get(tag);
    if (l == null) {
      l = withLocales(base(), tag);
      fixed.put(tag, l);
    }
    return l.getString(id);
  }

  private static Context withLocales(Context c, String tags) {
    Configuration conf = new Configuration(c.getResources().getConfiguration());
    conf.setLocales(LocaleList.forLanguageTags(tags));
    return c.createConfigurationContext(conf);
  }

  private static Context context() {
    Context c = base();
    String tag = language();
    if (tag.isEmpty()) tag = appTags(c);
    if (tag.isEmpty()) return c;
    Context l = localized;
    if (l == null || !tag.equals(localizedTag)) {
      l = withLocales(c, tag);
      localized = l;
      localizedTag = tag;
    }
    return l;
  }
}
