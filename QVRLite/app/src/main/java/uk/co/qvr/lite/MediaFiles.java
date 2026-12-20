// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.content.*;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/**
 * Stage -> validate -> copy into a pending MediaStore item -> publish -> remove stage. Incomplete
 * files remain in staging after a crash. Never infer success from file existence.
 */
public final class MediaFiles {
  public static final long RESERVE = 128L * 1024 * 1024;
  public final File file, journal;
  public final String name, mime;
  private final Context context;
  private JSONObject metadata;

  private MediaFiles(Context c, File f, File j, JSONObject m) throws JSONException {
    context = c.getApplicationContext();
    file = f;
    journal = j;
    metadata = m;
    name = m.getString("name");
    mime = m.getString("mime");
  }

  public static File directory(Context c) throws IOException {
    File root = c.getExternalFilesDir("staging");
    if (root == null) root = new File(c.getFilesDir(), "staging");
    if (!root.isDirectory() && !root.mkdirs())
      throw new IOException(Str.t(R.string.cannot_create_recording_staging_folder));
    return root;
  }

  public static MediaFiles create(Context c, String mode) throws Exception {
    return create(c, mode, new Bundle());
  }

  public static MediaFiles create(Context c, String mode, Bundle settings) throws Exception {
    File root = directory(c);
    if (new StatFs(root.getAbsolutePath()).getAvailableBytes() < RESERVE * 2)
      throw new IOException(Str.t(R.string.at_least_256_mb_free_storage));
    String extension =
        mode.equals("photo")
            ? "jpg"
            : mode.equals("audio") ? "m4a" : settings.getString("file_extension", "mp4");
    if (!extension.matches("[A-Za-z0-9]{1,10}")) extension = "mp4";
    String mime =
        mode.equals("photo") ? "image/jpeg" : mode.equals("audio") ? "audio/mp4" : "video/mp4";
    String pattern = settings.getString("file_pattern", "yyyy_MM_dd_HH_mm_ss"), date;
    try {
      date = new SimpleDateFormat(pattern, Locale.UK).format(new Date());
    } catch (Exception e) {
      date = new SimpleDateFormat("yyyy_MM_dd_HH_mm_ss", Locale.UK).format(new Date());
    }
    String prefix = settings.getString("file_prefix", "");
    String stem =
        (prefix + date).replace('/', '_').replace('\\', '_').replaceAll("\\p{Cntrl}", "_");
    if (stem.isEmpty()) stem = "QVRLite";
    if (stem.length() > 150) stem = stem.substring(0, 150);
    String name = stem + "." + extension;
    // A short random suffix protects rapid repeats and recordings exported to the same folder.
    if (new File(root, name + ".part").exists() || existsInIndex(c, name))
      name = stem + "_" + UUID.randomUUID().toString().substring(0, 6) + "." + extension;
    File file = new File(root, name + ".part"), journal = new File(root, name + ".json");
    JSONObject m =
        new JSONObject()
            .put("name", name)
            .put("mime", mime)
            .put("tree", settings.getString("tree", ""))
            .put("private", settings.getBoolean("hide_system", false))
            .put("dashcam", settings.getBoolean("dashcam", false))
            .put("created", System.currentTimeMillis());
    MediaFiles result = new MediaFiles(c, file, journal, m);
    result.writeJournal();
    return result;
  }

  private static boolean existsInIndex(Context c, String name) {
    JSONArray a = index(c);
    for (int n = 0; n < a.length(); n++)
      if (name.equals(a.optJSONObject(n).optString("name"))) return true;
    return false;
  }

  public void discardUnstarted() {
    file.delete();
    journal.delete();
  }

  private void writeJournal() throws IOException {
    android.util.AtomicFile atom = new android.util.AtomicFile(journal);
    FileOutputStream out = atom.startWrite();
    try {
      out.write(metadata.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
      atom.finishWrite(out);
    } catch (IOException e) {
      atom.failWrite(out);
      throw e;
    }
  }

  public boolean valid() {
    if (!file.isFile() || file.length() < 128) return false;
    if (mime.equals("image/jpeg")) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(file.getAbsolutePath(), o);
      return o.outWidth > 0 && o.outHeight > 0;
    }
    MediaMetadataRetriever r = new MediaMetadataRetriever();
    try {
      r.setDataSource(file.getAbsolutePath());
      String duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
      if (duration == null || Long.parseLong(duration) <= 0) return false;
      String key =
          r.extractMetadata(
              mime.startsWith("video/")
                  ? MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO
                  : MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO);
      return "yes".equals(key);
    } catch (Exception e) {
      return false;
    } finally {
      try {
        r.release();
      } catch (Exception ignored) {
      }
    }
  }

  public Uri publish() throws Exception {
    if (!metadata.has("published") && !valid())
      throw new IOException(
          Str.t(R.string.recording_is_incomplete_the_original_staging));
    ContentResolver cr = context.getContentResolver();
    Uri uri = null;
    boolean complete = false;
    // A journaled, already-published URI can be reconciled without copying again.
    String old = metadata.optString("published", "");
    if (!old.isEmpty()) {
      uri = Uri.parse(old);
      addToIndex(context, uri, name, mime, metadata);
      removeStage();
      return uri;
    }
    if (metadata.optBoolean("private", false)) {
      File folder = RecordingProvider.root(context);
      if (metadata.optBoolean("dashcam", false)) folder = new File(folder, "Dashcam");
      if (!folder.isDirectory() && !folder.mkdirs())
        throw new IOException(Str.t(R.string.cannot_create_private_recording_folder));
      File target = new File(folder, name);
      if (!metadata.has("private_target")) {
        if (target.exists())
          throw new IOException(
              Str.t(R.string.private_destination_already_exists_original_reta));
        metadata.put("private_target", target.getAbsolutePath());
        writeJournal();
      }
      if (file.exists()) {
        try (InputStream in = new FileInputStream(file);
            FileOutputStream out = new FileOutputStream(target)) {
          byte[] bytes = new byte[65536];
          int n;
          while ((n = in.read(bytes)) != -1) out.write(bytes, 0, n);
          out.getFD().sync();
        }
      }
      Uri result = RecordingProvider.uri(context, target);
      metadata.put("published", result.toString());
      writeJournal();
      addToIndex(context, result, name, mime, metadata);
      removeStage();
      return result;
    }
    boolean saf = !metadata.optString("tree", "").isEmpty();
    try {
      if (saf) {
        Uri tree = Uri.parse(metadata.getString("tree"));
        Uri parent =
            DocumentsContract.buildDocumentUriUsingTree(
                tree, DocumentsContract.getTreeDocumentId(tree));
        if (metadata.optBoolean("dashcam", false)) parent = dashcamFolder(cr, parent);
        uri = DocumentsContract.createDocument(cr, parent, mime, name);
      } else {
        Uri collection =
            mime.startsWith("image/")
                ? MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                : mime.startsWith("audio/")
                    ? MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    : MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        v.put(
            MediaStore.MediaColumns.RELATIVE_PATH,
            (mime.startsWith("audio/") ? "Music/QVRLite" : "DCIM/QVRLite")
                + (metadata.optBoolean("dashcam", false) ? "/Dashcam" : ""));
        uri = cr.insert(collection, v);
      }
      if (uri == null) throw new IOException(Str.t(R.string.the_destination_did_not_create_a));
      metadata.put("pending", uri.toString());
      writeJournal();
      try (InputStream in = new FileInputStream(file);
          ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "w")) {
        if (pfd == null) throw new IOException(Str.t(R.string.cannot_open_destination));
        try (FileOutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(pfd)) {
          byte[] buffer = new byte[65536];
          int n;
          while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
          out.flush();
          try {
            out.getFD().sync();
          } catch (SyncFailedException ignored) {
          }
        }
      }
      if (!saf) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.IS_PENDING, 0);
        if (cr.update(uri, v, null, null) < 1)
          throw new IOException(Str.t(R.string.the_video_could_not_be_published));
      }
      complete = true;
      metadata.put("published", uri.toString());
      metadata.remove("pending");
      writeJournal();
      addToIndex(context, uri, name, mime, metadata);
      removeStage();
      return uri;
    } finally {
      if (!complete && uri != null)
        try {
          if (saf) DocumentsContract.deleteDocument(cr, uri);
          else cr.delete(uri, null, null);
          metadata.remove("pending");
          writeJournal();
        } catch (Exception ignored) {
        }
    }
  }

  private static Uri dashcamFolder(ContentResolver cr, Uri parent) throws Exception {
    Uri children =
        DocumentsContract.buildChildDocumentsUriUsingTree(
            parent, DocumentsContract.getDocumentId(parent));
    try (android.database.Cursor cursor =
        cr.query(
            children,
            new String[] {
              DocumentsContract.Document.COLUMN_DOCUMENT_ID,
              DocumentsContract.Document.COLUMN_DISPLAY_NAME,
              DocumentsContract.Document.COLUMN_MIME_TYPE
            },
            null,
            null,
            null)) {
      while (cursor != null && cursor.moveToNext())
        if ("Dashcam".equals(cursor.getString(1))
            && DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2)))
          return DocumentsContract.buildDocumentUriUsingTree(parent, cursor.getString(0));
    }
    Uri dir =
        DocumentsContract.createDocument(
            cr, parent, DocumentsContract.Document.MIME_TYPE_DIR, "Dashcam");
    if (dir == null) throw new IOException(Str.t(R.string.cannot_create_dashcam_folder));
    return dir;
  }

  public static void deleteRecording(Context c, Uri uri) throws Exception {
    // Already deleted elsewhere (for example in the phone's Gallery): just drop it from the list.
    if (!exists(c, uri)) {
      forget(c, uri.toString());
      return;
    }
    boolean deleted;
    try {
      deleted =
          RecordingProvider.owns(uri)
              ? RecordingProvider.file(c, uri).delete()
              : DocumentsContract.isDocumentUri(c, uri)
                  ? DocumentsContract.deleteDocument(c.getContentResolver(), uri)
                  : c.getContentResolver().delete(uri, null, null) > 0;
    } catch (FileNotFoundException e) {
      deleted = false;
    }
    if (!deleted && exists(c, uri))
      throw new IOException(Str.t(R.string.the_destination_refused_deletion));
    forget(c, uri.toString());
  }

  /**
   * False only when the recording is definitely gone. Anything uncertain (for example a folder
   * permission that was withdrawn) counts as present, so nothing is dropped by mistake.
   */
  public static boolean exists(Context c, Uri uri) {
    try {
      if (RecordingProvider.owns(uri)) return RecordingProvider.file(c, uri).isFile();
      try (ParcelFileDescriptor pfd = c.getContentResolver().openFileDescriptor(uri, "r")) {
        return pfd != null;
      }
    } catch (FileNotFoundException e) {
      return false;
    } catch (Exception e) {
      return true;
    }
  }

  /** Quietly drops list entries whose files were deleted outside QVRLite. Returns how many. */
  public static synchronized int pruneMissing(Context c) {
    try {
      JSONArray src = index(c), dst = new JSONArray();
      int removed = 0;
      for (int i = 0; i < src.length(); i++) {
        JSONObject o = src.optJSONObject(i);
        if (o != null && o.has("uri") && !exists(c, Uri.parse(o.optString("uri")))) removed++;
        else dst.put(o);
      }
      if (removed > 0
          && !c.getSharedPreferences("qvr", 0).edit().putString("media", dst.toString()).commit())
        return 0;
      return removed;
    } catch (Exception e) {
      return 0;
    }
  }

  public static void pruneDashcam(Context c, int keep) throws Exception {
    pruneMissing(c);
    ArrayList<JSONObject> clips = new ArrayList<>();
    JSONArray items = index(c);
    for (int n = 0; n < items.length(); n++) {
      JSONObject o = items.getJSONObject(n);
      if (o.optBoolean("dashcam", false)) clips.add(o);
    }
    clips.sort((a, b) -> Long.compare(a.optLong("created"), b.optLong("created")));
    while (clips.size() > Math.max(1, keep)) {
      JSONObject o = clips.remove(0);
      deleteRecording(c, Uri.parse(o.getString("uri")));
    }
  }

  private void removeStage() {
    file.delete();
    journal.delete();
  }

  public void discardIfEmpty() {
    if (!file.exists() || file.length() == 0) removeStage();
  }

  public static synchronized JSONArray index(Context c) {
    try {
      return new JSONArray(c.getSharedPreferences("qvr", 0).getString("media", "[]"));
    } catch (JSONException e) {
      return new JSONArray();
    }
  }

  private static synchronized void addToIndex(
      Context c, Uri uri, String name, String mime, JSONObject meta)
      throws JSONException, IOException {
    JSONArray data = index(c);
    for (int i = 0; i < data.length(); i++)
      if (data.getJSONObject(i).getString("uri").equals(uri.toString())) return;
    data.put(
        new JSONObject()
            .put("uri", uri.toString())
            .put("name", name)
            .put("mime", mime)
            .put("private", meta.optBoolean("private", false))
            .put("dashcam", meta.optBoolean("dashcam", false))
            .put("created", meta.optLong("created", System.currentTimeMillis())));
    if (!c.getSharedPreferences("qvr", 0).edit().putString("media", data.toString()).commit())
      throw new IOException(Str.t(R.string.media_saved_but_its_library_index));
  }

  public static synchronized void forget(Context c, String uri) throws JSONException {
    JSONArray src = index(c), dst = new JSONArray();
    for (int i = 0; i < src.length(); i++) {
      JSONObject o = src.getJSONObject(i);
      if (!o.getString("uri").equals(uri)) dst.put(o);
    }
    c.getSharedPreferences("qvr", 0).edit().putString("media", dst.toString()).apply();
  }

  public static final java.util.concurrent.atomic.AtomicBoolean fileOperation =
      new java.util.concurrent.atomic.AtomicBoolean(false);
  public static volatile boolean recovering = false;

  public static synchronized String recover(Context c) {
    if (!fileOperation.compareAndSet(false, true))
      return Str.t(R.string.stop_recording_and_wait_for_any);
    recovering = true;
    try {
      return recoverInternal(c);
    } finally {
      recovering = false;
      fileOperation.set(false);
    }
  }

  private static String recoverInternal(Context c) {
    int recovered = 0, retained = 0;
    try {
      File[] files = directory(c).listFiles((d, n) -> n.endsWith(".json"));
      if (files == null) return Str.t(R.string.no_recoverable_recordings_found);
      for (File j : files)
        try {
          String json =
              new String(
                  java.nio.file.Files.readAllBytes(j.toPath()),
                  java.nio.charset.StandardCharsets.UTF_8);
          MediaFiles m =
              new MediaFiles(
                  c,
                  new File(j.getParentFile(), j.getName().replaceFirst("\\.json$", ".part")),
                  j,
                  new JSONObject(json));
          if (m.metadata.has("pending")) {
            Uri uri = Uri.parse(m.metadata.getString("pending"));
            try {
              if (DocumentsContract.isDocumentUri(c, uri))
                DocumentsContract.deleteDocument(c.getContentResolver(), uri);
              else c.getContentResolver().delete(uri, null, null);
            } catch (Exception ignored) {
            }
            m.metadata.remove("pending");
            m.writeJournal();
          }
          if (m.valid() || m.metadata.has("published")) {
            m.publish();
            recovered++;
          } else {
            m.discardIfEmpty();
            if (m.file.exists()) retained++;
          }
        } catch (Exception e) {
          retained++;
        }
    } catch (Exception e) {
      return Str.f(R.string.recovery_error, e.getMessage());
    }
    return Str.f(R.string.recording_s_recovered_incomplete_file_s, recovered, retained);
  }
}
