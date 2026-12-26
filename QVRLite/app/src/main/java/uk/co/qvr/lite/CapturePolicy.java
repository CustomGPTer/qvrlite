// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

/** Pure configuration policy shared by UI and capture; no Android dependencies. */
public final class CapturePolicy {
  private CapturePolicy() {}

  public static int bounded(int n, int min, int max) {
    return Math.max(min, Math.min(max, n));
  }

  /** Size limit used when none is set, so a recording always fits a 4 GB file. */
  public static final long DEFAULT_CLIP_BYTES = 3_800_000_000L;

  /** The clip size, in bytes, that the user asked for. */
  public static long clipLimit(int megabytes) {
    return megabytes <= 0 ? DEFAULT_CLIP_BYTES : megabytes * 1024L * 1024L;
  }

  /**
   * File length at which the service ends a clip. The encoder still writes about two seconds of data
   * after that, so the finished file lands close to the limit instead of past it.
   */
  public static long clipTarget(long limit, long bitsPerSecond, boolean early) {
    long target = limit - bitsPerSecond / 4;
    if (early) target = Math.min(target, limit * 95 / 100);
    return Math.max(target, limit / 2);
  }

  /** The recorder's own limit. It only guards against a service that could not end the clip itself. */
  public static long recorderLimit(long limit, long bitsPerSecond) {
    return limit + Math.max(100_000_000L, bitsPerSecond * 2);
  }

  /** Recorded time left in a clip, not counting pauses. Long.MAX_VALUE when there is no time limit. */
  public static long clipTimeLeft(int seconds, long sinceStart, long paused) {
    return seconds <= 0 ? Long.MAX_VALUE : Math.max(0, seconds * 1000L - (sinceStart - paused));
  }

  public static int orientation(int sensor, int displayDegrees, boolean front) {
    return (sensor + (front ? displayDegrees : -displayDegrees) + 360) % 360;
  }

  public static int chooseSize(int[][] sizes, int preferredWidth, int preferredHeight) {
    if (sizes == null || sizes.length == 0)
      throw new IllegalArgumentException(Str.t(R.string.camera_has_no_recording_sizes));
    int chosen = -1;
    long best = Long.MAX_VALUE;
    for (int i = 0; i < sizes.length; i++) {
      int w = sizes[i][0], h = sizes[i][1];
      if (w < 2 || h < 2 || w % 2 != 0 || h % 2 != 0) continue;
      long score =
          Math.abs((long) w * h - (long) preferredWidth * preferredHeight)
              + Math.round(
                  Math.abs((double) w / h - (double) preferredWidth / preferredHeight)
                      * 20_000_000);
      if (score < best) {
        best = score;
        chosen = i;
      }
    }
    if (chosen < 0) throw new IllegalArgumentException(Str.t(R.string.no_even_sized_camera_output));
    return chosen;
  }

  public static int chooseFps(int[][] ranges, int desired) {
    if (ranges == null || ranges.length == 0) return desired;
    int pick = 0;
    long best = Long.MAX_VALUE;
    for (int i = 0; i < ranges.length; i++) {
      int lo = ranges[i][0], hi = ranges[i][1];
      long score =
          (desired < lo ? lo - desired : desired > hi ? desired - hi : 0) * 10000L
              + Math.abs(hi - desired) * 100L
              + (hi - lo);
      if (score < best) {
        best = score;
        pick = i;
      }
    }
    return pick;
  }

  public static int negotiateSize(int[][] sizes, int w, int h, boolean aspect, boolean highest) {
    if (sizes == null || sizes.length == 0 || w < 1 || h < 1)
      throw new IllegalArgumentException(Str.t(R.string.no_valid_requested_camera_size));
    int best = -1;
    double score = Double.MAX_VALUE;
    for (int n = 0; n < sizes.length; n++) {
      int a = sizes[n][0], b = sizes[n][1];
      if (a < 2 || b < 2 || a % 2 != 0 || b % 2 != 0) continue;
      if (highest) {
        if (best < 0 || (long) a * b > (long) sizes[best][0] * sizes[best][1]) best = n;
        continue;
      }
      double next = Math.abs(Math.log(((double) a * b) / ((double) w * h)));
      if (aspect) next += 20 * Math.abs((double) a / b - (double) w / h);
      if (next < score) {
        score = next;
        best = n;
      }
    }
    if (best < 0) throw new IllegalArgumentException(Str.t(R.string.no_even_sized_camera_output));
    return best;
  }
}
