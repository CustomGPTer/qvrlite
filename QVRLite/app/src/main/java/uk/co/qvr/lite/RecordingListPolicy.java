// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import java.io.*;
import java.util.*;

/** Pure helpers shared by the recordings UI and export worker. */
public final class RecordingListPolicy {
  private RecordingListPolicy() {}

  public static String duration(long milliseconds) {
    if (milliseconds < 0) return Str.t(R.string.duration_unavailable);
    long seconds = milliseconds / 1000;
    return seconds >= 3600
        ? String.format(Locale.UK, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        : String.format(Locale.UK, "%d:%02d", seconds / 60, seconds % 60);
  }

  public static String uniqueName(String requested, Set<String> existing) {
    String safe = requested.replace('/', '_').replace('\\', '_');
    int dot = safe.lastIndexOf('.');
    String stem = dot > 0 ? safe.substring(0, dot) : safe;
    String extension = dot > 0 ? safe.substring(dot) : "";
    String candidate = safe;
    int suffix = 1;
    while (containsName(existing, candidate)) candidate = stem + " (" + suffix++ + ")" + extension;
    existing.add(candidate);
    return candidate;
  }

  private static boolean containsName(Set<String> names, String candidate) {
    for (String name : names) if (candidate.equalsIgnoreCase(name)) return true;
    return false;
  }

  public static long copy(InputStream in, OutputStream out) throws IOException {
    if (in == null || out == null) throw new IOException(Str.t(R.string.unable_to_open_the_recording_or));
    byte[] buffer = new byte[65536];
    long total = 0;
    int n;
    while ((n = in.read(buffer)) != -1) {
      out.write(buffer, 0, n);
      total += n;
    }
    out.flush();
    return total;
  }
}
