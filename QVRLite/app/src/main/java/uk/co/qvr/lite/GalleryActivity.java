// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class GalleryActivity extends ProtectedActivity {
  private final LinkedHashSet<String> selected = new LinkedHashSet<>();
  private final ArrayList<JSONObject> items = new ArrayList<>();
  private final ExecutorService previews = Executors.newFixedThreadPool(2);
  private final HashSet<String> loading = new HashSet<>();
  private final LruCache<String, RecordingPreview> cache = new LruCache<String, RecordingPreview>(12 * 1024 * 1024) {
    @Override protected int sizeOf(String key, RecordingPreview value) {
      return 256 + (value.bitmap == null ? 0 : value.bitmap.getAllocationByteCount());
    }
  };
  private boolean selecting, active, pruning;
  private JSONArray pendingExport = new JSONArray();
  private GalleryTask task;
  private RecordingAdapter adapter;
  private ListView list;
  private TextView status;
  private Button select, all, export, delete;
  private LinearLayout selectionActions;

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    if (state != null) {
      selecting = state.getBoolean("selecting");
      ArrayList<String> saved = state.getStringArrayList("selected");
      if (saved != null) selected.addAll(saved);
      try { pendingExport = new JSONArray(state.getString("pending_export", "[]")); } catch (Exception ignored) {}
    }
    task = (GalleryTask) getFragmentManager().findFragmentByTag("recording_task");
    if (task == null) {
      task = new GalleryTask();
      getFragmentManager().beginTransaction().add(task, "recording_task").commitNow();
    }
  }

  @Override public void onResume() { active = true; super.onResume(); }
  @Override protected void onPause() { active = false; super.onPause(); }
  @Override protected void onDestroy() { previews.shutdownNow(); cache.evictAll(); super.onDestroy(); }

  @Override protected void render() {
    int first = list == null ? 0 : list.getFirstVisiblePosition();
    int offset = list == null || list.getChildCount() == 0 ? 0 : list.getChildAt(0).getTop();
    page(Str.t(R.string.recordings), true);
    if (AppSettings.prefs(this).getBoolean("hide_own", false)) {
      selected.clear(); selecting = false;
      note(Str.t(R.string.your_recordings_are_hidden_inside_qvrlite));
      button(Str.t(R.string.open_settings), () -> startActivity(new Intent(this, SettingsActivity.class)));
      return;
    }
    // Keep the controls visible while the recycled recordings list scrolls independently.
    root.removeViewAt(1);
    ((ViewGroup) body.getParent()).removeView(body);
    root.addView(body, new LinearLayout.LayoutParams(-1, -2));
    body.setPadding(0, dp(8), 0, dp(4));
    note(Str.t(R.string.private_recordings_stay_in_qvrlite_until));
    items.clear();
    HashSet<String> present = new HashSet<>();
    JSONArray index = MediaFiles.index(this);
    for (int n = index.length() - 1; n >= 0; n--) {
      JSONObject item = index.optJSONObject(n);
      if (item != null && item.has("uri") && item.has("name") && item.has("mime")) {
        items.add(item); present.add(item.optString("uri"));
      }
    }
    selected.retainAll(present);
    LinearLayout toolbar = new LinearLayout(this);
    toolbar.setPadding(dp(12), 0, dp(12), 0);
    body.addView(toolbar);
    select = control(toolbar, Str.t(R.string.select), () -> {
      selecting = !selecting;
      if (!selecting) selected.clear();
      updateControls(); adapter.notifyDataSetChanged();
    });
    all = control(toolbar, Str.t(R.string.select_all), () -> {
      selecting = true;
      if (selected.size() == items.size()) selected.clear();
      else for (JSONObject item : items) selected.add(item.optString("uri"));
      updateControls(); adapter.notifyDataSetChanged();
    });
    selectionActions = new LinearLayout(this);
    selectionActions.setPadding(dp(12), 0, dp(12), 0);
    body.addView(selectionActions);
    export = control(selectionActions, Str.t(R.string.export_2), this::exportSelected);
    delete = control(selectionActions, Str.t(R.string.delete), () -> confirmDelete(snapshot()));
    status = label("", 13, secondary);
    status.setPadding(dp(20), dp(6), dp(20), dp(8));
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    body.addView(status);
    list = new ListView(this);
    list.setDividerHeight(0);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, dp(16));
    adapter = new RecordingAdapter();
    list.setAdapter(adapter);
    root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    list.setSelectionFromTop(first, offset);
    updateControls();
    deliverResult();
    if (!items.isEmpty() && !pruning) {
      pruning = true;
      final android.content.Context context = getApplicationContext();
      previews.execute(() -> {
        int removed = MediaFiles.pruneMissing(context);
        runOnUiThread(() -> {
          pruning = false;
          if (removed > 0 && active && !isDestroyed() && mayDisplay() && !task.running()) render();
        });
      });
    }
  }

  private Button control(LinearLayout parent, String title, Runnable action) {
    Button b = new Button(this);
    b.setAllCaps(false); b.setText(title); b.setTextColor(ink); b.setMinHeight(dp(48));
    parent.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    b.setOnClickListener(v -> action.run());
    return b;
  }

  private void updateControls() {
    if (status == null) return;
    boolean busy = task.running();
    select.setText(selecting ? Str.t(R.string.done) : Str.t(R.string.select));
    select.setEnabled(!busy && !items.isEmpty());
    all.setText(!items.isEmpty() && selected.size() == items.size() ? Str.t(R.string.deselect_all) : Str.t(R.string.select_all));
    all.setEnabled(!busy && !items.isEmpty());
    selectionActions.setVisibility(selecting ? View.VISIBLE : View.GONE);
    export.setText(Str.f(R.string.export, selected.size()));
    delete.setText(Str.f(R.string.delete_3, selected.size()));
    export.setEnabled(!busy && !selected.isEmpty());
    delete.setEnabled(!busy && !selected.isEmpty());
    status.setText(busy ? task.progress() : items.isEmpty() ? Str.t(R.string.no_completed_recordings_yet)
        : selecting ? Str.f(R.string.of_selected, selected.size(), items.size())
        : Str.t(R.string.tap_a_recording_for_options_hold));
  }

  private void toggle(JSONObject item) {
    if (task.running()) return;
    String uri = item.optString("uri");
    if (!selected.remove(uri)) selected.add(uri);
    selecting = true; updateControls(); adapter.notifyDataSetChanged();
  }

  private JSONArray snapshot() {
    JSONArray result = new JSONArray();
    for (JSONObject item : items) if (selected.contains(item.optString("uri"))) result.put(item);
    return result;
  }

  private void exportSelected() {
    if (task.running() || selected.isEmpty()) return;
    pendingExport = snapshot();
    try {
      startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION), 91);
    } catch (Exception e) { pendingExport = new JSONArray(); show(Str.t(R.string.cannot_choose_folder), e.getMessage()); }
  }

  private void confirmDelete(JSONArray recordings) {
    if (task.running() || recordings.length() == 0) return;
    new AlertDialog.Builder(this)
        .setTitle(Str.f(R.string.delete_2, recordings.length(), (recordings.length() == 1 ? Str.t(R.string.recording) : Str.t(R.string.recordings_2))))
        .setMessage(Str.t(R.string.this_permanently_deletes_the_selected_originals))
        .setNegativeButton(Str.t(R.string.cancel), null)
        .setPositiveButton(Str.t(R.string.delete), (d, w) -> task.start("delete", recordings, null)).show();
  }

  private void actions(JSONObject item) {
    if (task.running()) return;
    String name = item.optString("name"), mime = item.optString("mime");
    Uri uri = Uri.parse(item.optString("uri"));
    new AlertDialog.Builder(this).setTitle(name)
        .setItems(new String[] {Str.t(R.string.play_open), Str.t(R.string.export_a_copy), Str.t(R.string.share), Str.t(R.string.select), Str.t(R.string.delete)}, (d, n) -> {
          if (n == 4) { confirmDelete(new JSONArray().put(item)); return; }
          if (n == 3) { toggle(item); return; }
          try {
            if (n == 1) {
              pendingExport = new JSONArray().put(item);
              startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime)
                  .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, name), 90);
            } else if (n == 0) {
              Intent open = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
              open.setClipData(ClipData.newRawUri(name, uri)); startActivity(open);
            } else {
              Intent share = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
              share.setClipData(ClipData.newRawUri(name, uri));
              startActivity(Intent.createChooser(share, Str.t(R.string.share_recording)));
            }
          } catch (Exception e) { pendingExport = new JSONArray(); show(Str.t(R.string.cannot_open_recording), e.getMessage()); }
        }).show();
  }

  @Override protected void onActivityResult(int request, int code, Intent data) {
    super.onActivityResult(request, code, data);
    if (request != 90 && request != 91) return;
    JSONArray recordings = pendingExport;
    pendingExport = new JSONArray();
    if (code == RESULT_OK && data != null && data.getData() != null)
      task.start(request == 90 ? "single" : "export", recordings, data.getData());
  }

  @Override protected void onSaveInstanceState(Bundle state) {
    state.putBoolean("selecting", selecting);
    state.putStringArrayList("selected", new ArrayList<>(selected));
    state.putString("pending_export", pendingExport.toString());
    super.onSaveInstanceState(state);
  }

  void taskChanged() {
    if (!active || isDestroyed() || !mayDisplay() || AppSettings.prefs(this).getBoolean("hide_own", false)) return;
    if (!task.running()) render();
    else updateControls();
  }

  private void deliverResult() {
    if (!active || !mayDisplay()) return;
    String result = task.takeResult();
    if (result != null) {
      cache.evictAll();
      show(Str.t(R.string.recordings), result);
    }
  }

  private final class Holder {
    final LinearLayout row, text;
    final CheckBox check;
    final ImageView image;
    final TextView name, details;
    Holder() {
      row = new LinearLayout(GalleryActivity.this);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(12), dp(12), dp(16), dp(12));
      check = new CheckBox(GalleryActivity.this);
      check.setClickable(false); check.setFocusable(false);
      check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      row.addView(check, new LinearLayout.LayoutParams(dp(40), dp(48)));
      image = new ImageView(GalleryActivity.this);
      image.setBackgroundColor(backdrop);
      image.setScaleType(ImageView.ScaleType.CENTER_CROP);
      row.addView(image, new LinearLayout.LayoutParams(dp(96), dp(64)));
      text = new LinearLayout(GalleryActivity.this);
      text.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
      lp.leftMargin = dp(12); row.addView(text, lp);
      name = label("", 14, ink);
      name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
      text.addView(name);
      details = label("", 12, secondary); details.setPadding(0, dp(5), 0, 0); text.addView(details);
      android.util.TypedValue value = new android.util.TypedValue();
      getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
      row.setBackgroundResource(value.resourceId);
      row.setTag(this);
    }
  }

  private final class RecordingAdapter extends BaseAdapter {
    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }
    @Override public View getView(int position, View recycled, ViewGroup parent) {
      Holder holder = recycled == null ? new Holder() : (Holder) recycled.getTag();
      JSONObject item = items.get(position);
      String key = item.optString("uri"), mime = item.optString("mime");
      RecordingPreview preview = cache.get(key);
      holder.check.setVisibility(selecting ? View.VISIBLE : View.GONE);
      holder.check.setChecked(selected.contains(key));
      holder.name.setText(item.optString("name"));
      if (preview != null && preview.bitmap != null) holder.image.setImageBitmap(preview.bitmap);
      else {
        holder.image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        holder.image.setImageDrawable(new Symbol(mime.startsWith("audio/") ? "mic" : "video", secondary));
      }
      if (preview != null && preview.bitmap != null) holder.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
      String summary = (item.optBoolean("private") ? Str.t(R.string.private_text) : Str.t(R.string.shared_folder))
          + (item.optBoolean("dashcam") ? Str.t(R.string.dashcam) : "");
      if (!mime.startsWith("image/")) summary += " · " + (preview == null ? Str.t(R.string.loading_duration) : RecordingListPolicy.duration(preview.durationMs));
      holder.details.setText(summary);
      holder.image.setContentDescription(preview != null && preview.bitmap != null ? Str.t(R.string.recording_thumbnail) : Str.t(R.string.preview_unavailable));
      holder.row.setContentDescription((selecting ? (selected.contains(key) ? Str.t(R.string.selected) : Str.t(R.string.not_selected)) : "")
          + item.optString("name") + ". " + summary);
      holder.row.setOnClickListener(v -> { if (selecting) toggle(item); else actions(item); });
      holder.row.setOnLongClickListener(v -> { toggle(item); return true; });
      if (preview == null && loading.add(key)) {
        final android.content.Context context = getApplicationContext();
        previews.execute(() -> {
          RecordingPreview loaded = RecordingPreview.load(context, Uri.parse(key), mime);
          runOnUiThread(() -> {
            loading.remove(key);
            if (isDestroyed()) return;
            cache.put(key, loaded);
            if (active && mayDisplay() && adapter == this) notifyDataSetChanged();
          });
        });
      }
      return holder.row;
    }
  }
}
