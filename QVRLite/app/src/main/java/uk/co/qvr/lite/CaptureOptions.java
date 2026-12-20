// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.media.MediaRecorder;
import java.util.*;

/** Small, explicit translations shared by both camera implementations. */
public final class CaptureOptions {
  public static int audioSource(String s) {
    if (s.equals("mic")) return MediaRecorder.AudioSource.MIC;
    if (s.equals("default")) return MediaRecorder.AudioSource.DEFAULT;
    if (s.equals("recognition")) return MediaRecorder.AudioSource.VOICE_RECOGNITION;
    if (s.equals("communication")) return MediaRecorder.AudioSource.VOICE_COMMUNICATION;
    if (s.equals("unprocessed")) return MediaRecorder.AudioSource.UNPROCESSED;
    return MediaRecorder.AudioSource.CAMCORDER;
  }

  public static int encoder(String s) {
    return s.equals("hevc")
        ? MediaRecorder.VideoEncoder.HEVC
        : s.equals("mpeg4")
            ? MediaRecorder.VideoEncoder.MPEG_4_SP
            : s.equals("h263") ? MediaRecorder.VideoEncoder.H263 : MediaRecorder.VideoEncoder.H264;
  }

  public static String mime(String s) {
    return s.equals("hevc")
        ? "video/hevc"
        : s.equals("mpeg4") ? "video/mp4v-es" : s.equals("h263") ? "video/3gpp" : "video/avc";
  }

  public static int effect(String s) {
    String[] names = {
      "none",
      "mono",
      "negative",
      "solarize",
      "sepia",
      "posterize",
      "whiteboard",
      "blackboard",
      "aqua"
    };
    for (int n = 0; n < names.length; n++) if (names[n].equals(s)) return n;
    return 0;
  }

  public static int noise(String s) {
    return s.equals("off")
        ? 0
        : s.equals("fast")
            ? 1
            : s.equals("high") ? 2 : s.equals("minimal") ? 3 : s.equals("zsl") ? 4 : -1;
  }

  public static int rotation(String orientation, int display) {
    return orientation.equals("portrait")
        ? 0
        : orientation.equals("landscape")
            ? 90
            : orientation.equals("reverse_portrait")
                ? 180
                : orientation.equals("reverse_landscape") ? 270 : display;
  }

  public static boolean contains(int[] values, int n) {
    if (values != null) for (int v : values) if (v == n) return true;
    return false;
  }
}
