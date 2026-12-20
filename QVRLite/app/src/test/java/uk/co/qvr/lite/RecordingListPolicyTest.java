// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import java.io.*;
import java.util.*;

public final class RecordingListPolicyTest {
  private static int checks;
  private static void check(boolean value) { checks++; if (!value) throw new AssertionError("Check " + checks); }
  public static void main(String[] args) throws Exception {
    check(RecordingListPolicy.duration(-1).equals("Duration unavailable"));
    check(RecordingListPolicy.duration(0).equals("0:00"));
    check(RecordingListPolicy.duration(999).equals("0:00"));
    check(RecordingListPolicy.duration(61000).equals("1:01"));
    check(RecordingListPolicy.duration(3599999).equals("59:59"));
    check(RecordingListPolicy.duration(3600000).equals("1:00:00"));
    check(RecordingListPolicy.duration(3661000).equals("1:01:01"));
    check(RecordingListPolicy.duration(90061000).equals("25:01:01"));
    Set<String> names = new HashSet<>(Arrays.asList("clip.mp4", "clip (1).mp4", "photo.JPG", "plain"));
    check(RecordingListPolicy.uniqueName("clip.mp4", names).equals("clip (2).mp4"));
    check(RecordingListPolicy.uniqueName("clip.mp4", names).equals("clip (3).mp4"));
    check(RecordingListPolicy.uniqueName("PHOTO.jpg", names).equals("PHOTO (1).jpg"));
    check(RecordingListPolicy.uniqueName("plain", names).equals("plain (1)"));
    check(RecordingListPolicy.uniqueName("safe/name.mp4", names).equals("safe_name.mp4"));
    check(RecordingListPolicy.uniqueName("other\\name.mp4", names).equals("other_name.mp4"));
    byte[] original = new byte[200003]; new Random(177).nextBytes(original);
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    check(RecordingListPolicy.copy(new ByteArrayInputStream(original), output) == original.length);
    check(Arrays.equals(original, output.toByteArray()));
    try { RecordingListPolicy.copy(null, output); throw new AssertionError("Missing source accepted"); }
    catch (IOException expected) { check(true); }
    try { RecordingListPolicy.copy(new ByteArrayInputStream(original), new OutputStream() {
      int bytes;
      public void write(int value) throws IOException { if (++bytes == 70000) throw new IOException("Disk full"); }
    }); throw new AssertionError("Write failure hidden"); } catch (IOException expected) { check(expected.getMessage().equals("Disk full")); }
    try { RecordingListPolicy.copy(new InputStream() {
      public int read() throws IOException { throw new IOException("Source unavailable"); }
    }, output); throw new AssertionError("Read failure hidden"); } catch (IOException expected) { check(expected.getMessage().equals("Source unavailable")); }
    try { RecordingListPolicy.copy(new ByteArrayInputStream(original), new ByteArrayOutputStream() {
      public void flush() throws IOException { throw new IOException("Flush failed"); }
    }); throw new AssertionError("Flush failure hidden"); } catch (IOException expected) { check(expected.getMessage().equals("Flush failed")); }
    Set<String> titles = new HashSet<>();
    check(SettingsHelp.GROUPS.length == SettingsHelp.ENTRIES.length);
    int entries = 0;
    for (int group = 0; group < SettingsHelp.GROUPS.length; group++) check(!Str.t(SettingsHelp.GROUPS[group]).isEmpty());
    for (int[][] group : SettingsHelp.ENTRIES) {
      check(group.length > 0);
      for (int[] entry : group) { check(entry.length == 2 && Str.t(entry[1]).length() > 60); check(titles.add(Str.t(entry[0]))); entries++; }
    }
    check(entries == 55);
    System.out.println("PASS " + checks + " recordings/export/help assertions");
  }
}
