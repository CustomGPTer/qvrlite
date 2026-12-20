// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

/** Settings position belongs to one foreground visit, never to persistent preferences. */
public final class SettingsScrollState {
  private long session;
  private int position;

  public SettingsScrollState(long token) {
    session = token;
  }

  public int restore(long token) {
    if (session != token) {
      session = token;
      position = 0;
    }
    return position;
  }

  public void remember(long token, int y) {
    if (session != token) {
      session = token;
      position = 0;
      return;
    }
    position = Math.max(0, y);
  }

  public long token() {
    return session;
  }
}
