// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

public final class CapturePolicyTest {
  private static int checks = 0;

  private static void same(int actual, int expected) {
    checks++;
    if (actual != expected) throw new AssertionError(actual + " != " + expected);
  }

  private static void same(long actual, long expected) {
    checks++;
    if (actual != expected) throw new AssertionError(actual + " != " + expected);
  }

  public static void main(String[] args) {
    same(CapturePolicy.orientation(90, 0, false), 90);
    same(CapturePolicy.orientation(90, 90, false), 0);
    same(CapturePolicy.orientation(90, 270, false), 180);
    same(CapturePolicy.orientation(270, 90, true), 0);
    for (int sensor : new int[] {0, 90, 180, 270})
      for (int rot : new int[] {0, 90, 180, 270})
        for (boolean front : new boolean[] {false, true}) {
          int n = CapturePolicy.orientation(sensor, rot, front);
          checks++;
          if (n < 0 || n >= 360 || n % 90 != 0) throw new AssertionError("Bad rotation");
        }
    same(
        CapturePolicy.chooseSize(new int[][] {{1920, 1080}, {1280, 720}, {640, 480}}, 1280, 720),
        1);
    same(CapturePolicy.chooseSize(new int[][] {{1281, 721}, {1280, 720}}, 1281, 721), 1);
    same(CapturePolicy.chooseSize(new int[][] {{1440, 1080}, {1280, 720}}, 1920, 1080), 1);
    same(CapturePolicy.chooseFps(new int[][] {{15, 30}, {30, 30}, {30, 60}}, 30), 1);
    same(CapturePolicy.chooseFps(new int[][] {{15, 30}, {30, 60}, {60, 60}}, 60), 2);
    same(CapturePolicy.chooseFps(new int[][] {{15, 30}, {30, 60}}, 25), 0);
    same(CapturePolicy.bounded(Integer.MAX_VALUE, 0, 86400), 86400);
    same(CapturePolicy.bounded(-3, 0, 40), 0);
    // The actual recorder uses negotiated size selection, including the aspect-ratio switch.
    same(
        CapturePolicy.negotiateSize(
            new int[][] {{3840, 2160}, {1920, 1080}, {1280, 720}}, 1920, 1080, false, false),
        1);
    same(
        CapturePolicy.negotiateSize(
            new int[][] {{1440, 1080}, {1280, 720}}, 1920, 1080, true, false),
        1);
    same(
        CapturePolicy.negotiateSize(
            new int[][] {{640, 480}, {1280, 720}, {3840, 2160}}, 1920, 1080, false, true),
        2);
    same(
        CapturePolicy.negotiateSize(
            new int[][] {{1921, 1081}, {1920, 1080}}, 1921, 1081, false, false),
        1);
    same(CapturePolicy.negotiateSize(new int[][] {{640, 480}}, 1920, 1080, false, false), 0);
    checks++;
    try {
      CapturePolicy.negotiateSize(new int[][] {{1, 1}}, 1920, 1080, false, false);
      throw new AssertionError("Invalid negotiated size accepted");
    } catch (IllegalArgumentException expected) {
    }
    checks++;
    try {
      CapturePolicy.chooseSize(new int[][] {{1, 1}}, 1, 1);
      throw new AssertionError("Invalid size accepted");
    } catch (IllegalArgumentException expected) {
    }
    // Clips end at the user's limit; the recorder's own limit always comes later.
    same(CapturePolicy.clipLimit(300), 300L * 1024 * 1024);
    same(CapturePolicy.clipLimit(20000), 20000L * 1024 * 1024);
    same(CapturePolicy.clipLimit(0), 3_800_000_000L);
    same(CapturePolicy.clipTarget(300L * 1024 * 1024, 8_000_000, false), 300L * 1024 * 1024 - 2_000_000);
    same(CapturePolicy.clipTarget(300L * 1024 * 1024, 8_000_000, true), 300L * 1024 * 1024 * 95 / 100);
    same(CapturePolicy.clipTarget(1024 * 1024, 80_000_000, true), 512 * 1024);
    for (int mb : new int[] {0, 1, 3, 300, 3623, 20000})
      for (long rate : new long[] {0, 128_000, 8_000_000, 80_128_000})
        for (boolean early : new boolean[] {false, true}) {
          long limit = CapturePolicy.clipLimit(mb), target = CapturePolicy.clipTarget(limit, rate, early);
          checks++;
          if (target <= 0 || target > limit || CapturePolicy.recorderLimit(limit, rate) < limit + rate)
            throw new AssertionError("Bad clip size limit");
        }
    checks++;
    if (CapturePolicy.recorderLimit(CapturePolicy.clipLimit(0), 80_128_000) >= 0xffffffffL)
      throw new AssertionError("Default limit does not fit a 4 GB file");
    same(CapturePolicy.clipTimeLeft(0, 5_000_000, 0), Long.MAX_VALUE);
    same(CapturePolicy.clipTimeLeft(10, 0, 0), 10_000L);
    same(CapturePolicy.clipTimeLeft(10, 9_999, 0), 1L);
    same(CapturePolicy.clipTimeLeft(10, 12_000, 5_000), 3_000L);
    same(CapturePolicy.clipTimeLeft(10, 60_000, 0), 0L);
    same(CapturePolicy.clipTimeLeft(86400, 86_399_000, 0), 1_000L);
    System.out.println("PASS " + checks + " capture policy assertions");
  }
}
