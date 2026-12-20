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
    System.out.println("PASS " + checks + " capture policy assertions");
  }
}
