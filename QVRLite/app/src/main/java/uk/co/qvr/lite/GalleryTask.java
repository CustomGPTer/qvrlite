// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.Fragment;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;
import org.json.*;

/** A retained worker owns application context only; a rotated/locked page never receives old views. */
public final class GalleryTask extends Fragment {
  private boolean running;
  private int completed, total;
  private String verb = "", result;
  private final Handler main = new Handler(Looper.getMainLooper());

  @Override public void onCreate(Bundle state) { super.onCreate(state); setRetainInstance(true); }
  boolean running() { return running; }
  String progress() { return Str.f(R.string.of_keep_qvrlite_open_until_it, verb, completed, total); }
  String takeResult() { String text = result; result = null; return text; }

  private void notifyPage() {
    if (getActivity() instanceof GalleryActivity) ((GalleryActivity) getActivity()).taskChanged();
  }

  void start(String action, JSONArray recordings, Uri destination) {
    if (running || recordings.length() == 0) return;
    final Context context = getActivity().getApplicationContext();
    final String snapshot = recordings.toString();
    running = true;
    completed = 0;
    total = recordings.length();
    verb = action.equals("delete") ? Str.t(R.string.deleting) : Str.t(R.string.exporting);
    result = null;
    notifyPage();
    new Thread(() -> {
      int successes = 0, failures = 0;
      StringBuilder errors = new StringBuilder();
      try {
        JSONArray items = new JSONArray(snapshot);
        Set<String> names = action.equals("export") ? names(context, destination) : new HashSet<>();
        for (int n = 0; n < items.length(); n++) {
          JSONObject item = items.getJSONObject(n);
          String name = item.optString("name", Str.t(R.string.recording_2));
          try {
            Uri source = Uri.parse(item.getString("uri"));
            if (action.equals("delete")) MediaFiles.deleteRecording(context, source);
            else if (action.equals("single")) copyNew(context, source, destination);
            else {
              Uri parent = DocumentsContract.buildDocumentUriUsingTree(destination, DocumentsContract.getTreeDocumentId(destination));
              Uri target = DocumentsContract.createDocument(context.getContentResolver(), parent,
                  item.getString("mime"), RecordingListPolicy.uniqueName(name, names));
              if (target == null) throw new IOException(Str.t(R.string.the_selected_folder_did_not_create));
              if (target.equals(source)) throw new IOException(Str.t(R.string.destination_returned_the_original_file_export));
              copyNew(context, source, target);
            }
            successes++;
          } catch (Exception e) {
            failures++;
            if (failures <= 8) errors.append("\n").append(name).append(": ").append(e.getMessage());
          }
          final int done = n + 1;
          main.post(() -> { completed = done; notifyPage(); });
        }
      } catch (Exception e) {
        failures = total - successes;
        errors.append("\n").append(e.getMessage());
      }
      String summary = Str.f(R.string.of, successes, total, (action.equals("delete") ? Str.t(R.string.recordings_deleted) : Str.t(R.string.recordings_exported_originals_remain_in_qvrlite)));
      if (failures > 0) summary += Str.f(R.string.failed_failed_originals_were_retained, failures, errors);
      final String message = summary;
      main.post(() -> { running = false; result = message; notifyPage(); });
    }, "QVRLite-RecordingBatch").start();
  }

  private static Set<String> names(Context c, Uri tree) throws Exception {
    Set<String> names = new HashSet<>();
    Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
    try (Cursor cursor = c.getContentResolver().query(children,
        new String[] {DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
      if (cursor == null) throw new IOException(Str.t(R.string.cannot_read_the_selected_folder));
      while (cursor.moveToNext()) names.add(cursor.getString(0));
    }
    return names;
  }

  private static void copyNew(Context c, Uri source, Uri target) throws Exception {
    if (target.equals(source)) throw new IOException(Str.t(R.string.choose_a_different_destination_from_the));
    try {
      try (InputStream in = c.getContentResolver().openInputStream(source);
          OutputStream out = c.getContentResolver().openOutputStream(target, "w")) {
        RecordingListPolicy.copy(in, out);
      }
    } catch (Exception failure) {
      try {
        if (!DocumentsContract.deleteDocument(c.getContentResolver(), target))
          throw new IOException(Str.t(R.string.destination_refused_cleanup));
      } catch (Exception cleanup) {
        throw new IOException(Str.f(R.string.a_partial_export_may_remain_in, failure.getMessage()), failure);
      }
      throw failure;
    }
  }
}
