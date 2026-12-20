// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite.validation;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import uk.co.qvr.lite.*;

/** Integration checks against the installed APK. Does not qualify Samsung hardware behaviour. */
public final class SmokeInstrumentation extends Instrumentation {
  private Activity activity;
  private boolean requireDenied = false, focused = false;
  private Context c;
  private final StringBuilder report = new StringBuilder();

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    requireDenied = b != null && "denied".equals(b.getString("notifications"));
    focused = b != null && "pause".equals(b.getString("focus"));
    start();
  }

  private void result(String name, boolean pass) {
    report.append(pass ? "PASS " : "FAIL ").append(name).append('\n');
    Bundle status = new Bundle();
    status.putString("stream", "CHECK " + (pass ? "PASS " : "FAIL ") + name + "\n");
    sendStatus(0, status);
  }

  private View find(View v, String text) {
    if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return v;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int n = 0; n < g.getChildCount(); n++) {
        View found = find(g.getChildAt(n), text);
        if (found != null) return found;
      }
    }
    return null;
  }

  // Software emulation can keep the UI queue busy with timer/drawing messages.
  // Observe lifecycle completion instead of requiring an unbounded globally-idle queue.
  private void waitForLayout(Activity a) {
    long deadline = SystemClock.elapsedRealtime() + 45000;
    while (SystemClock.elapsedRealtime() < deadline) {
      final boolean[] ready = {false};
      runOnMainSync(() -> {
        ViewGroup content = a.findViewById(android.R.id.content);
        ready[0] = content != null && content.getChildCount() > 0
            && content.getChildAt(0).getWidth() > 0 && content.getChildAt(0).getHeight() > 0;
      });
      if (ready[0]) return;
      SystemClock.sleep(100);
    }
    throw new IllegalStateException("View layout timed out: " + a.getClass().getSimpleName());
  }

  private void uiBarrier() {
    runOnMainSync(() -> {});
    if (activity != null && !activity.isFinishing()) waitForLayout(activity);
    SystemClock.sleep(100);
  }

  private Activity launch(Class<?> type) {
    ActivityMonitor monitor = addMonitor(type.getName(), null, false);
    runOnMainSync(() -> c.startActivity(new Intent(c, type)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)));
    Activity a = waitForMonitorWithTimeout(monitor, 45000);
    removeMonitor(monitor);
    if (a == null) throw new IllegalStateException("Activity launch timed out: " + type.getName());
    waitForLayout(a);
    return a;
  }

  private ScrollView scroll(View view) {
    if (view instanceof ScrollView) return (ScrollView) view;
    if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) view;
      for (int n = 0; n < group.getChildCount(); n++) {
        ScrollView found = scroll(group.getChildAt(n));
        if (found != null) return found;
      }
    }
    return null;
  }

  private void click(String text) {
    runOnMainSync(
        () -> {
          View v = find(activity.getWindow().getDecorView(), text);
          if (v == null) throw new IllegalStateException("Missing control " + text);
          while (!v.hasOnClickListeners() && v.getParent() instanceof View)
            v = (View) v.getParent();
          if (!v.performClick()) throw new IllegalStateException("Control is not clickable: " + text);
        });
    uiBarrier();
  }

  private boolean awaitRecording(int seconds) throws Exception {
    long end = SystemClock.elapsedRealtime() + seconds * 1000L;
    while (SystemClock.elapsedRealtime() < end) {
      if (RecordingService.recording) return true;
      if (!RecordingService.busy && SystemClock.elapsedRealtime() > end - seconds * 1000L + 2000)
        return false;
      Thread.sleep(200);
    }
    return false;
  }

  private boolean awaitPauseState(boolean expected, int seconds) throws Exception {
    long end = SystemClock.elapsedRealtime() + seconds * 1000L;
    while (SystemClock.elapsedRealtime() < end) {
      if (!RecordingService.busy) return false;
      if (RecordingService.recording && RecordingService.paused == expected) return true;
      Thread.sleep(100);
    }
    return false;
  }

  private void stopped(int seconds) throws Exception {
    long end = SystemClock.elapsedRealtime() + seconds * 1000L;
    while (RecordingService.busy && SystemClock.elapsedRealtime() < end) Thread.sleep(200);
  }

  private void control(String action) {
    c.startService(new Intent(c, RecordingService.class).setAction(action));
  }

  private void start(String preset) throws Exception {
    Intent i = AppSettings.capture(c, preset);
    runOnMainSync(() -> c.startForegroundService(i));
  }

  private void focusedRecording(SharedPreferences p) throws Exception {
    p.edit().putBoolean("verify", false).putBoolean("hide_system", true)
        .putBoolean("repeat", false).putBoolean("dashcam", false)
        .putBoolean("time_on", false).putBoolean("size_on", false)
        .putBoolean("audio", false).putString("camera_api", "camera2")
        .putString("capture_mode", "video").putString("resolution", "640x480").apply();
    Activity settings = launch(SettingsActivity.class);
    activity = settings;
    final int[] savedPosition = {0};
    runOnMainSync(() -> {
      ScrollView view = scroll(settings.getWindow().getDecorView());
      view.scrollTo(0, 2400);
      savedPosition[0] = view.getScrollY();
    });
    ActivityMonitor editorMonitor = addMonitor(ShortcutEditorActivity.class.getName(), null, false);
    click("Make A New Shortcut");
    Activity editor = waitForMonitorWithTimeout(editorMonitor, 45000);
    removeMonitor(editorMonitor);
    result("Focused shortcut editor opens from settings", editor != null);
    if (editor != null) {
      runOnMainSync(() -> editor.finish());
      uiBarrier();
      final int[] returned = {0};
      runOnMainSync(() -> returned[0] = scroll(settings.getWindow().getDecorView()).getScrollY());
      result("Focused settings scroll restores after editor", savedPosition[0] > 0 && Math.abs(savedPosition[0] - returned[0]) <= 2);
    }
    activity = launch(MainActivity.class);
    int before = MediaFiles.index(c).length();
    start("back");
    boolean ready = awaitRecording(30);
    result("Focused Camera2 video starts", ready);
    if (ready) {
      Thread.sleep(2200);
      control(RecordingService.PAUSE);
      result("Focused pause acknowledged", awaitPauseState(true, 15));
      control(RecordingService.PAUSE);
      result("Focused resume acknowledged", awaitPauseState(false, 15));
      Thread.sleep(2200);
      control(RecordingService.STOP);
      stopped(30);
      result("Focused resumed recording stops and saves", !RecordingService.busy && MediaFiles.index(c).length() == before + 1);
      JSONObject item = MediaFiles.index(c).getJSONObject(MediaFiles.index(c).length() - 1);
      android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
      try {
        retriever.setDataSource(c, Uri.parse(item.getString("uri")));
        String duration = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
        result("Focused resumed video has playable duration", duration != null && Long.parseLong(duration) > 500);
        Bitmap frame = retriever.getFrameAtTime();
        result("Focused resumed video frame decodes", frame != null);
        if (frame != null) frame.recycle();
      } finally { retriever.release(); }
    }
    result("Focused recording suite reached completion", true);
  }

  @Override
  public void onStart() {
    Bundle out = new Bundle();
    c = getTargetContext();
    SharedPreferences p = AppSettings.prefs(c);
    String savedMedia = p.getString("media", "[]");
    try {
      if (!p.getBoolean("lite_defaults_checked", false)) {
        result("Lite defaults: 1080p/30fps H264 with audio", p.getString("resolution", "").equals("1920x1080") && p.getInt("fps", 0) == 30 && p.getString("encoder", "").equals("h264") && p.getBoolean("audio", false));
        result("Lite defaults: private files, 300 MB split, unlimited repeat", p.getBoolean("hide_system", false) && p.getBoolean("size_on", false) && p.getInt("clip_mb", 0) == 300 && p.getBoolean("repeat", false) && p.getInt("repeat_count", -1) == 0);
        result("Lite defaults: timer on, completion alert off", p.getBoolean("show_timer", false) && !p.getBoolean("complete_notice", true));
        p.edit().putBoolean("lite_defaults_checked", true).commit();
      }
      android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS);
      java.util.List<String> permissions = java.util.Arrays.asList(pi.requestedPermissions);
      result("No location, vibration or Internet permissions", !permissions.contains("android.permission.VIBRATE") && !permissions.contains("android.permission.ACCESS_COARSE_LOCATION") && !permissions.contains("android.permission.ACCESS_FINE_LOCATION") && !permissions.contains("android.permission.INTERNET"));
      if (requireDenied) {
        result(
            "Notification alerts denied before recording tests",
            !c.getSystemService(android.app.NotificationManager.class).areNotificationsEnabled());
      }
      if (focused) {
        focusedRecording(p);
      } else {
      p.edit()
          .putBoolean("verify", false)
          .putBoolean("hide_system", false)
          .putBoolean("hide_own", false)
                    .putBoolean("repeat", false)
          .putBoolean("dashcam", false)
          .putBoolean("time_on", false)
          .putBoolean("size_on", false)
          .putBoolean("audio", false)
          .putString("camera_api", "camera2")
          .putString("capture_mode", "video")
          .putString("resolution", "640x480")
          .putInt("fps", 30)
          .putString("file_extension", "mp4")
          .apply();
      activity = launch(MainActivity.class);
      result("Main screen launches idle", activity != null && !RecordingService.busy);
      Activity settings = launch(SettingsActivity.class);
      activity = settings;
      String[] rows = {
        "Notifications",
        "Recording complete",
        "Enable Do Not Disturb while recording",
        "Pause and resume",
        "Camera API",
        "Camera",
        "Autofocus mode",
        "Noise reduction algorithm",
        "Video stabilization",
        "Show Timer",
        "File name format",
        "Save videos prefix",
        "File extension",
        "Video orientation",
        "Video resolution",
        "Video aspect ratio fix",
        "Frame rate",
        "Video encoder",
        "Audio source",
        "Audio bitrate",
        "Audio sample rate",
        "No sound",
        "Color effect",
        "Night vision",
        "Dash cam mode",
        "Make A New Shortcut",
        "Dynamic Shortcut Manager",
        "Back camera widget",
        "Front camera widget",
        "Hide video in gallery",
        "Hide video from system",
        "Verify user",
        "Enter Password",
        "Night mode"
      };
      for (String row : rows) {
        final boolean[] found = {false};
        runOnMainSync(() -> found[0] = find(settings.getWindow().getDecorView(), row) != null);
        result("Settings row: " + row, found[0]);
      }
      String[] removed = { "Vibrate when start record video", "Vibrate when stop record video", "Shutter sound", "Flashlight", "Fix wide angle lens not working", "Preview mode", "Custom notification bar", "Store location data (Geotagging)", "Bitrate", "White balance", "Fix repeat recording not working", "Quick Video Recorder", "Video Recorder", "Back Camera Recorder", "Front Camera Recorder", "Flashlight widget" };
      for (String row : removed) {
        final boolean[] absent = {false};
        runOnMainSync(() -> absent[0] = find(settings.getWindow().getDecorView(), row) == null);
        result("Removed settings row: " + row, absent[0]);
      }
      JSONArray savedIcons = IconStore.all(c);
      boolean noLight = true;
      for (int n = 0; n < savedIcons.length(); n++) noLight &= !savedIcons.getJSONObject(n).optString("type").equals("flash");
      result("No flashlight action in icon catalog", noLight);
      for (String group : SettingsHelp.GROUPS) {
        final boolean[] exists = {false};
        runOnMainSync(() -> exists[0] = find(settings.getWindow().getDecorView(), group) != null);
        result("Settings help group: " + group, exists[0]);
      }
      final boolean[] noVolume = {false};
      runOnMainSync(
          () ->
              noVolume[0] = find(settings.getWindow().getDecorView(), "Volume key option") == null);
      result("Volume-key setting removed", noVolume[0]);
      final int[] position = {0};
      runOnMainSync(
          () -> {
            ScrollView v = scroll(settings.getWindow().getDecorView());
            v.scrollTo(0, 2400);
            position[0] = v.getScrollY();
          });
      ActivityMonitor editorMonitor =
          addMonitor(ShortcutEditorActivity.class.getName(), null, false);
      click("Make A New Shortcut");
      Activity editor = waitForMonitorWithTimeout(editorMonitor, 45000);
      removeMonitor(editorMonitor);
      result("Shortcut editor opens from settings", editor != null);
      if (editor != null) {
        runOnMainSync(() -> editor.finish());
        uiBarrier();
        Thread.sleep(250);
        final int[] returned = {0};
        runOnMainSync(() -> returned[0] = scroll(settings.getWindow().getDecorView()).getScrollY());
        result(
            "Settings returns to original scroll position",
            position[0] > 0 && Math.abs(returned[0] - position[0]) <= 2);
      }
      // Model a foreground visit boundary without pretending to test the Samsung Home launcher.
      runOnMainSync(
          () -> {
            AppSettings.leaveForHome();
            callActivityOnPause(settings);
            callActivityOnResume(settings);
          });
      uiBarrier();
      Thread.sleep(250);
      final int[] homeReset = {-1};
      runOnMainSync(() -> homeReset[0] = scroll(settings.getWindow().getDecorView()).getScrollY());
      result("Settings resets at foreground-visit boundary", homeReset[0] == 0);
      result("Built-in icon pack contains ten choices", BuiltInIcons.IDS.length == 10);
      for (String key : BuiltInIcons.IDS) {
        Bitmap art = BuiltInIcons.bitmap(c, key);
        result(
            "Built-in icon decodes: " + key,
            art != null && art.getWidth() == 512 && art.getHeight() == 512);
        if (art != null) art.recycle();
      }
      runOnMainSync(() -> settings.finish());
      activity = launch(MainActivity.class);
      p.edit().putString("media", "[]").commit();
      Bundle privateCfg = new Bundle();
      privateCfg.putBoolean("hide_system", true);
      privateCfg.putString("file_prefix", "check_");
      privateCfg.putString("file_pattern", "yyyyMMdd_HHmmss");
      MediaFiles privateFile = MediaFiles.create(c, "photo", privateCfg);
      Bitmap bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);
      try (FileOutputStream stream = new FileOutputStream(privateFile.file)) {
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream);
      }
      bitmap.recycle();
      Uri privateUri = privateFile.publish();
      result(
          "Hidden photo uses private provider",
          RecordingProvider.owns(privateUri) && RecordingProvider.file(c, privateUri).isFile());
      result(
          "Private provider is not exported",
          !c.getPackageManager()
              .getProviderInfo(new ComponentName(c, RecordingProvider.class), 0)
              .exported);
      try (InputStream in = c.getContentResolver().openInputStream(privateUri)) {
        result("Private recording readable in QVRLite", in != null && in.read() != -1);
      }
      activity = launch(GalleryActivity.class);
      final boolean[] galleryReady = {false};
      runOnMainSync(() -> galleryReady[0] = find(activity.getWindow().getDecorView(), "Select all") != null);
      result("Recordings recycled list renders with selection controls", galleryReady[0]);
      click("Select all");
      final boolean[] selectedAll = {false};
      runOnMainSync(() -> selectedAll[0] = find(activity.getWindow().getDecorView(), "Export (1)") != null
          && find(activity.getWindow().getDecorView(), "Delete (1)") != null);
      result("Select all includes private completed recordings", selectedAll[0]);
      click("Deselect all");
      final boolean[] deselected = {false};
      runOnMainSync(() -> deselected[0] = !find(activity.getWindow().getDecorView(), "Delete (0)").isEnabled());
      result("Empty selection disables bulk deletion", deselected[0]);
      click("Done");
      result("Selection changes preserve original file", RecordingProvider.file(c, privateUri).isFile());
      runOnMainSync(() -> activity.finish());
      activity = launch(MainActivity.class);
      Bundle dash = new Bundle(privateCfg);
      dash.putBoolean("dashcam", true);
      ArrayList<Uri> dashUris = new ArrayList<>();
      for (int n = 0; n < 3; n++) {
        MediaFiles f = MediaFiles.create(c, "photo", dash);
        Bitmap b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        try (FileOutputStream stream = new FileOutputStream(f.file)) {
          b.compress(Bitmap.CompressFormat.JPEG, 90, stream);
        }
        b.recycle();
        dashUris.add(f.publish());
        Thread.sleep(10);
      }
      MediaFiles.pruneDashcam(c, 2);
      result(
          "Dashcam retains newest requested clip count",
          !RecordingProvider.file(c, dashUris.get(0)).exists()
              && RecordingProvider.file(c, dashUris.get(1)).exists()
              && RecordingProvider.file(c, dashUris.get(2)).exists());
      result(
          "Dashcam retention preserves normal recording",
          RecordingProvider.file(c, privateUri).exists());
      for (Uri u : dashUris)
        if (RecordingProvider.file(c, u).exists()) MediaFiles.deleteRecording(c, u);
      MediaFiles.deleteRecording(c, privateUri);
      Security.set(c, "6319");
      result("PIN accepts correct code", Security.matches(c, "6319"));
      result("PIN rejects incorrect code", !Security.matches(c, "1111"));
      result(
          "PIN is stored as a salted hash",
          !p.getString("pin_hash", "").equals("6319") && p.getString("pin_salt", "").length() > 20);
      JSONObject icon = IconStore.get(c, "front");
      result("Front icon selects front camera", icon.optString("type").equals("front"));
      Intent front = AppSettings.capture(c, "front"), back = AppSettings.capture(c, "back");
      result(
          "Front and rear icons select separate cameras",
          !front.getStringExtra("camera").equals(back.getStringExtra("camera")));
      java.util.List<CameraCatalog.Entry> cameraEntries =
          CameraCatalog.list(c, p.getString("camera_api", "camera2"), true);
      CameraCatalog.Entry exactCamera = cameraEntries.isEmpty() ? null : cameraEntries.get(0);
      if (exactCamera != null) {
        JSONObject exactIcon =
            new JSONObject()
                .put("id", "instrumented_lens")
                .put("type", "current")
                .put("name", "Instrumented lens")
                .put("image", "")
                .put("camera", exactCamera.id)
                .put("camera_front", exactCamera.front)
                .put("camera_label", exactCamera.label)
                .put("camera_api", p.getString("camera_api", "camera2"));
        IconStore.save(c, exactIcon);
        Intent exact = AppSettings.capture(c, "instrumented_lens");
        result("Icon retains its exact camera ID", exactCamera.id.equals(exact.getStringExtra("camera")));
        exactIcon
            .put("camera", "missing-camera-for-fallback")
            .put("camera_label", "Unavailable test lens");
        IconStore.save(c, exactIcon);
        Intent sameSide = AppSettings.capture(c, "instrumented_lens");
        CameraCatalog.Entry fallbackCamera =
            CameraCatalog.find(cameraEntries, sameSide.getStringExtra("camera"));
        result(
            "Missing icon lens falls back only on the same side",
            fallbackCamera != null
                && fallbackCamera.front == exactCamera.front
                && sameSide.getStringExtra("camera_selection_note") != null);
      }
      result(
          "Icons share main quality settings",
          front
              .getBundleExtra("settings")
              .getString("resolution")
              .equals(back.getBundleExtra("settings").getString("resolution")));
      p.edit()
          .putString("file_pattern", "yyyy_MM_dd_HH_mm_ss")
          .putString("file_prefix", "")
          .putBoolean("hide_system", true)
          .apply();
      int before = MediaFiles.index(c).length();
      start("back");
      boolean started = awaitRecording(30);
      result("Camera2 video starts", started);
      report.append("START STATUS: ").append(RecordingService.status).append('\n');
      if (started) {
        Thread.sleep(2200);
        control(RecordingService.PAUSE);
        result("Pause works", awaitPauseState(true, 15));
        control(RecordingService.PAUSE);
        result("Resume works", awaitPauseState(false, 15));
        runOnMainSync(
            () ->
                activity.startActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
        Thread.sleep(1400);
        result("Recording continues after Home", RecordingService.recording);
        control(RecordingService.STOP);
        stopped(30);
        result("Stop finalises and releases camera", !RecordingService.busy);
        result("Private video is saved and indexed", MediaFiles.index(c).length() == before + 1);
        JSONObject item = MediaFiles.index(c).getJSONObject(MediaFiles.index(c).length() - 1);
        android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever();
        try {
          retriever.setDataSource(c, Uri.parse(item.getString("uri")));
          String duration = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
          result("Saved video has positive playable duration", duration != null && Long.parseLong(duration) > 500);
          Bitmap frame = retriever.getFrameAtTime();
          result("Saved video provides a thumbnail frame", frame != null);
          if (frame != null) frame.recycle();
          result("Saved video has no GPS metadata", retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_LOCATION) == null);
        } finally { retriever.release(); }

      }
      report.append("CAMERA2 RESULT: ").append(RecordingService.status).append('\n');
      if (requireDenied) {
        activity = launch(MainActivity.class);
        long handoffBefore = RecordingService.startRequestsHandled;
        runOnMainSync(
            () ->
                activity.startActivity(
                    new Intent(c, QuickStartActivity.class)
                        .putExtra("preset", "back")
                        .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)));
        boolean quick = awaitRecording(30);
        result(
            "Transparent shortcut completes service handoff",
            RecordingService.startRequestsHandled > handoffBefore);
        result("Launcher activity starts with notifications denied", quick);
        if (quick) {
          Thread.sleep(2200);
          control(RecordingService.STOP);
          stopped(30);
          result("Launcher capture saves with notifications denied", !RecordingService.busy);
        }
        activity = launch(MainActivity.class);
        android.app.PendingIntent widget =
            android.app.PendingIntent.getForegroundService(
                c,
                9187,
                new Intent(c, RecordingService.class)
                    .setAction(RecordingService.TOGGLE)
                    .putExtra("preset", "back"),
                android.app.PendingIntent.FLAG_IMMUTABLE
                    | android.app.PendingIntent.FLAG_CANCEL_CURRENT);
        widget.send();
        boolean direct = awaitRecording(30);
        result("Widget service intent starts with notifications denied", direct);
        if (direct) {
          Thread.sleep(2200);
          widget.send();
          stopped(30);
          result(
              "Second widget service intent stops/saves with notifications denied",
              !RecordingService.busy);
        }
      }

      activity = launch(MainActivity.class);
      p.edit()
          .putBoolean("repeat", true)
          .putInt("repeat_count", 2)
          .putBoolean("time_on", true)
          .putInt("clip_seconds", 3)
          .apply();
      before = MediaFiles.index(c).length();
      start("back");
      awaitRecording(30);
      stopped(45);
      result(
          "Timed repeat produces exactly two clips",
          !RecordingService.busy && MediaFiles.index(c).length() == before + 2);
      report.append("REPEAT RESULT: ").append(RecordingService.status).append('\n');
      activity = launch(MainActivity.class);
      p.edit()
          .putBoolean("repeat", false)
          .putBoolean("time_on", false)
          .putString("camera_api", "camera1")
          .apply();
      before = MediaFiles.index(c).length();
      start("back");
      boolean oldStarted = awaitRecording(30);
      result("Legacy Camera1 video starts", oldStarted);
      if (oldStarted) {
        Thread.sleep(2200);
        control(RecordingService.STOP);
        stopped(30);
        result("Legacy video saves", MediaFiles.index(c).length() == before + 1);
      }
      report.append("CAMERA1 RESULT: ").append(RecordingService.status).append('\n');
      activity = launch(MainActivity.class);
      p.edit().putString("camera_api", "camera2").putString("capture_mode", "photo").apply();
      before = MediaFiles.index(c).length();
      start("main");
      Thread.sleep(1200);
      stopped(30);
      result("Camera2 photo saves", !RecordingService.busy && MediaFiles.index(c).length() == before + 1);
      activity = launch(MainActivity.class);
      p.edit().putString("capture_mode", "audio").putBoolean("audio", true).apply();
      before = MediaFiles.index(c).length();
      start("main");
      boolean audioStarted = awaitRecording(30);
      result("Audio-only recording starts", audioStarted);
      if (audioStarted) {
        Thread.sleep(2200);
        control(RecordingService.STOP);
        stopped(30);
        result("Audio-only recording saves", !RecordingService.busy && MediaFiles.index(c).length() == before + 1);
      }
      activity = launch(MainActivity.class);
      p.edit().putString("capture_mode", "video").putBoolean("audio", true).putString("camera_api", "camera2").apply();
      before = MediaFiles.index(c).length();
      start("front");
      boolean frontStarted = awaitRecording(30);
      result("Front camera video with microphone starts", frontStarted);
      if (frontStarted) {
        Thread.sleep(2200);
        control(RecordingService.STOP);
        stopped(30);
        result("Front camera video with microphone saves", !RecordingService.busy && MediaFiles.index(c).length() == before + 1);
        JSONObject recorded = MediaFiles.index(c).getJSONObject(MediaFiles.index(c).length() - 1);
        android.media.MediaMetadataRetriever audioCheck = new android.media.MediaMetadataRetriever();
        try {
          audioCheck.setDataSource(c, Uri.parse(recorded.getString("uri")));
          result("Microphone video contains an audio track", "yes".equals(audioCheck.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)));
        } finally { audioCheck.release(); }

      }
      p.edit().putBoolean("verify", true).apply();
      activity = launch(GalleryActivity.class);
      final boolean[] locked = {false};
      runOnMainSync(
          () -> locked[0] = find(activity.getWindow().getDecorView(), "QVRLite locked") != null);
      result("Gallery content is gated by PIN", locked[0]);
      runOnMainSync(() -> activity.finish());
      }
    } catch (Throwable e) {
      report.append("FAIL exception: ").append(e.toString()).append('\n');
    } finally {
      try {
        if (RecordingService.busy) {
          control(RecordingService.STOP);
          stopped(20);
        }
      } catch (Exception ignored) {
      }
      p.edit()
          .putBoolean("verify", false)
          .putBoolean("repeat", false)
          .putBoolean("time_on", false)
          .putBoolean("hide_system", false)
          .putString("camera_api", "camera2")
          .putString("resolution", "1920x1080")
          .putBoolean("audio", true)
          .apply();
    }
    out.putString("stream", report.toString());
    finish(report.indexOf("FAIL") < 0 ? Activity.RESULT_OK : Activity.RESULT_CANCELED, out);
  }
}
