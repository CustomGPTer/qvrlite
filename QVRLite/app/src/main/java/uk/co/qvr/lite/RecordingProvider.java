// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Read-only private recordings. External apps need an explicit, per-file URI grant. */
public final class RecordingProvider extends ContentProvider {
  public static final String AUTHORITY = "uk.co.qvr.lite.recordings";

  @Override
  public boolean onCreate() {
    return true;
  }

  public static File root(Context c) {
    return new File(c.getFilesDir(), "recordings");
  }

  public static Uri uri(Context c, File f) throws IOException {
    String base = root(c).getCanonicalPath() + File.separator, path = f.getCanonicalPath();
    if (!path.startsWith(base)) throw new IOException(Str.t(R.string.file_is_outside_private_recording_storage));
    Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("private");
    for (String part : path.substring(base.length()).split("/")) b.appendPath(part);
    return b.build();
  }

  public static boolean owns(Uri u) {
    return AUTHORITY.equals(u.getAuthority());
  }

  public static File file(Context c, Uri u) throws IOException {
    if (!owns(u) || u.getPathSegments().size() < 2 || !u.getPathSegments().get(0).equals("private"))
      throw new FileNotFoundException(Str.t(R.string.unknown_recording));
    File f = root(c);
    for (int n = 1; n < u.getPathSegments().size(); n++)
      f = new File(f, u.getPathSegments().get(n));
    if (!f.getCanonicalPath().startsWith(root(c).getCanonicalPath() + File.separator))
      throw new FileNotFoundException(Str.t(R.string.invalid_path));
    return f;
  }

  @Override
  public String getType(Uri u) {
    org.json.JSONArray items = MediaFiles.index(getContext());
    for (int n = 0; n < items.length(); n++) {
      org.json.JSONObject o = items.optJSONObject(n);
      if (o != null && u.toString().equals(o.optString("uri")))
        return o.optString("mime", "video/mp4");
    }
    return "video/mp4";
  }

  @Override
  public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
    if (!"r".equals(mode)) throw new FileNotFoundException(Str.t(R.string.private_recordings_are_read_only));
    try {
      return ParcelFileDescriptor.open(file(getContext(), u), ParcelFileDescriptor.MODE_READ_ONLY);
    } catch (IOException e) {
      throw new FileNotFoundException(e.getMessage());
    }
  }

  @Override
  public Cursor query(Uri u, String[] columns, String selection, String[] args, String order) {
    String[] names =
        columns == null
            ? new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
            : columns;
    MatrixCursor out = new MatrixCursor(names);
    try {
      File f = file(getContext(), u);
      Object[] values = new Object[names.length];
      for (int n = 0; n < names.length; n++)
        values[n] =
            names[n].equals(OpenableColumns.DISPLAY_NAME)
                ? f.getName()
                : names[n].equals(OpenableColumns.SIZE) ? f.length() : null;
      out.addRow(values);
    } catch (Exception ignored) {
    }
    return out;
  }

  @Override
  public Uri insert(Uri u, ContentValues v) {
    throw new UnsupportedOperationException();
  }

  @Override
  public int update(Uri u, ContentValues v, String s, String[] a) {
    throw new UnsupportedOperationException();
  }

  @Override
  public int delete(Uri u, String s, String[] a) {
    throw new UnsupportedOperationException();
  }
}
