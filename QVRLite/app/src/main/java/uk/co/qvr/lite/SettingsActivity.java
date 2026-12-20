// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class SettingsActivity extends ProtectedActivity {
  private SharedPreferences p;
  private SettingsScrollState scroll;
  private boolean showingSettings = false, restorePending = false;

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    p = AppSettings.prefs(this);
    scroll = new SettingsScrollState(AppSettings.settingsVisit());
    if (b != null && b.getLong("settings_visit", Long.MIN_VALUE) == AppSettings.settingsVisit())
      scroll.remember(AppSettings.settingsVisit(), b.getInt("settings_y", 0));
  }

  private String s(String k, String d) {
    return p.getString(k, d);
  }

  private boolean on(String k, boolean d) {
    return p.getBoolean(k, d);
  }

  private void rememberScroll() {
    if (scroll == null) return;
    if (scroll.token() != AppSettings.settingsVisit()) {
      scroll.restore(AppSettings.settingsVisit());
      return;
    }
    if (showingSettings
        && !restorePending
        && body != null
        && body.getParent() instanceof ScrollView)
      scroll.remember(AppSettings.settingsVisit(), ((ScrollView) body.getParent()).getScrollY());
  }

  @Override
  protected void onPause() {
    rememberScroll();
    super.onPause();
  }

  @Override
  public void onStop() {
    super.onStop();
    showingSettings = false;
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    rememberScroll();
    b.putLong("settings_visit", scroll.token());
    b.putInt("settings_y", scroll.restore(AppSettings.settingsVisit()));
    super.onSaveInstanceState(b);
  }

  private void restoreScrollAfterLayout() {
    final ScrollView view = (ScrollView) body.getParent();
    restorePending = true;
    view.getViewTreeObserver()
        .addOnGlobalLayoutListener(
            new ViewTreeObserver.OnGlobalLayoutListener() {
              public void onGlobalLayout() {
                if (view.getHeight() == 0) return;
                view.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                if (body.getParent() == view) {
                  view.scrollTo(0, scroll.restore(AppSettings.settingsVisit()));
                  restorePending = false;
                }
              }
            });
  }

  private void changed() {
    rememberScroll();
    if (night != AppSettings.dark(this)) {
      recreate();
      return;
    }
    render();
  }

  private interface Toggle {
    void set(boolean value);
  }

  private void toggle(String icon, String title, String summary, String key, boolean fallback) {
    toggleCustom(
        icon,
        title,
        summary,
        on(key, fallback),
        v -> {
          p.edit().putBoolean(key, v).apply();
          changed();
        },
        null);
  }

  private void toggleCustom(
      String icon, String title, String summary, boolean value, Toggle setter, Runnable detail) {
    LinearLayout r = row(icon, title, summary, null);
    Switch sw = new Switch(this);
    sw.setChecked(value);
    sw.setContentDescription(title);
    r.addView(sw, new LinearLayout.LayoutParams(-2, -2));
    sw.setOnCheckedChangeListener(
        (b, v) -> {
          if (!editable()) {
            sw.setOnCheckedChangeListener(null);
            sw.setChecked(!v);
            changed();
            return;
          }
          setter.set(v);
        });
    r.setOnClickListener(
        v -> {
          if (!editable()) return;
          if (detail != null) detail.run();
          else sw.setChecked(!sw.isChecked());
        });
  }

  /** The label shown for a choice setting's current value; an unknown value is shown as it is. */
  private String choiceLabel(String key, String fallback, String[] values, String[] labels) {
    String v = s(key, fallback);
    int n = Arrays.asList(values).indexOf(v);
    return n >= 0 && n < labels.length ? labels[n] : v;
  }

  private void chooseLanguage() {
    if (!editable()) return;
    String[] values = new String[Str.LANGUAGES.length + 1];
    values[0] = "";
    System.arraycopy(Str.LANGUAGES, 0, values, 1, Str.LANGUAGES.length);
    String[] labels = new String[values.length];
    for (int n = 0; n < values.length; n++) labels[n] = Str.languageLabel(values[n]);
    new AlertDialog.Builder(this)
        .setTitle(Str.t(R.string.language))
        .setSingleChoiceItems(
            labels,
            Arrays.asList(values).indexOf(Str.language()),
            (d, n) -> {
              d.dismiss();
              if (values[n].equals(Str.language())) return;
              p.edit().putString("app_language", values[n]).commit();
              startActivity(
                  new Intent(this, MainActivity.class)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            })
        .setNegativeButton(Str.t(R.string.cancel), null)
        .show();
  }

  private void choose(String title, String key, String[] labels, String[] values, String fallback) {
    if (!editable()) return;
    int selected = Arrays.asList(values).indexOf(s(key, fallback));
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setSingleChoiceItems(
            labels,
            selected,
            (d, n) -> {
              SharedPreferences.Editor edit = p.edit().putString(key, values[n]);
              edit.apply();
              d.dismiss();
              changed();
            })
        .setNegativeButton(Str.t(R.string.cancel), null)
        .show();
  }

  private void integerChoice(
      String title, String key, String[] labels, int[] values, int fallback) {
    if (!editable()) return;
    int selected = -1;
    for (int n = 0; n < values.length; n++) if (values[n] == p.getInt(key, fallback)) selected = n;
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setSingleChoiceItems(
            labels,
            selected,
            (d, n) -> {
              p.edit().putInt(key, values[n]).apply();
              d.dismiss();
              changed();
            })
        .setNegativeButton(Str.t(R.string.cancel), null)
        .show();
  }

  private void number(
      String title, String key, int fallback, int min, int max, String explanation) {
    if (!editable()) return;
    EditText t = new EditText(this);
    t.setInputType(InputType.TYPE_CLASS_NUMBER);
    t.setText(Integer.toString(p.getInt(key, fallback)));
    t.setSelectAllOnFocus(true);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(explanation)
            .setView(t)
            .setPositiveButton(Str.t(R.string.save), null)
            .setNegativeButton(Str.t(R.string.cancel), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        int n = Integer.parseInt(t.getText().toString());
                        if (n < min || n > max) throw new Exception();
                        p.edit().putInt(key, n).apply();
                        d.dismiss();
                        changed();
                      } catch (Exception e) {
                        t.setError(Str.f(R.string.enter, min, max));
                      }
                    }));
    d.show();
  }

  private void textSetting(String title, String key, String fallback, int max, String help) {
    if (!editable()) return;
    EditText t = new EditText(this);
    t.setSingleLine();
    t.setText(s(key, fallback));
    t.setSelectAllOnFocus(true);
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(help)
            .setView(t)
            .setPositiveButton(Str.t(R.string.save), null)
            .setNegativeButton(Str.t(R.string.cancel), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      String value = t.getText().toString().trim();
                      try {
                        if (value.length() > max)
                          throw new IllegalArgumentException(Str.f(R.string.maximum_characters, max));
                        if (key.equals("file_extension") && !value.matches("[A-Za-z0-9]{1,10}"))
                          throw new IllegalArgumentException(
                              Str.t(R.string.use_1_10_letters_or_digits));
                        if (key.equals("file_prefix") && value.matches(".*[/\\\\\\p{Cntrl}].*"))
                          throw new IllegalArgumentException(
                              Str.t(R.string.do_not_include_slashes_or_control));
                        if (key.equals("file_pattern")) {
                          new java.text.SimpleDateFormat(value, Locale.UK).format(new Date());
                          if (value.isEmpty() || value.contains("/") || value.contains("\\"))
                            throw new IllegalArgumentException(
                                Str.t(R.string.use_a_date_pattern_without_path));
                        }
                        p.edit().putString(key, value).apply();
                        d.dismiss();
                        changed();
                      } catch (Exception e) {
                        t.setError(e.getMessage());
                      }
                    }));
    d.show();
  }

  private String cameraSummary() {
    try {
      for (CameraCatalog.Entry e :
          CameraCatalog.list(this, s("camera_api", "camera2"), true))
        if (e.id.equals(s("camera", ""))) return e.label;
    } catch (Exception ignored) {
    }
    return Str.t(R.string.back_camera_default);
  }

  private String bitrate(int n) {
    return n == 0 ? Str.t(R.string.default_automatic) : n + " Mbps";
  }

  @Override
  protected void render() {
    if (p == null) p = AppSettings.prefs(this);
    if (scroll == null) scroll = new SettingsScrollState(AppSettings.settingsVisit());
    scroll.restore(AppSettings.settingsVisit());
    page(Str.t(R.string.settings), true);
    showingSettings = true;
    restorePending = true;
    if (RecordingService.busy) note(Str.t(R.string.recording_is_active_stop_and_save));
    section(Str.t(R.string.general_settings), false);
    row(
        "bell",
        Str.t(R.string.notifications),
        Str.f(R.string.recording_works_with_notifications_off_tap, (getSystemService(NotificationManager.class).areNotificationsEnabled() ? Str.t(R.string.on) : Str.t(R.string.off))),
        () -> {
          try {
            startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
          } catch (ActivityNotFoundException e) {
            startActivity(
                new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
          }
        });
    toggle(
        "bell",
        Str.t(R.string.recording_complete),
        Str.t(R.string.show_an_alert_after_recording_stops),
        "complete_notice",
        false);
    toggleCustom(
        "dnd",
        Str.t(R.string.enable_do_not_disturb_while_recording),
        Str.t(R.string.requires_do_not_disturb_access_released),
        on("dnd", false),
        v -> {
          if (v
              && !getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted()) {
            new AlertDialog.Builder(this)
                .setTitle(Str.t(R.string.do_not_disturb_access))
                .setMessage(
                    Str.t(R.string.allow_qvrlite_to_control_its_recording))
                .setPositiveButton(
                    Str.t(R.string.open_settings),
                    (d, w) ->
                        startActivity(
                            new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)))
                .setNegativeButton(Str.t(R.string.cancel), null)
                .show();
            changed();
          } else {
            p.edit().putBoolean("dnd", v).apply();
            changed();
          }
        },
        null);
    toggle(
        "pause",
        Str.t(R.string.pause_and_resume),
        Str.t(R.string.show_pause_and_resume_buttons_in),
        "notification_pause",
        false);
    row(
        "folder",
        s("tree", "").isEmpty() ? "DCIM/QVRLite/" : Str.t(R.string.selected_output_folder),
        on("hide_system", false)
            ? Str.t(R.string.hidden_recordings_use_private_app_storage)
            : s("tree", "").isEmpty()
                ? Str.t(R.string.storage_location_for_saved_videos)
                : Str.t(R.string.tap_to_change_or_reset_the),
        () -> {
          if (!editable()) return;
          new AlertDialog.Builder(this)
              .setTitle(Str.t(R.string.save_location))
              .setItems(
                  new String[] {Str.t(R.string.choose_folder_sd_card), Str.t(R.string.use_default_gallery_folders)},
                  (d, n) -> {
                    if (n == 0) {
                      Intent i =
                          new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                              .addFlags(
                                  Intent.FLAG_GRANT_READ_URI_PERMISSION
                                      | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                      | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                      startActivityForResult(i, 71);
                    } else {
                      p.edit().remove("tree").apply();
                      changed();
                    }
                  })
              .show();
        });
    boolean ignored =
        getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    row(
        "battery",
        Str.t(R.string.ignoring_battery_optimizations),
        ignored
            ? Str.t(R.string.battery_optimisation_is_already_disabled)
            : Str.t(R.string.open_battery_settings_and_choose_unrestricted),
        () -> {
          try {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
          } catch (Exception e) {
            startActivity(
                new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
          }
        });

    section(Str.t(R.string.view_settings), true);
    row(
        "camera",
        Str.t(R.string.camera_api),
        s("camera_api", "camera2").equals("camera1") ? Str.t(R.string.legacy_camera1) : Str.t(R.string.camera2_api),
        () -> {
          if (!editable()) return;
          new AlertDialog.Builder(this)
              .setTitle(Str.t(R.string.camera_api))
              .setSingleChoiceItems(
                  new String[] {Str.t(R.string.camera2_recommended), Str.t(R.string.legacy_camera1)},
                  s("camera_api", "camera2").equals("camera1") ? 1 : 0,
                  (d, n) -> {
                    p.edit()
                        .putString("camera_api", n == 0 ? "camera2" : "camera1")
                        .remove("camera")
                        .apply();
                    d.dismiss();
                    changed();
                  })
              .setNegativeButton(Str.t(R.string.cancel), null)
              .show();
        });
    row("aperture", Str.t(R.string.camera_2), cameraSummary(), this::chooseCamera);
    row(
        "focus",
        Str.t(R.string.autofocus_mode),
        focusName(s("focus", "continuous")),
        () ->
            choose(
                Str.t(R.string.autofocus_mode),
                "focus",
                new String[] {
                  Str.t(R.string.continuous_video), Str.t(R.string.auto_focus_at_start), Str.t(R.string.fixed_off), Str.t(R.string.macro), Str.t(R.string.infinity)
                },
                new String[] {"continuous", "auto", "off", "macro", "infinity"},
                "continuous"));
    row(
        "noise",
        Str.t(R.string.noise_reduction_algorithm),
        choiceLabel("noise", "default", new String[] {"default", "off", "fast", "high", "minimal", "zsl"}, new String[] {
                  Str.t(R.string.default_text), Str.t(R.string.off), Str.t(R.string.fast), Str.t(R.string.high_quality), Str.t(R.string.minimal), Str.t(R.string.zero_shutter_lag)
                }),
        () ->
            choose(
                Str.t(R.string.noise_reduction),
                "noise",
                new String[] {
                  Str.t(R.string.default_text), Str.t(R.string.off), Str.t(R.string.fast), Str.t(R.string.high_quality), Str.t(R.string.minimal), Str.t(R.string.zero_shutter_lag)
                },
                new String[] {"default", "off", "fast", "high", "minimal", "zsl"},
                "default"));
    toggle(
        "video",
        Str.t(R.string.video_stabilization),
        Str.t(R.string.use_supported_video_stabilisation_for_the),
        "stabilize",
        false);
    toggle("timer", Str.t(R.string.show_timer), Str.t(R.string.show_the_timer_in_the_main), "show_timer", true);

    section(Str.t(R.string.video_settings), true);
    row(
        "file",
        Str.t(R.string.file_name_format),
        filenameExample(),
        () -> {
          if (!editable()) return;
          new AlertDialog.Builder(this)
              .setTitle(Str.t(R.string.file_name_format))
              .setItems(
                  new String[] {
                    "2026_11_14_18_09_47",
                    "20261114_180947",
                    "14-11-2026_18-09-47",
                    "20261114_180947_123",
                    Str.t(R.string.custom_date_pattern)
                  },
                  (d, n) -> {
                    if (n == 4) {
                      textSetting(
                          Str.t(R.string.custom_date_pattern),
                          "file_pattern",
                          "yyyy_MM_dd_HH_mm_ss",
                          80,
                          Str.t(R.string.java_date_format_for_example_yyyy));
                      return;
                    }
                    p.edit()
                        .putString(
                            "file_pattern",
                            new String[] {
                                  "yyyy_MM_dd_HH_mm_ss",
                                  "yyyyMMdd_HHmmss",
                                  "dd-MM-yyyy_HH-mm-ss",
                                  "yyyyMMdd_HHmmss_SSS"
                                }
                                [n])
                        .apply();
                    changed();
                  })
              .show();
        });
    row(
        "text",
        Str.t(R.string.save_videos_prefix),
        s("file_prefix", "").isEmpty() ? Str.t(R.string.no_prefix) : s("file_prefix", ""),
        () ->
            textSetting(
                Str.t(R.string.video_filename_prefix),
                "file_prefix",
                "",
                40,
                Str.t(R.string.optional_text_before_the_date_for)));
    row(
        "encoder",
        Str.t(R.string.file_extension),
        Str.f(R.string.changes_the_filename_only_not_the, s("file_extension", "mp4")),
        () ->
            textSetting(
                Str.t(R.string.video_file_extension),
                "file_extension",
                "mp4",
                10,
                Str.t(R.string.mp4_is_recommended_a_different_extension)));
    row(
        "orientation",
        Str.t(R.string.video_orientation),
        choiceLabel("orientation", "auto", new String[] {
                  "auto", "portrait", "landscape", "reverse_portrait", "reverse_landscape"
                }, new String[] {
                  Str.t(R.string.auto_at_recording_start),
                  Str.t(R.string.portrait),
                  Str.t(R.string.landscape),
                  Str.t(R.string.reverse_portrait),
                  Str.t(R.string.reverse_landscape)
                }),
        () ->
            choose(
                Str.t(R.string.video_orientation),
                "orientation",
                new String[] {
                  Str.t(R.string.auto_at_recording_start),
                  Str.t(R.string.portrait),
                  Str.t(R.string.landscape),
                  Str.t(R.string.reverse_portrait),
                  Str.t(R.string.reverse_landscape)
                },
                new String[] {
                  "auto", "portrait", "landscape", "reverse_portrait", "reverse_landscape"
                },
                "auto"));
    row(
        "hd",
        Str.t(R.string.video_resolution),
        s("resolution", "1920x1080").replace("x", " × "),
        this::chooseResolution);
    toggle(
        "tool",
        Str.t(R.string.video_aspect_ratio_fix),
        Str.t(R.string.choose_a_supported_size_matching_the),
        "aspect_fix",
        false);
    row(
        "video",
        Str.t(R.string.frame_rate),
        p.getInt("fps", 30) == 0 ? Str.t(R.string.default_text) : Str.f(R.string.fps_requested, p.getInt("fps", 30)),
        () ->
            integerChoice(
                Str.t(R.string.frame_rate),
                "fps",
                new String[] {
                  Str.t(R.string.default_text),
                  "15 fps",
                  "24 fps",
                  "25 fps",
                  "30 fps",
                  "60 fps",
                  Str.t(R.string.t_120_fps_if_standard_session_supports)
                },
                new int[] {0, 15, 24, 25, 30, 60, 120},
                30));

    row(
        "encoder",
        Str.t(R.string.video_encoder),
        s("encoder", "h264").toUpperCase(Locale.UK),
        () ->
            choose(
                Str.t(R.string.video_encoder),
                "encoder",
                new String[] {Str.t(R.string.h_264_recommended), "HEVC / H.265", "MPEG-4 SP", Str.t(R.string.h_263_legacy)},
                new String[] {"h264", "hevc", "mpeg4", "h263"},
                "h264"));
    row(
        "mic",
        Str.t(R.string.audio_source),
        choiceLabel("audio_source", "camcorder", new String[] {
                  "camcorder", "mic", "default", "recognition", "communication", "unprocessed"
                }, new String[] {
                  Str.t(R.string.camcorder),
                  Str.t(R.string.microphone),
                  Str.t(R.string.default_text),
                  Str.t(R.string.voice_recognition),
                  Str.t(R.string.voice_communication),
                  Str.t(R.string.unprocessed_if_supported)
                }),
        () ->
            choose(
                Str.t(R.string.audio_source),
                "audio_source",
                new String[] {
                  Str.t(R.string.camcorder),
                  Str.t(R.string.microphone),
                  Str.t(R.string.default_text),
                  Str.t(R.string.voice_recognition),
                  Str.t(R.string.voice_communication),
                  Str.t(R.string.unprocessed_if_supported)
                },
                new String[] {
                  "camcorder", "mic", "default", "recognition", "communication", "unprocessed"
                },
                "camcorder"));
    row(
        "bitrate",
        Str.t(R.string.audio_bitrate),
        p.getInt("audio_kbps", 128) + " kbps",
        () ->
            integerChoice(
                Str.t(R.string.audio_bitrate),
                "audio_kbps",
                new String[] {
                  "64 kbps", "96 kbps", Str.t(R.string.t_128_kbps_default), "192 kbps", "256 kbps", "320 kbps"
                },
                new int[] {64, 96, 128, 192, 256, 320},
                128));
    row(
        "sound",
        Str.t(R.string.audio_sample_rate),
        p.getInt("audio_hz", 48000) + " Hz",
        () ->
            integerChoice(
                Str.t(R.string.audio_sample_rate),
                "audio_hz",
                new String[] {
                  "8000 Hz", "16000 Hz", "22050 Hz", "32000 Hz", "44100 Hz", Str.t(R.string.t_48000_hz_default)
                },
                new int[] {8000, 16000, 22050, 32000, 44100, 48000},
                48000));
    toggleCustom(
        "mute",
        Str.t(R.string.no_sound),
        Str.t(R.string.do_not_record_microphone_audio_with),
        !on("audio", true),
        v -> {
          p.edit().putBoolean("audio", !v).apply();
          changed();
        },
        null);
    row(
        "zoom",
        String.format(Locale.UK, Str.t(R.string.zoom_value_1f), p.getFloat("zoom", 1)),
        Str.t(R.string.values_are_limited_to_the_selected),
        () -> decimal(Str.t(R.string.zoom), "zoom", 1, 1, 20));
    row(
        "drop",
        Str.t(R.string.color_effect),
        choiceLabel("effect", "none", new String[] {
                  "none",
                  "mono",
                  "negative",
                  "sepia",
                  "aqua",
                  "posterize",
                  "solarize",
                  "blackboard",
                  "whiteboard"
                }, new String[] {
                  Str.t(R.string.none),
                  Str.t(R.string.monochrome),
                  Str.t(R.string.negative),
                  Str.t(R.string.sepia),
                  Str.t(R.string.aqua),
                  Str.t(R.string.posterize),
                  Str.t(R.string.solarize),
                  Str.t(R.string.blackboard),
                  Str.t(R.string.whiteboard)
                }),
        () ->
            choose(
                Str.t(R.string.color_effect),
                "effect",
                new String[] {
                  Str.t(R.string.none),
                  Str.t(R.string.monochrome),
                  Str.t(R.string.negative),
                  Str.t(R.string.sepia),
                  Str.t(R.string.aqua),
                  Str.t(R.string.posterize),
                  Str.t(R.string.solarize),
                  Str.t(R.string.blackboard),
                  Str.t(R.string.whiteboard)
                },
                new String[] {
                  "none",
                  "mono",
                  "negative",
                  "sepia",
                  "aqua",
                  "posterize",
                  "solarize",
                  "blackboard",
                  "whiteboard"
                },
                "none"));
    toggle(
        "moon",
        Str.t(R.string.night_vision),
        Str.t(R.string.use_a_supported_low_light_scene),
        "night_vision",
        false);

    section(Str.t(R.string.repeat_recording_2), true);
    toggleCustom(
        "clock",
        Str.f(R.string.limit_time, AppSettings.duration(p.getInt("clip_seconds", 600))),
        Str.t(R.string.stop_or_start_the_next_clip),
        on("time_on", false),
        v -> {
          p.edit().putBoolean("time_on", v).apply();
          changed();
        },
        () ->
            number(
                Str.t(R.string.time_per_clip_seconds),
                "clip_seconds",
                600,
                1,
                86400,
                Str.t(R.string.enable_the_switch_to_apply_this_2)));
    toggleCustom(
        "storage",
        Str.f(R.string.maximum_file_size_of_video_mb, p.getInt("clip_mb", 300)),
        Str.t(R.string.approximate_per_file_limit_devices_and),
        on("size_on", true),
        v -> {
          p.edit().putBoolean("size_on", v).apply();
          changed();
        },
        () ->
            number(
                Str.t(R.string.maximum_clip_size_mb),
                "clip_mb",
                300,
                1,
                20000,
                Str.t(R.string.enable_the_switch_to_apply_this)));
    int repeats = p.getInt("repeat_count", 0);
    toggleCustom(
        "repeat",
        Str.f(R.string.repeat_recording, (repeats == 0 ? Str.t(R.string.no_limit) : Str.f(R.string.clips_total, repeats))),
        Str.t(R.string.start_another_file_at_a_time),
        on("repeat", true),
        v -> {
          p.edit().putBoolean("repeat", v).putBoolean("dashcam", false).apply();
          changed();
        },
        () ->
            number(
                Str.t(R.string.total_clips_per_session),
                "repeat_count",
                0,
                0,
                10000,
                Str.t(R.string.t_0_continue_until_you_stop_recording)));
    toggleCustom(
        "car",
        Str.t(R.string.dash_cam_mode),
        Str.f(R.string.keep_the_newest_clips_in_a, p.getInt("dashcam_keep", 5)),
        on("dashcam", false),
        v -> {
          p.edit().putBoolean("dashcam", v).putBoolean("repeat", false).apply();
          changed();
        },
        () ->
            number(
                Str.t(R.string.dashcam_clips_to_keep),
                "dashcam_keep",
                5,
                1,
                500,
                Str.t(R.string.only_files_created_in_dashcam_mode)));

    section(Str.t(R.string.shortcut_settings), true);
    row(
        "repeat",
        Str.t(R.string.make_a_new_shortcut),
        Str.t(R.string.custom_name_camera_and_icon_uses),
        () -> editor("new"));
    row(
        "pin",
        Str.t(R.string.dynamic_shortcut_manager),
        Str.t(R.string.manage_the_shortcuts_shown_when_you),
        () -> startActivity(new Intent(this, ShortcutManagerActivity.class)));
    section(Str.t(R.string.widget_settings), true);
    row(
        "backcam",
        Str.t(R.string.back_camera_widget),
        Str.t(R.string.choose_an_icon_and_add_a_2),
        () -> editor("back"));
    row(
        "front",
        Str.t(R.string.front_camera_widget),
        Str.t(R.string.choose_an_icon_and_add_a_2),
        () -> editor("front"));

    section(Str.t(R.string.security_settings), true);
    toggle(
        "hidden",
        Str.t(R.string.hide_video_in_gallery),
        Str.t(R.string.hide_the_recordings_list_inside_qvrlite),
        "hide_own",
        false);
    toggle(
        "hidden",
        Str.t(R.string.hide_video_from_system),
        Str.t(R.string.new_recordings_use_private_app_storage),
        "hide_system",
        true);
    toggleCustom(
        "shield",
        Str.t(R.string.verify_user),
        Str.t(R.string.require_a_pin_for_settings_and),
        on("verify", false),
        v -> {
          if (v && !Security.hasPin(this))
            Security.change(
                this,
                () -> {
                  p.edit().putBoolean("verify", true).apply();
                  changed();
                });
          else {
            p.edit().putBoolean("verify", v).apply();
            changed();
          }
        },
        null);
    row(
        "password",
        Str.t(R.string.enter_password),
        Security.hasPin(this) ? Str.t(R.string.change_your_pin) : Str.t(R.string.no_pin_set),
        () -> {
          if (editable()) Security.change(this, this::changed);
        });
    section(Str.t(R.string.theme_settings), true);
    row(
        "theme",
        Str.t(R.string.night_mode),
        choiceLabel("theme", "system", new String[] {"system", "light", "dark"}, new String[] {Str.t(R.string.follow_system), Str.t(R.string.light), Str.t(R.string.dark)}),
        () ->
            choose(
                Str.t(R.string.night_mode),
                "theme",
                new String[] {Str.t(R.string.follow_system), Str.t(R.string.light), Str.t(R.string.dark)},
                new String[] {"system", "light", "dark"},
                "system"));
    row("theme", Str.t(R.string.language), Str.languageLabel(Str.language()), this::chooseLanguage);
    section(Str.t(R.string.about_qvrlite), true);
    row("eye", Str.t(R.string.website), "torusapps.com/qvrlite", () -> link(Torus.PAGE));
    row(
        "bell",
        Str.t(R.string.check_for_updates),
        Str.f(R.string.you_have_opens_qvrlite_s_page, Torus.friendlyVersion(this)),
        () -> link(Torus.PAGE));
    row("folder", Str.t(R.string.more_apps), Str.t(R.string.every_app_on_torusapps_com), () -> link(Torus.HOME));
    row("shield", Str.t(R.string.privacy_policy), "torusapps.com/privacy", () -> link(Torus.PRIVACY));
    row("text", Str.t(R.string.email), Torus.EMAIL, () -> link("mailto:" + Torus.EMAIL));
    row("text", Str.t(R.string.open_source_gpl), Str.t(R.string.view_source_and_licence), () -> link(Torus.SOURCE));
    note("QVRLite " + Torus.friendlyVersion(this) + "\n" + Torus.COPYRIGHT + "\n" + Torus.CREDIT);
    section(Str.t(R.string.help_every_setting_explained), true);
    note(Str.t(R.string.tap_a_section_for_what_each));
    for (int group = 0; group < SettingsHelp.GROUPS.length; group++) {
      final int index = group;
      row("tool", Str.t(SettingsHelp.GROUPS[group]),
          Str.f(R.string.options_explained, SettingsHelp.ENTRIES[group].length), () -> showSettingsHelp(index));
    }
    restoreScrollAfterLayout();
  }

  private void showSettingsHelp(int group) {
    ScrollView scroll = new ScrollView(this);
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(dp(22), dp(12), dp(22), dp(20));
    for (int[] entry : SettingsHelp.ENTRIES[group]) {
      TextView heading = label(Str.t(entry[0]), 16, ink);
      heading.setTypeface(null, android.graphics.Typeface.BOLD);
      heading.setPadding(0, dp(14), 0, dp(6));
      content.addView(heading);
      TextView explanation = label(Str.t(entry[1]), 14, ink);
      explanation.setLineSpacing(dp(3), 1);
      content.addView(explanation);
    }
    scroll.addView(content);
    new AlertDialog.Builder(this).setTitle(Str.t(SettingsHelp.GROUPS[group]))
        .setView(scroll).setPositiveButton(Str.t(R.string.close), null).show();
  }

  private String focusName(String v) {
    return v.equals("continuous") ? Str.t(R.string.continuous_video) : v;
  }

  private String filenameExample() {
    try {
      return s("file_prefix", "")
          + new java.text.SimpleDateFormat(s("file_pattern", "yyyy_MM_dd_HH_mm_ss"), Locale.UK)
              .format(new Date())
          + "."
          + s("file_extension", "mp4");
    } catch (Exception e) {
      return Str.t(R.string.invalid_date_pattern);
    }
  }

  private void chooseCamera() {
    if (!editable()) return;
    try {
      List<CameraCatalog.Entry> entries =
          CameraCatalog.list(this, s("camera_api", "camera2"), true);
      String[] labels = new String[entries.size()];
      int selected = 0;
      for (int n = 0; n < labels.length; n++) {
        labels[n] = entries.get(n).label;
        if (entries.get(n).id.equals(s("camera", ""))) selected = n;
      }
      new AlertDialog.Builder(this)
          .setTitle(Str.t(R.string.camera_2))
          .setSingleChoiceItems(
              labels,
              selected,
              (d, n) -> {
                p.edit().putString("camera", entries.get(n).id).apply();
                d.dismiss();
                changed();
              })
          .setNegativeButton(Str.t(R.string.cancel), null)
          .show();
    } catch (Exception e) {
      show(Str.t(R.string.camera_unavailable), e.getMessage());
    }
  }

  private void chooseResolution() {
    if (!editable()) return;
    ArrayList<String> values = new ArrayList<>(), labels = new ArrayList<>();
    values.add("highest");
    labels.add(Str.t(R.string.highest_supported));
    try {
      if (s("camera_api", "camera2").equals("camera2")) {
        List<CameraCatalog.Entry> entries =
            CameraCatalog.list(this, "camera2", true);
        String id = s("camera", entries.isEmpty() ? "0" : entries.get(0).id);
        String physical = id.contains("/") ? id.split("/", 2)[1] : CameraCatalog.logical(id);
        StreamConfigurationMap map =
            getSystemService(CameraManager.class)
                .getCameraCharacteristics(physical)
                .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] sizes = map.getOutputSizes(MediaRecorder.class);
        Arrays.sort(
            sizes,
            (a, b) ->
                Long.compare(
                    (long) b.getWidth() * b.getHeight(), (long) a.getWidth() * a.getHeight()));
        for (Size z : sizes)
          if (z.getWidth() % 2 == 0 && z.getHeight() % 2 == 0) {
            String v = z.getWidth() + "x" + z.getHeight();
            if (!values.contains(v)) {
              values.add(v);
              labels.add(v.replace("x", " × "));
            }
          }
      }
    } catch (Exception ignored) {
    }
    for (String v : new String[] {"3840x2160", "1920x1080", "1280x720", "640x480"})
      if (!values.contains(v)) {
        values.add(v);
        labels.add(Str.f(R.string.requested, v.replace("x", " × ")));
      }
    choose(
        Str.t(R.string.video_resolution),
        "resolution",
        labels.toArray(new String[0]),
        values.toArray(new String[0]),
        "1920x1080");
  }

  private void decimal(String title, String key, float fallback, float min, float max) {
    if (!editable()) return;
    EditText t = new EditText(this);
    t.setInputType(
        InputType.TYPE_CLASS_NUMBER
            | InputType.TYPE_NUMBER_FLAG_DECIMAL
            | InputType.TYPE_NUMBER_FLAG_SIGNED);
    t.setText(Float.toString(p.getFloat(key, fallback)));
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(t)
            .setPositiveButton(Str.t(R.string.save), null)
            .setNegativeButton(Str.t(R.string.cancel), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        float n = Float.parseFloat(t.getText().toString());
                        if (Float.isNaN(n) || n < min || n > max) throw new Exception();
                        p.edit().putFloat(key, n).apply();
                        d.dismiss();
                        changed();
                      } catch (Exception e) {
                        t.setError(Str.f(R.string.enter, min, max));
                      }
                    }));
    d.show();
  }

  private void editor(String type) {
    startActivity(new Intent(this, ShortcutEditorActivity.class).putExtra("preset", type));
  }

  @Override
  protected void onActivityResult(int r, int code, Intent data) {
    super.onActivityResult(r, code, data);
    if (r == 71 && code == RESULT_OK && data != null && data.getData() != null) {
      try {
        Uri uri = data.getData();
        getContentResolver()
            .takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        p.edit().putString("tree", uri.toString()).apply();
      } catch (Exception e) {
        toast(Str.f(R.string.folder_access_failed, e.getMessage()));
      }
    }
  }


  /** Opens a TorusApps.com page or email in another app; the app itself never goes online. */
  private void link(String url) {
    expectExternalPrompt();
    Torus.open(this, url);
  }
}
