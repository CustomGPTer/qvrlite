// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Shared typography, safe insets and the screenshot's flat settings rows. */
public class UiActivity extends Activity {
  protected LinearLayout root, body;
  protected int ink, secondary, paper, backdrop, accent = 0xff087f70;
  protected boolean night;
  private String appliedTheme;
  private boolean externalPromptExpected = false;

  protected void expectExternalPrompt() {
    externalPromptExpected = true;
  }

  @Override
  public void startActivityForResult(Intent intent, int code, Bundle options) {
    // Explicit subpages/pickers are part of the settings visit, rather than a Home/leave action.
    if (!(Intent.ACTION_MAIN.equals(intent.getAction())
        && intent.hasCategory(Intent.CATEGORY_HOME)))
      intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    super.startActivityForResult(intent, code, options);
  }

  @Override
  protected void onUserLeaveHint() {
    super.onUserLeaveHint();
    if (externalPromptExpected) {
      externalPromptExpected = false;
      return;
    }
    if (!isFinishing() && !isChangingConfigurations()) AppSettings.leaveForHome();
  }

  @Override
  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus) externalPromptExpected = false;
  }

  @Override
  public void onCreate(Bundle b) {
    AppSettings.initialise(this);
    night = AppSettings.dark(this);
    accent = night ? 0xff39b7a0 : 0xff087f70;
    appliedTheme = AppSettings.prefs(this).getString("theme", "system");
    setTheme(night ? R.style.AppThemeDark : R.style.AppTheme);
    super.onCreate(b);
    ink = night ? 0xffedf3f1 : 0xff263438;
    secondary = night ? 0xffa9b7b2 : 0xff75817c;
    paper = night ? 0xff17221f : Color.WHITE;
    backdrop = night ? 0xff101815 : 0xfff0f3f1;
    getWindow().setStatusBarColor(paper);
    getWindow().setNavigationBarColor(paper);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            night
                ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  }

  @Override
  public void onResume() {
    super.onResume();
    if (night != AppSettings.dark(this)
        || !appliedTheme.equals(AppSettings.prefs(this).getString("theme", "system"))) recreate();
  }

  protected int dp(float n) {
    return (int) (n * getResources().getDisplayMetrics().density + .5f);
  }

  protected void page(String title, boolean back) {
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(paper);
    root.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              i.getSystemWindowInsetLeft(),
              i.getSystemWindowInsetTop(),
              i.getSystemWindowInsetRight(),
              i.getSystemWindowInsetBottom());
          return i;
        });
    setContentView(root);
    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(8), 0, dp(16), 0);
    bar.setElevation(dp(3));
    bar.setBackgroundColor(paper);
    root.addView(bar, new LinearLayout.LayoutParams(-1, dp(56)));
    if (back) {
      ImageButton b = new ImageButton(this);
      b.setImageDrawable(new Symbol("back", secondary));
      b.setContentDescription(Str.t(R.string.back));
      b.setBackgroundColor(Color.TRANSPARENT);
      bar.addView(b, new LinearLayout.LayoutParams(dp(48), dp(48)));
      b.setOnClickListener(v -> finish());
    }
    TextView label = label(title, 20, ink);
    label.setTypeface(null, Typeface.BOLD);
    label.setPadding(dp(back ? 8 : 12), 0, 0, 0);
    bar.addView(label, new LinearLayout.LayoutParams(-1, -2));
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(0, dp(10), 0, dp(24));
    scroll.addView(body);
  }

  protected TextView label(String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    return t;
  }

  protected void note(String s) {
    TextView t = label(s, 13, secondary);
    t.setPadding(dp(20), dp(10), dp(20), dp(14));
    body.addView(t);
  }

  protected void section(String s, boolean divider) {
    if (divider) {
      View gap = new View(this);
      gap.setBackgroundColor(backdrop);
      body.addView(gap, new LinearLayout.LayoutParams(-1, dp(10)));
    }
    TextView t = label(s.toUpperCase(java.util.Locale.UK), 12, accent);
    t.setTypeface(null, Typeface.BOLD);
    t.setPadding(dp(18), dp(20), dp(18), dp(10));
    body.addView(t);
  }

  protected LinearLayout row(String icon, String title, String summary, Runnable action) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(dp(16), dp(14), dp(18), dp(14));
    r.setMinimumHeight(dp(76));
    ImageView glyph = new ImageView(this);
    glyph.setImageDrawable(new Symbol(icon, ink));
    r.addView(glyph, new LinearLayout.LayoutParams(dp(26), dp(26)));
    LinearLayout text = new LinearLayout(this);
    text.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
    tp.leftMargin = dp(24);
    tp.rightMargin = dp(12);
    r.addView(text, tp);
    TextView a = label(title, 15, ink);
    text.addView(a);
    if (summary != null && !summary.isEmpty()) {
      TextView b = label(summary, 12, secondary);
      b.setPadding(0, dp(3), 0, 0);
      b.setLineSpacing(dp(1), 1);
      text.addView(b);
    }
    body.addView(r, new LinearLayout.LayoutParams(-1, -2));
    if (action != null) {
      android.util.TypedValue tv = new android.util.TypedValue();
      getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
      r.setBackgroundResource(tv.resourceId);
      r.setOnClickListener(v -> action.run());
    }
    return r;
  }

  protected Button button(String title, Runnable action) {
    Button b = new Button(this);
    b.setText(title);
    b.setAllCaps(false);
    b.setTextColor(ink);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
    lp.setMargins(dp(20), dp(4), dp(20), dp(4));
    body.addView(b, lp);
    b.setOnClickListener(v -> action.run());
    return b;
  }

  protected void show(String title, String message) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(message)
        .setPositiveButton(Str.t(R.string.ok), null)
        .show();
  }

  protected void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  protected boolean editable() {
    if (RecordingService.busy) {
      toast(Str.t(R.string.stop_recording_before_changing_settings));
      return false;
    }
    return true;
  }

  public static final class Symbol extends Drawable {
    private final String name;
    private final Paint p = new Paint(3);
    private final int color;

    public Symbol(String n, int c) {
      name = n;
      color = c;
    }

    public void draw(Canvas real) {
      Canvas c = real;
      c.save();
      android.graphics.Rect b = getBounds();
      c.translate(b.left, b.top);
      c.scale(b.width() / 24f, b.height() / 24f);
      p.setColor(color);
      p.setStrokeWidth(1.8f);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStyle(Paint.Style.STROKE);
      String n = name;
      if (n.equals("back")) {
        line(c, 19, 12, 5, 12);
        line(c, 5, 12, 11, 6);
        line(c, 5, 12, 11, 18);
      } else if (n.equals("camera")
          || n.equals("video")
          || n.equals("front")
          || n.equals("backcam")) {
        c.drawRoundRect(2, 5, 17, 19, 2, 2, p);
        Path q = new Path();
        q.moveTo(17, 10);
        q.lineTo(22, 6);
        q.lineTo(22, 18);
        q.lineTo(17, 14);
        c.drawPath(q, p);
        if (n.equals("front")) {
          c.drawCircle(9, 10, 2, p);
          c.drawArc(5, 12, 13, 18, 180, 180, false, p);
        } else c.drawCircle(9, 12, 3, p);
      } else if (n.equals("bell") || n.equals("notification")) {
        c.drawArc(6, 4, 18, 18, 180, 180, false, p);
        line(c, 6, 11, 5, 17);
        line(c, 18, 11, 19, 17);
        line(c, 4, 17, 20, 17);
        c.drawArc(9, 17, 15, 22, 0, 180, false, p);
      } else if (n.equals("folder")) {
        Path q = new Path();
        q.moveTo(2, 6);
        q.lineTo(9, 6);
        q.lineTo(11, 8);
        q.lineTo(22, 8);
        q.lineTo(22, 20);
        q.lineTo(2, 20);
        q.close();
        c.drawPath(q, p);
      } else if (n.equals("pause")) {
        p.setStyle(Paint.Style.FILL);
        c.drawRect(5, 4, 9, 20, p);
        c.drawRect(15, 4, 19, 20, p);
      } else if (n.equals("timer") || n.equals("clock")) {
        c.drawCircle(12, 13, 8, p);
        line(c, 12, 7, 12, 13);
        line(c, 12, 13, 16, 15);
        if (n.equals("timer")) {
          line(c, 9, 1, 15, 1);
          line(c, 12, 1, 12, 5);
        }
      } else if (n.equals("eye") || n.equals("hidden")) {
        Path q = new Path();
        q.moveTo(1, 12);
        q.quadTo(12, -1, 23, 12);
        q.quadTo(12, 25, 1, 12);
        c.drawPath(q, p);
        c.drawCircle(12, 12, 3, p);
        if (n.equals("hidden")) line(c, 3, 2, 21, 22);
      } else if (n.equals("moon")) {
        Path q = new Path();
        q.moveTo(15, 2);
        q.cubicTo(2, 2, 2, 22, 15, 22);
        q.cubicTo(4, 16, 4, 8, 15, 2);
        c.drawPath(q, p);
      } else if (n.equals("repeat")) {
        line(c, 3, 8, 20, 8);
        line(c, 20, 8, 16, 4);
        line(c, 20, 8, 16, 12);
        line(c, 21, 16, 4, 16);
        line(c, 4, 16, 8, 12);
        line(c, 4, 16, 8, 20);
      } else if (n.equals("mic") || n.equals("mute")) {
        c.drawRoundRect(9, 2, 15, 15, 3, 3, p);
        c.drawArc(5, 7, 19, 19, 0, 180, false, p);
        line(c, 12, 19, 12, 23);
        if (n.equals("mute")) line(c, 2, 2, 22, 22);
      } else if (n.equals("location")) {
        c.drawCircle(12, 9, 3, p);
        Path q = new Path();
        q.moveTo(12, 23);
        q.cubicTo(-5, 5, 8, -4, 17, 3);
        q.cubicTo(25, 10, 12, 23, 12, 23);
        c.drawPath(q, p);
      } else if (n.equals("shield")) {
        Path q = new Path();
        q.moveTo(12, 2);
        q.lineTo(21, 6);
        q.lineTo(19, 16);
        q.lineTo(12, 22);
        q.lineTo(5, 16);
        q.lineTo(3, 6);
        q.close();
        c.drawPath(q, p);
        line(c, 8, 12, 11, 15);
        line(c, 11, 15, 17, 8);
      } else if (n.equals("zoom")) {
        c.drawCircle(10, 10, 7, p);
        line(c, 15, 15, 22, 22);
        line(c, 6, 10, 14, 10);
        line(c, 10, 6, 10, 14);
      } else if (n.equals("dnd")) {
        c.drawCircle(12, 12, 9, p);
        line(c, 7, 12, 17, 12);
      } else if (n.equals("focus")) {
        line(c, 3, 8, 3, 3);
        line(c, 3, 3, 8, 3);
        line(c, 16, 3, 21, 3);
        line(c, 21, 3, 21, 8);
        line(c, 3, 16, 3, 21);
        line(c, 3, 21, 8, 21);
        line(c, 16, 21, 21, 21);
        line(c, 21, 21, 21, 16);
        c.drawCircle(12, 12, 4, p);
      } else if (n.equals("car")) {
        c.drawRoundRect(3, 9, 21, 19, 2, 2, p);
        line(c, 4, 9, 7, 3);
        line(c, 7, 3, 17, 3);
        line(c, 17, 3, 20, 9);
        c.drawCircle(7, 14, 1, p);
        c.drawCircle(17, 14, 1, p);
        line(c, 5, 19, 5, 22);
        line(c, 19, 19, 19, 22);
      } else if (n.equals("password")) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 3; i++) c.drawCircle(5 + 7 * i, 12, 2, p);
      } else if (n.equals("sound")) {
        line(c, 10, 5, 10, 18);
        line(c, 10, 5, 19, 3);
        c.drawCircle(7, 18, 3, p);
        line(c, 19, 3, 19, 15);
        c.drawCircle(16, 15, 3, p);
      } else if (n.equals("file")) {
        Path q = new Path();
        q.moveTo(5, 2);
        q.lineTo(14, 2);
        q.lineTo(20, 8);
        q.lineTo(20, 22);
        q.lineTo(5, 22);
        q.close();
        c.drawPath(q, p);
        line(c, 14, 2, 14, 8);
        line(c, 14, 8, 20, 8);
      } else {
        String glyph =
            n.equals("hd")
                ? "HD"
                : n.equals("bitrate")
                    ? "HQ"
                    : n.equals("wb")
                        ? "AW"
                        : n.equals("encoder")
                            ? "E"
                            : n.equals("text")
                                ? "A"
                                : n.equals("storage")
                                    ? "▤"
                                    : n.equals("exposure")
                                        ? "±"
                                        : n.equals("noise")
                                            ? "⁙"
                                            : n.equals("tool")
                                                ? "⚒"
                                                : n.equals("battery")
                                                    ? "+"
                                                    : n.equals("orientation")
                                                        ? "↻"
                                                        : n.equals("pin")
                                                            ? "↗"
                                                            : n.equals("theme")
                                                                ? "◐"
                                                                : n.equals("aperture")
                                                                    ? "◉"
                                                                    : n.equals("drop") ? "◒" : "⚙";
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(glyph.length() > 1 ? 11 : 22);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(glyph, 12, 18, p);
      }
      c.restore();
    }

    private void line(Canvas c, float x, float y, float a, float b) {
      c.drawLine(x, y, a, b, p);
    }

    public void setAlpha(int a) {
      p.setAlpha(a);
    }

    public void setColorFilter(ColorFilter f) {
      p.setColorFilter(f);
    }

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
