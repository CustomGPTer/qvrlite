// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.*;
import android.view.animation.*;
import android.widget.Toast;

/** TorusApps.com links and the animated opening screen. The app itself never goes online. */
public final class Torus {
  public static final String SLUG = "qvrlite";
  public static final String PAGE = "https://torusapps.com/" + SLUG + "/";
  public static final String HOME = "https://torusapps.com/";
  public static final String PRIVACY = "https://torusapps.com/privacy/";
  public static final String EMAIL = "hello@torusapps.com";
  public static final String COPYRIGHT = "© 2026 Jonathan Jackson";
  public static final String SOURCE = "https://github.com/CustomGPTer/qvrlite";
  public static final String CREDIT = "QVRLite by Jonathan Jackson – torusapps.com. Free software under GPL-3.0.";

  private Torus() {}

  /** Opens a link in the phone's browser; nothing is fetched inside the app. */
  public static void open(Activity a, String url) {
    try {
      Intent i =
          url.startsWith("mailto:")
              ? new Intent(Intent.ACTION_SENDTO, Uri.parse(url))
              : new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
      a.startActivity(i);
    } catch (Exception e) {
      Toast.makeText(a, Str.f(R.string.no_app_on_this_phone_can, url), Toast.LENGTH_LONG).show();
    }
  }

  public static String version(Context c) {
    try {
      return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
    } catch (Exception e) {
      return "";
    }
  }

  /** "2.4.1-beta1" -> "2.4.1 beta 1". */
  public static String friendlyVersion(Context c) {
    return version(c).replace("-beta", " beta ").replace("-", " ").trim();
  }

  /**
   * The 2.5-second animated opening screen: the icon settles with a spring, a ring lights round it,
   * a soft glow grows, the name and line rise in, then everything dissolves into the app beneath.
   * It eats taps while it shows and removes itself when done.
   */
  @android.annotation.SuppressLint("ViewConstructor")
  public static final class Opening extends View {
    private final String name, tagline;
    private final int background, ink, accent, iconBackground;
    private final Drawable icon;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint();
    private final RectF box = new RectF();
    private final float d;
    private final Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL),
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private float iconScale = .92f, ring, glow, title, line, out;
    private ValueAnimator clock;
    private final Matrix glowMatrix = new Matrix(), ringMatrix = new Matrix();
    private Shader glowShader, ringShader;
    private Runnable done;

    private static final class TextPaint extends Paint {
      TextPaint() {
        super(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        setTextAlign(Align.CENTER);
      }
    }

    public Opening(
        Context c,
        String name,
        String tagline,
        int background,
        int ink,
        int accent,
        int iconBackground,
        Drawable icon) {
      super(c);
      this.name = name;
      this.tagline = tagline;
      this.background = background;
      this.ink = ink;
      this.accent = accent;
      this.iconBackground = iconBackground;
      this.icon = icon;
      d = c.getResources().getDisplayMetrics().density;
      setClickable(true);
      setFocusable(true);
      setContentDescription(name);
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private static float part(float t, float start, float length, TimeInterpolator ease) {
      float x = Math.max(0, Math.min(1, (t - start) / length));
      return ease.getInterpolation(x);
    }

    private final TimeInterpolator spring = new OvershootInterpolator(1.6f),
        smooth = new PathInterpolator(.2f, 0f, 0f, 1f),
        standard = new PathInterpolator(.4f, 0f, .2f, 1f),
        linear = new LinearInterpolator();

    /** Sets every part of the animation to how it looks t milliseconds in. */
    void seek(float t) {
      iconScale = .92f + .08f * part(t, 0, 700, spring);
      ring = part(t, 120, 780, standard);
      glow = part(t, 160, 900, smooth);
      title = part(t, 380, 560, smooth);
      line = part(t, 620, 520, smooth);
      out = part(t, 2100, 400, linear);
      setAlpha(1f - out);
      invalidate();
    }

    public void start(Runnable onFinished) {
      done = onFinished;
      seek(0);
      clock = ValueAnimator.ofFloat(0, 2500);
      clock.setDuration(2500);
      clock.setInterpolator(linear);
      clock.addUpdateListener(a -> seek((float) a.getAnimatedValue()));
      clock.addListener(
          new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
              finish();
            }
          });
      clock.start();
    }

    private void finish() {
      ViewParent p = getParent();
      if (p instanceof ViewGroup) ((ViewGroup) p).removeView(this);
      if (done != null) {
        Runnable r = done;
        done = null;
        r.run();
      }
    }

    /** Ends at once (for example when the page is closed mid-animation). */
    public void cancel() {
      if (clock != null) clock.cancel();
      finish();
    }

    public boolean running() {
      return clock != null && clock.isRunning();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
      super.onSizeChanged(w, h, oldW, oldH);
      float cx = w / 2f, cy = h / 2f;
      glowShader =
          new RadialGradient(
              cx, cy, 150 * d, (accent & 0x00ffffff) | (77 << 24), accent & 0x00ffffff, Shader.TileMode.CLAMP);
      ringShader =
          new SweepGradient(
              cx, cy, new int[] {accent & 0x00ffffff, accent, accent}, new float[] {0, .5f, 1});
      ringMatrix.setRotate(-90, cx, cy);
      ringShader.setLocalMatrix(ringMatrix);
    }

    @Override
    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      float cx = w / 2f, cy = h / 2f;
      c.drawColor(background);
      // Soft glow behind the icon.
      float k = .6f + .4f * glow, gr = 150 * d * k;
      int ga = (int) (255 * glow * (1f - out));
      if (ga > 0 && glowShader != null) {
        glowMatrix.setScale(k, k, cx, cy);
        glowShader.setLocalMatrix(glowMatrix);
        paint.setShader(glowShader);
        paint.setAlpha(ga);
        c.drawCircle(cx, cy, gr, paint);
        paint.setShader(null);
        paint.setAlpha(255);
      }
      float s = 1f + .05f * out;
      c.save();
      c.scale(s, s, cx, cy);
      // The ring lights clockwise from the top.
      float rr = 66 * d, sw = 3 * d;
      if (ring > 0 && ringShader != null) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(sw);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setShader(ringShader);
        paint.setAlpha((int) (255 * (1f - .6f * out)));
        box.set(cx - rr + sw, cy - rr + sw, cx + rr - sw, cy + rr - sw);
        c.drawArc(box, -90, 360 * ring, false, paint);
        paint.setShader(null);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
      }
      // The icon tile.
      float half = 52 * d * iconScale;
      box.set(cx - half, cy - half, cx + half, cy + half);
      paint.setColor(iconBackground);
      c.drawRoundRect(box, 30 * d * iconScale, 30 * d * iconScale, paint);
      int ih = (int) (34 * d * iconScale);
      icon.setBounds((int) cx - ih, (int) cy - ih, (int) cx + ih, (int) cy + ih);
      icon.draw(c);
      // Name, line and accent bar below.
      float base = cy + 66 * d + 26 * d;
      text.setColor(ink);
      text.setTextSize(34 * d);
      text.setTypeface(heavy);
      text.setLetterSpacing((.5f + 2.5f * (1f - title)) / 34f);
      text.setAlpha((int) (255 * title));
      c.drawText(name, cx, base + 34 * d + (1f - title) * 18 * d, text);
      text.setLetterSpacing(0);
      text.setTypeface(medium);
      text.setTextSize(15 * d);
      text.setColor(ink);
      text.setAlpha((int) (255 * .66f * line));
      c.drawText(tagline, cx, base + 34 * d + 8 * d + 18 * d + (1f - line) * 12 * d, text);
      float bw = 56 * d * line, by = base + 34 * d + 8 * d + 18 * d + 18 * d;
      paint.setColor(accent);
      box.set(cx - bw / 2, by, cx + bw / 2, by + 3 * d);
      c.drawRoundRect(box, 2 * d, 2 * d, paint);
      c.restore();
    }
  }
}
