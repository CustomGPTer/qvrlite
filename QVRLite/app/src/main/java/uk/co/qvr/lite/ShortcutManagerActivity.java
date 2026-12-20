// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.content.pm.*;
import java.util.*;
import org.json.*;

public final class ShortcutManagerActivity extends ProtectedActivity {
  @Override
  protected void render() {
    page(Str.t(R.string.dynamic_shortcut_manager), true);
    note(
        Str.t(R.string.these_appear_when_you_hold_the_2));
    ShortcutManager m = getSystemService(ShortcutManager.class);
    java.util.HashSet<String> live = new java.util.HashSet<>();
    for (ShortcutInfo s : m.getDynamicShortcuts()) live.add(s.getId());
    JSONArray items = IconStore.all(this);
    for (int n = 0; n < items.length(); n++) {
      JSONObject o = items.optJSONObject(n);
      if (o == null) continue;
      String id = o.optString("id");
      row(
          "pin",
          o.optString("name"),
          live.contains(id) ? Str.t(R.string.shown_in_app_icon_menu) : Str.t(R.string.not_shown_in_app_icon_menu),
          () -> {
            try {
              if (live.contains(id)) m.removeDynamicShortcuts(Collections.singletonList(id));
              else if (!m.addDynamicShortcuts(Collections.singletonList(IconStore.info(this, o))))
                throw new IllegalStateException(Str.t(R.string.launcher_shortcut_limit_or_rate_limit));
              render();
            } catch (Exception e) {
              show(Str.t(R.string.could_not_update_shortcuts), e.getMessage());
            }
          });
    }
    button(
        Str.t(R.string.remove_all_dynamic_shortcuts),
        () -> {
          m.removeAllDynamicShortcuts();
          render();
        });
  }
}
