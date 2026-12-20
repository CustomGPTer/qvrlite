// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

/** Size controls are relative to the new 72dp normal icon; home-screen space is still respected. */
public final class WidgetSizing {
  public static int scale(int value) {
    return Math.max(75, Math.min(135, value));
  }

  public static int iconDp(int percent, int width, int height, int labelHeight) {
    int requested = Math.round(72 * scale(percent) / 100f);
    if (width > 0) requested = Math.min(requested, width);
    if (height > 0)
      requested = Math.min(requested, Math.max(1, height - Math.max(18, labelHeight) - 3));
    return Math.max(1, requested);
  }

  public static int legacyBucket(int size) {
    return size < 64 ? 56 : size < 80 ? 72 : 88;
  }
}
