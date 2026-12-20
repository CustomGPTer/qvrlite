// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import org.xmlpull.v1.XmlPullParser;

public final class ShortcutEditorActivity extends ProtectedActivity {
  private JSONObject item;
  private String id;
  private boolean pendingNew = false;

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    id = b == null ? getIntent().getStringExtra("preset") : b.getString("id");
    if (id == null) id = "back";
    if (id.equals("new")) {
      id = "custom_" + UUID.randomUUID().toString().substring(0, 10);
      try {
        item =
            new JSONObject()
                .put("id", id)
                .put("type", "back")
                .put("name", Str.t(R.string.my_recorder))
                .put("image", "");
        pendingNew = true;
      } catch (Exception ignored) {
      }
    } else item = IconStore.get(this, id);
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("id", id);
  }

  private void save() {
    try {
      IconStore.save(this, item);
      android.content.pm.ShortcutManager m =
          getSystemService(android.content.pm.ShortcutManager.class);
      m.updateShortcuts(Collections.singletonList(IconStore.info(this, item)));
    } catch (Exception e) {
      toast(Str.f(R.string.could_not_save_icon, e.getMessage()));
    }
  }

  @Override
  protected void render() {
    if (pendingNew) {
      try {
        IconStore.save(this, item);
        pendingNew = false;
      } catch (Exception e) {
        toast(Str.f(R.string.could_not_save_new_icon, e.getMessage()));
      }
    }
    if (item == null) item = IconStore.get(this, id);
    page(item.optString("name", Str.t(R.string.recorder_icon)), true);
    ImageView image = new ImageView(this);
    image.setImageBitmap(IconStore.bitmap(this, item));
    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(88), dp(88));
    ip.gravity = Gravity.CENTER_HORIZONTAL;
    ip.setMargins(0, dp(26), 0, dp(20));
    body.addView(image, ip);
    EditText name = new EditText(this);
    name.setText(item.optString("name"));
    name.setSingleLine();
    name.setTextSize(20);
    name.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, dp(60));
    np.setMargins(dp(25), 0, dp(25), dp(20));
    body.addView(name, np);
    name.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          public void afterTextChanged(android.text.Editable text) {
            String value = text.toString().trim();
            if (!value.isEmpty() && value.length() <= 60)
              try {
                item.put("name", value);
                save();
              } catch (Exception ignored) {
              }
          }
        });
    row(
        "camera",
        Str.t(R.string.recording_action),
        actionName(item.optString("type", "back")),
        () ->
            new AlertDialog.Builder(this)
                .setTitle(Str.t(R.string.icon_action))
                .setItems(
                    new String[] {
                      Str.t(R.string.back_camera_recording),
                      Str.t(R.string.front_camera_recording),
                      Str.t(R.string.recording_with_selected_camera),
                      Str.t(R.string.open_qvrlite)
                    },
                    (d, n) -> {
                      try {
                        item.put(
                            "type", new String[] {"back", "front", "current", "open"}[n]);
                        item.remove("camera");
                        item.remove("camera_front");
                        item.remove("camera_label");
                        item.remove("camera_api");
                        save();
                        render();
                      } catch (Exception ignored) {
                      }
                    })
                .show());
    String action = item.optString("type", "back");
    if (!action.equals("open"))
      row("aperture", Str.t(R.string.camera_lens), cameraChoiceSummary(), this::chooseCameraForIcon);
    row(
        "zoom",
        Str.t(R.string.home_screen_icon_size_2),
        Str.f(R.string.adjust_to_match_your_other_app, WidgetSizing.scale(item.optInt("widget_scale", 100))),
        this::chooseWidgetSize);
    row(
        "folder",
        Str.t(R.string.select_icon_from_gallery),
        Str.t(R.string.use_a_picture_from_your_phone),
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                80));
    row(
        "aperture",
        Str.t(R.string.select_icon_from_icon_pack),
        Str.t(R.string.t_10_built_in_icons_or_a),
        this::packs);
    row(
        "repeat",
        Str.t(R.string.use_icon_default),
        Str.t(R.string.restore_the_standard_recorder_icon),
        () -> {
          try {
            item.put("image", "");
            item.remove("builtin");
            save();
            render();
          } catch (Exception ignored) {
          }
        });
    row(
        "pin",
        Str.t(R.string.make_a_new_shortcut_2),
        Str.t(R.string.add_an_icon_sized_widget_tap),
        () -> {
          if (!nameValid(name)) return;
          if (!hasPermissions()) {
            startActivityForResult(
                new Intent(this, RecordingSetupActivity.class).putExtra("setup_only", true), 81);
            return;
          }
          pinWidget();
        });
    row(
        "pin",
        Str.t(R.string.add_launcher_shortcut),
        Str.t(R.string.record_through_a_transparent_launcher_entry_2),
        () -> {
          if (!nameValid(name)) return;
          ShortcutManager m = getSystemService(ShortcutManager.class);
          if (!m.isRequestPinShortcutSupported()) {
            show(
                Str.t(R.string.launcher_unsupported),
                Str.t(R.string.add_a_qvrlite_widget_from_your));
            return;
          }
          save();
          expectExternalPrompt();
          m.requestPinShortcut(IconStore.info(this, item), null);
        });
    note(
        Str.t(R.string.camera_choice_belongs_to_this_icon_2));
  }

  private boolean nameValid(EditText name) {
    String value = name.getText().toString().trim();
    if (value.isEmpty() || value.length() > 60) {
      name.setError(Str.t(R.string.use_1_60_characters));
      return false;
    }
    save();
    return true;
  }

  private String actionName(String t) {
    return t.equals("back")
        ? Str.t(R.string.rear_camera_lens)
        : t.equals("front")
            ? Str.t(R.string.front_camera_lens)
            : t.equals("open")
                ? Str.t(R.string.open_recorder_app)
                : Str.t(R.string.any_selected_camera_lens);
  }

  private String cameraChoiceSummary() {
    String selected = item.optString("camera", "");
    String action = item.optString("type", "back");
    if (selected.isEmpty())
      return action.equals("front")
          ? Str.t(R.string.automatic_front_camera)
          : action.equals("back") ? Str.t(R.string.automatic_rear_camera) : Str.t(R.string.follow_main_app_camera);
    try {
      String api = AppSettings.prefs(this).getString("camera_api", "camera2");
      CameraCatalog.Entry entry = CameraCatalog.find(CameraCatalog.list(this, api, true), selected);
      if (entry != null) return entry.label;
    } catch (Exception ignored) {
    }
    return Str.f(R.string.unavailable_same_side_fallback, item.optString("camera_label", selected));
  }

  private void chooseCameraForIcon() {
    try {
      String action = item.optString("type", "back");
      String api = AppSettings.prefs(this).getString("camera_api", "camera2");
      List<CameraCatalog.Entry> all = CameraCatalog.list(this, api, true);
      ArrayList<CameraCatalog.Entry> entries = new ArrayList<>();
      for (CameraCatalog.Entry entry : all)
        if (action.equals("current")
            || (action.equals("front") && entry.front)
            || (action.equals("back") && !entry.front)) entries.add(entry);
      String automatic =
          action.equals("front")
              ? Str.t(R.string.automatic_front_camera)
              : action.equals("back") ? Str.t(R.string.automatic_rear_camera) : Str.t(R.string.follow_main_app_camera);
      String[] labels = new String[entries.size() + 1];
      labels[0] = automatic;
      int selected = 0;
      for (int n = 0; n < entries.size(); n++) {
        labels[n + 1] = entries.get(n).label;
        if (entries.get(n).id.equals(item.optString("camera", ""))) selected = n + 1;
      }
      new AlertDialog.Builder(this)
          .setTitle(Str.t(R.string.camera_lens_for_this_icon))
          .setSingleChoiceItems(
              labels,
              selected,
              (d, n) -> {
                try {
                  if (n == 0) {
                    item.remove("camera");
                    item.remove("camera_front");
                    item.remove("camera_label");
                    item.remove("camera_api");
                  } else {
                    CameraCatalog.Entry entry = entries.get(n - 1);
                    item.put("camera", entry.id);
                    item.put("camera_front", entry.front);
                    item.put("camera_label", entry.label);
                    item.put("camera_api", api);
                  }
                  save();
                  d.dismiss();
                  render();
                } catch (Exception e) {
                  toast(Str.f(R.string.could_not_save_camera_choice, e.getMessage()));
                }
              })
          .setNegativeButton(Str.t(R.string.cancel), null)
          .show();
    } catch (Exception e) {
      show(Str.t(R.string.camera_list_unavailable), e.getMessage());
    }
  }

  private boolean hasPermissions() {
    return checkSelfPermission(android.Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        && (!AppSettings.prefs(this).getBoolean("audio", true)
            || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED);
  }

  private void pinWidget() {
    save();
    AppWidgetManager m = AppWidgetManager.getInstance(this);
    if (!m.isRequestPinAppWidgetSupported()) {
      show(
          Str.t(R.string.add_from_widgets),
          Str.t(R.string.your_launcher_does_not_support_adding_2));
      return;
    }
    Intent callback =
        new Intent(this, RecorderWidget.class)
            .setAction("uk.co.qvr.lite.WIDGET_PINNED")
            .setData(Uri.parse("qvr://pin/" + id))
            .putExtra("preset", id);
    // The launcher supplies the new widget ID, so this callback alone must be mutable.
    PendingIntent done =
        PendingIntent.getBroadcast(
            this,
            id.hashCode(),
            callback,
            PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    android.widget.RemoteViews preview =
        new android.widget.RemoteViews(getPackageName(), R.layout.recorder_widget);
    preview.setImageViewBitmap(R.id.widget_icon, IconStore.bitmap(this, item));
    preview.setTextViewText(R.id.widget_label, item.optString("name", "QVRLite"));
    Bundle options = new Bundle();
    options.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview);
    if (Build.VERSION.SDK_INT >= 31) {
      int size = WidgetSizing.iconDp(item.optInt("widget_scale", 100), 0, 0, 18);
      preview.setViewLayoutWidth(R.id.widget_icon, size, android.util.TypedValue.COMPLEX_UNIT_DIP);
      preview.setViewLayoutHeight(R.id.widget_icon, size, android.util.TypedValue.COMPLEX_UNIT_DIP);
    }
    expectExternalPrompt();
    m.requestPinAppWidget(new ComponentName(this, RecorderWidget.class), options, done);
  }

  @Override
  protected void onActivityResult(int request, int code, Intent data) {
    super.onActivityResult(request, code, data);
    if (request == 81 && code == RESULT_OK) {
      pinWidget();
      return;
    }
    if (request == 80 && code == RESULT_OK && data != null && data.getData() != null) {
      Uri uri = data.getData();
      new Thread(
              () -> {
                try {
                  BitmapFactory.Options bounds = new BitmapFactory.Options();
                  bounds.inJustDecodeBounds = true;
                  try (InputStream in = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                  }
                  if (bounds.outWidth <= 0 || bounds.outHeight <= 0)
                    throw new IOException(Str.t(R.string.unsupported_image));
                  int sample = 1;
                  while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 768) sample *= 2;
                  BitmapFactory.Options options = new BitmapFactory.Options();
                  options.inSampleSize = sample;
                  Bitmap b;
                  try (InputStream in = getContentResolver().openInputStream(uri)) {
                    b = BitmapFactory.decodeStream(in, null, options);
                  }
                  if (b == null) throw new IOException(Str.t(R.string.cannot_read_image));
                  IconStore.setImage(this, item, b);
                  b.recycle();
                  runOnUiThread(
                      () -> {
                        save();
                        if (!isFinishing() && mayDisplay()) render();
                      });
                } catch (Exception e) {
                  runOnUiThread(() -> toast(Str.f(R.string.could_not_load_icon, e.getMessage())));
                }
              },
              "QVRLite-Icon")
          .start();
    }
  }

  private void packs() {
    LinkedHashMap<String, ResolveInfo> found = new LinkedHashMap<>();
    for (String action :
        new String[] {
          "org.adw.launcher.THEMES",
          "com.gau.go.launcherex.theme",
          "com.anddoes.launcher.THEME",
          "com.teslacoilsw.launcher.THEME"
        })
      for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(action), 0))
        found.put(r.activityInfo.packageName, r);
    ArrayList<String> ids = new ArrayList<>(found.keySet()), labels = new ArrayList<>();
    if (ids.isEmpty()) {
      builtInPicker();
      return;
    }
    labels.add(Str.t(R.string.qvrlite_built_in_icons_10));
    for (String pkg : ids) labels.add(found.get(pkg).loadLabel(getPackageManager()).toString());
    new AlertDialog.Builder(this)
        .setTitle(Str.t(R.string.select_icon_pack))
        .setItems(
            labels.toArray(new String[0]),
            (d, n) -> {
              if (n == 0) builtInPicker();
              else packIcons(ids.get(n - 1));
            })
        .show();
  }

  private void builtInPicker() {
    ScrollView scroll = new ScrollView(this);
    GridLayout grid = new GridLayout(this);
    int columns = getResources().getConfiguration().screenWidthDp < 340 ? 2 : 3;
    grid.setColumnCount(columns);
    grid.setPadding(dp(10), dp(10), dp(10), dp(10));
    scroll.addView(grid);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(Str.t(R.string.qvrlite_built_in_icons))
            .setView(scroll)
            .setNegativeButton(Str.t(R.string.cancel), null)
            .create();
    for (int n = 0; n < BuiltInIcons.IDS.length; n++) {
      final String choice = BuiltInIcons.IDS[n];
      LinearLayout cell = new LinearLayout(this);
      cell.setOrientation(LinearLayout.VERTICAL);
      cell.setGravity(Gravity.CENTER);
      cell.setPadding(dp(8), dp(10), dp(8), dp(10));
      ImageView art = new ImageView(this);
      art.setImageBitmap(BuiltInIcons.bitmap(this, choice));
      cell.addView(art, new LinearLayout.LayoutParams(dp(72), dp(72)));
      TextView name = label(Str.t(BuiltInIcons.NAMES[n]), 12, ink);
      name.setGravity(Gravity.CENTER);
      name.setPadding(0, dp(6), 0, 0);
      cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
      cell.setContentDescription(Str.f(R.string.recording_icon, Str.t(BuiltInIcons.NAMES[n])));
      GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
      lp.width = dp(96);
      lp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
      grid.addView(cell, lp);
      cell.setOnClickListener(
          v -> {
            try {
              item.put("builtin", choice);
              item.put("image", "");
              save();
              dialog.dismiss();
              render();
            } catch (Exception e) {
              toast(e.getMessage());
            }
          });
    }
    dialog.show();
  }

  private void chooseWidgetSize() {
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(dp(22), dp(12), dp(22), dp(12));
    ImageView preview = new ImageView(this);
    preview.setImageBitmap(IconStore.bitmap(this, item));
    LinearLayout.LayoutParams art = new LinearLayout.LayoutParams(dp(72), dp(72));
    art.gravity = Gravity.CENTER_HORIZONTAL;
    content.addView(preview, art);
    TextView value = label("", 16, ink);
    value.setGravity(Gravity.CENTER);
    value.setPadding(0, dp(12), 0, dp(8));
    content.addView(value);
    SeekBar seek = new SeekBar(this);
    seek.setMin(75);
    seek.setMax(135);
    seek.setProgress(WidgetSizing.scale(item.optInt("widget_scale", 100)));
    content.addView(seek, new LinearLayout.LayoutParams(-1, dp(48)));
    Runnable update =
        () -> {
          int percent = seek.getProgress(), size = WidgetSizing.iconDp(percent, 0, 0, 18);
          value.setText(percent + "%");
          LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) preview.getLayoutParams();
          params.width = dp(size);
          params.height = dp(size);
          preview.setLayoutParams(params);
        };
    seek.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int progress, boolean user) {
            update.run();
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    update.run();
    new AlertDialog.Builder(this)
        .setTitle(Str.t(R.string.home_screen_icon_size))
        .setMessage(
            Str.t(R.string.t_100_is_the_larger_normal_size))
        .setView(content)
        .setNegativeButton(Str.t(R.string.cancel), null)
        .setNeutralButton(
            Str.t(R.string.reset_to_100),
            (d, w) -> {
              try {
                item.put("widget_scale", 100);
                save();
                render();
              } catch (Exception e) {
                toast(e.getMessage());
              }
            })
        .setPositiveButton(
            Str.t(R.string.save),
            (d, w) -> {
              try {
                item.put("widget_scale", seek.getProgress());
                save();
                render();
              } catch (Exception e) {
                toast(e.getMessage());
              }
            })
        .show();
  }

  private void packIcons(String pkg) {
    try {
      Resources res = getPackageManager().getResourcesForApplication(pkg);
      LinkedHashSet<String> names = new LinkedHashSet<>();
      for (String file : new String[] {"drawable", "appfilter"}) {
        int xml = res.getIdentifier(file, "xml", pkg);
        if (xml == 0) continue;
        android.content.res.XmlResourceParser parser = res.getXml(xml);
        while (parser.next() != XmlPullParser.END_DOCUMENT && names.size() < 500)
          if (parser.getEventType() == XmlPullParser.START_TAG) {
            String value = parser.getAttributeValue(null, "drawable");
            if (value != null) names.add(value);
          }
        parser.close();
      }
      if (names.isEmpty())
        throw new IOException(Str.t(R.string.this_icon_pack_does_not_expose));
      android.widget.ScrollView scroll = new android.widget.ScrollView(this);
      GridLayout grid = new GridLayout(this);
      grid.setColumnCount(4);
      scroll.addView(grid);
      AlertDialog dialog =
          new AlertDialog.Builder(this)
              .setTitle(Str.t(R.string.choose_icon))
              .setView(scroll)
              .setNegativeButton(Str.t(R.string.cancel), null)
              .create();
      int count = 0;
      for (String name : names) {
        int resource = res.getIdentifier(name, "drawable", pkg);
        if (resource == 0) continue;
        Drawable drawable;
        try {
          drawable = res.getDrawable(resource, null);
        } catch (Exception e) {
          continue;
        }
        ImageButton icon = new ImageButton(this);
        icon.setImageDrawable(drawable);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        icon.setContentDescription(name);
        grid.addView(icon, new android.view.ViewGroup.LayoutParams(dp(72), dp(72)));
        icon.setOnClickListener(
            v -> {
              try {
                Bitmap bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
                drawable.setBounds(0, 0, 192, 192);
                drawable.draw(new Canvas(bitmap));
                IconStore.setImage(this, item, bitmap);
                bitmap.recycle();
                save();
                dialog.dismiss();
                render();
              } catch (Exception e) {
                toast(e.getMessage());
              }
            });
        if (++count >= 200) break;
      }
      dialog.show();
    } catch (Exception e) {
      show(Str.t(R.string.icon_pack_unavailable), e.getMessage());
    }
  }
}
