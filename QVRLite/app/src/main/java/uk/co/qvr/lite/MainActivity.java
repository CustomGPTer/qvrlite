// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends UiActivity {
  /** Tests switch the opening screen off. */
  public static boolean openingOff = false;

  private Torus.Opening opening;

  private void attachOpening() {
    if (opening == null) return;
    android.view.ViewParent parent = opening.getParent();
    if (parent instanceof android.view.ViewGroup) ((android.view.ViewGroup) parent).removeView(opening);
    addContentView(opening, new android.view.ViewGroup.LayoutParams(-1, -1));
  }

  @Override
  protected void onDestroy() {
    if (opening != null) opening.cancel();
    super.onDestroy();
  }

  private final Handler ui = new Handler(Looper.getMainLooper());
  private TextView state, timer, summary;
  private Button start, stop, pause;
  private boolean resumed = false, pendingCapture = false;
  private final Runnable refresh =
      new Runnable() {
        public void run() {
          if (!resumed) return;
          boolean active = RecordingService.busy;
          start.setEnabled(!active);
          stop.setEnabled(active);
          pause.setEnabled(RecordingService.recording);
          pause.setText(RecordingService.paused ? Str.t(R.string.resume) : Str.t(R.string.pause));
          state.setText(
              active
                  ? RecordingService.status
                  : AppSettings.prefs(MainActivity.this)
                      .getString("last_status", Str.t(R.string.ready_to_record)));
          if (AppSettings.prefs(MainActivity.this).getBoolean("show_timer", true)) {
            long n =
                RecordingService.startTime > 0 && active ? RecordingService.elapsedMs() / 1000 : 0;
            timer.setText(
                String.format(Locale.UK, "%02d:%02d:%02d", n / 3600, n / 60 % 60, n % 60)
                    + (RecordingService.paused ? Str.t(R.string.paused) : ""));
            timer.setVisibility(View.VISIBLE);
          } else timer.setVisibility(View.GONE);
          ui.postDelayed(this, 500);
        }
      };

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    // The animated opening screen plays on a fresh open, never mid-recording or on rotation.
    if (b == null && !RecordingService.busy && !openingOff) {
      opening =
          new Torus.Opening(
              this, "QVRLite", Str.t(R.string.the_lighter_quick_recorder), paper, ink, accent, night ? 0xffedf3f1 : backdrop, getDrawable(R.drawable.ic_camera));
      opening.start(() -> opening = null);
    }
    IconStore.seed(this);
    IconStore.refreshPinned(this);
  }

  @Override
  public void onResume() {
    super.onResume();
    resumed = true;
    build();
    refresh.run();
    if (pendingCapture) {
      pendingCapture = false;
      ui.postDelayed(this::startFromMain, 300);
    }
  }

  @Override
  public void onPause() {
    resumed = false;
    ui.removeCallbacks(refresh);
    super.onPause();
  }

  private void build() {
    page("QVRLite", false);
    TextView over = label("QVRLITE  /  " + versionLabel(), 12, accent);
    over.setTypeface(null, Typeface.BOLD);
    over.setPadding(dp(22), dp(20), dp(22), dp(6));
    body.addView(over);
    TextView title = label(Str.t(R.string.ready_when_you_are), 28, ink);
    title.setTypeface(null, Typeface.BOLD);
    title.setPadding(dp(22), 0, dp(22), dp(12));
    body.addView(title);
    state = label(Str.t(R.string.ready_to_record), 15, secondary);
    state.setPadding(dp(22), dp(6), dp(22), dp(8));
    body.addView(state);
    timer = label("00:00:00", 36, ink);
    timer.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
    timer.setPadding(dp(22), dp(5), dp(22), dp(16));
    body.addView(timer);
    android.content.SharedPreferences p = AppSettings.prefs(this);

    String camera = Str.t(R.string.back_camera);
    try {
      for (CameraCatalog.Entry e :
          CameraCatalog.list(
              this, p.getString("camera_api", "camera2"), true))
        if (e.id.equals(p.getString("camera", ""))) camera = e.label;
    } catch (Exception ignored) {
    }
    summary =
        label(
            camera
                + "\n"
                + p.getString("resolution", "1920x1080").replace("x", " × ")
                + " · "
                + p.getInt("fps", 30)
                + " fps · "
                + p.getString("encoder", "h264").toUpperCase(Locale.UK)
                + (p.getBoolean("audio", true) ? Str.t(R.string.audio_on) : Str.t(R.string.no_audio)),
            14,
            secondary);
    summary.setPadding(dp(22), dp(8), dp(22), dp(12));
    body.addView(summary);
    LinearLayout cameras = new LinearLayout(this);
    cameras.setPadding(dp(18), 0, dp(18), dp(6));
    body.addView(cameras);
    for (String facing : new String[] {"back", "front"}) {
      Button b = new Button(this);
      b.setText(facing.equals("back") ? Str.t(R.string.back_camera) : Str.t(R.string.front_camera));
      b.setAllCaps(false);
      cameras.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1));
      b.setOnClickListener(v -> selectFacing(facing));
    }
    String mode = p.getString("capture_mode", "video");
    row(
        "camera",
        Str.t(R.string.capture_mode),
        mode.equals("photo") ? Str.t(R.string.photo) : mode.equals("audio") ? Str.t(R.string.audio_only) : Str.t(R.string.video),
        () -> {
          if (!editable()) return;
          if (AppSettings.prefs(this).getBoolean("verify", false))
            Security.unlock(this, this::chooseCaptureMode);
          else chooseCaptureMode();
        });
    start =
        button(
            mode.equals("photo")
                ? Str.t(R.string.take_photo)
                : mode.equals("audio") ? Str.t(R.string.start_audio_recording) : Str.t(R.string.start_recording),
            this::startFromMain);
    start.setTextColor(Color.WHITE);
    start.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));
    LinearLayout controls = new LinearLayout(this);
    controls.setPadding(dp(20), 0, dp(20), 0);
    body.addView(controls);
    stop = new Button(this);
    stop.setText(Str.t(R.string.stop_save));
    stop.setAllCaps(false);
    controls.addView(stop, new LinearLayout.LayoutParams(0, dp(52), 1));
    stop.setOnClickListener(v -> control(RecordingService.STOP));
    pause = new Button(this);
    pause.setText(Str.t(R.string.pause));
    pause.setAllCaps(false);
    controls.addView(pause, new LinearLayout.LayoutParams(0, dp(52), 1));
    pause.setOnClickListener(v -> control(RecordingService.PAUSE));
    row(
        "folder",
        Str.t(R.string.recordings),
        Str.t(R.string.play_export_share_and_manage_saved),
        () -> startActivity(new Intent(this, GalleryActivity.class)));
    row(
        "tool",
        Str.t(R.string.settings),
        Str.t(R.string.camera_video_repeat_recording_shortcuts_privacy),
        () -> startActivity(new Intent(this, SettingsActivity.class)));
    row(
        "pin",
        Str.t(R.string.add_a_recording_icon),
        Str.t(R.string.customise_a_direct_start_home_screen),
        () ->
            startActivity(
                new Intent(this, ShortcutEditorActivity.class).putExtra("preset", "back")));
    row(
        "file",
        Str.t(R.string.recording_details),
        Str.t(R.string.actual_settings_and_any_compatibility_adjustment),
        () ->
            show(
                Str.t(R.string.recording_details),
                p.getString("last_capture_report", Str.t(R.string.no_recording_has_started_yet))));
    section(Str.t(R.string.more), true);
    row(
        "folder",
        Str.t(R.string.more_apps),
        Str.t(R.string.every_app_on_torusapps_com),
        () -> {
          expectExternalPrompt();
          Torus.open(this, Torus.HOME);
        });
    row(
        "tool",
        Str.t(R.string.recover_interrupted_recordings),
        Str.t(R.string.attempt_to_publish_playable_recordings_left),
        () -> {
          if (!editable()) return;
          new AlertDialog.Builder(this)
              .setTitle(Str.t(R.string.recover_recordings))
              .setMessage(
                  Str.t(R.string.this_checks_unfinished_files_and_saves))
              .setPositiveButton(
                  Str.t(R.string.recover),
                  (d, w) ->
                      new Thread(
                              () -> {
                                String result = MediaFiles.recover(this);
                                ui.post(
                                    () -> {
                                      if (!isFinishing()) show(Str.t(R.string.recovery), result);
                                    });
                              },
                              "QVRLite-Recovery")
                          .start())
              .setNegativeButton(Str.t(R.string.cancel), null)
              .show();
        });
    note(
        Str.t(R.string.start_a_recording_here_or_tap));
    attachOpening();
  }

  /** The installed version, so the main screen can never show an old number. */
  private String versionLabel() {
    try {
      String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
      return v.replace("-beta", " BETA ").replace("-", " ").trim().toUpperCase(Locale.UK);
    } catch (Exception e) {
      return "BETA";
    }
  }

  private void chooseCaptureMode() {
    new AlertDialog.Builder(this)
        .setTitle(Str.t(R.string.capture_mode))
        .setItems(
            new String[] {Str.t(R.string.video), Str.t(R.string.photo), Str.t(R.string.audio_only)},
            (d, n) -> {
              AppSettings.prefs(this)
                  .edit()
                  .putString("capture_mode", new String[] {"video", "photo", "audio"}[n])
                  .apply();
              build();
            })
        .show();
  }

  private void startFromMain() {
    if (!resumed || RecordingService.busy) return;
    android.content.SharedPreferences p = AppSettings.prefs(this);
    String mode = p.getString("capture_mode", "video");
    boolean camera =
        mode.equals("audio")
            || checkSelfPermission(android.Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    boolean mic =
        !(mode.equals("audio") || (mode.equals("video") && p.getBoolean("audio", true)))
            || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    if (!camera || !mic) {
      startActivityForResult(
          new Intent(this, RecordingSetupActivity.class)
              .putExtra("preset", "main")
              .putExtra("setup_only", true),
          100);
      return;
    }
    try {
      startForegroundService(AppSettings.capture(this, "main"));
    } catch (Exception e) {
      show(Str.t(R.string.could_not_start_recording), e.getMessage());
    }
  }

  @Override
  protected void onActivityResult(int request, int code, Intent data) {
    super.onActivityResult(request, code, data);
    if (request == 100 && code == RESULT_OK) pendingCapture = true;
  }

  private void selectFacing(String facing) {
    if (!editable()) return;
    if (AppSettings.prefs(this).getBoolean("verify", false)) {
      Security.unlock(this, () -> setFacing(facing));
      return;
    }
    setFacing(facing);
  }

  private void setFacing(String facing) {
    try {
      for (CameraCatalog.Entry e :
          CameraCatalog.list(
              this, AppSettings.prefs(this).getString("camera_api", "camera2"), false))
        if (e.front == facing.equals("front")) {
          AppSettings.prefs(this).edit().putString("camera", e.id).apply();
          build();
          return;
        }
      toast(Str.f(R.string.no_camera_available, Str.side(facing)));
    } catch (Exception e) {
      toast(e.getMessage());
    }
  }

  private void control(String action) {
    if (RecordingService.busy)
      startService(new Intent(this, RecordingService.class).setAction(action));
  }

}
