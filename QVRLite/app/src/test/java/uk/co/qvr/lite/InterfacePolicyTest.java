// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

public final class InterfacePolicyTest {
  private static int checks = 0;

  private static void same(int actual, int expected) {
    checks++;
    if (actual != expected) throw new AssertionError(actual + " != " + expected);
  }

  public static void main(String[] args) {
    SettingsScrollState s = new SettingsScrollState(11);
    same(s.restore(11), 0);
    s.remember(11, 1640);
    same(s.restore(11), 1640);
    // A child opens and returns in the same visit, including a lock-page rebuild.
    same(s.restore(11), 1640);
    s.remember(11, 1900);
    same(s.restore(11), 1900);
    // Home is reported before onPause; the outgoing position must not become the new visit's state.
    s.remember(12, 1900);
    same(s.restore(12), 0);
    s.remember(12, 880);
    same(s.restore(12), 880);
    // Home/close and a new process start reset. Old Android instance-state data must not revive it.
    same(s.restore(13), 0);
    same(s.restore(99), 0);
    s.remember(99, -90);
    same(s.restore(99), 0);
    // Saved state is only restored into the same visit, as used for configuration/theme recreation.
    s.remember(99, 2750);
    SettingsScrollState rotated = new SettingsScrollState(99);
    rotated.remember(s.token(), s.restore(99));
    same(rotated.restore(99), 2750);
    same(rotated.restore(100), 0);
    same(WidgetSizing.scale(0), 75);
    same(WidgetSizing.scale(999), 135);
    same(WidgetSizing.iconDp(100, 0, 0, 18), 72);
    same(WidgetSizing.iconDp(75, 0, 0, 18), 54);
    same(WidgetSizing.iconDp(135, 0, 0, 18), 97);
    same(WidgetSizing.iconDp(100, 60, 120, 18), 60);
    same(WidgetSizing.iconDp(100, 90, 80, 18), 59);
    same(WidgetSizing.iconDp(135, 90, 120, 18), 90);
    same(WidgetSizing.iconDp(100, 90, 72, 54), 15);
    same(WidgetSizing.legacyBucket(55), 56);
    same(WidgetSizing.legacyBucket(72), 72);
    same(WidgetSizing.legacyBucket(95), 88);
    for (int scale = 75; scale <= 135; scale += 5)
      for (int width : new int[] {48, 72, 90, 120})
        for (int height : new int[] {72, 88, 112, 140}) {
          int value = WidgetSizing.iconDp(scale, width, height, 18);
          checks++;
          if (value < 1 || value > width || value > height - 21)
            throw new AssertionError("Widget icon exceeds available space");
        }
    System.out.println("PASS " + checks + " settings-visit and widget-size assertions");
  }
}
