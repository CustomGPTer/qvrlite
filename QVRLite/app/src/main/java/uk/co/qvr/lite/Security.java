// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.util.Base64;
import android.view.WindowManager;
import android.widget.*;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Security {
  private static byte[] hash(char[] pin, byte[] salt) throws Exception {
    PBEKeySpec spec = new PBEKeySpec(pin, salt, 120000, 256);
    try {
      return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
    } finally {
      spec.clearPassword();
      java.util.Arrays.fill(pin, '\0');
    }
  }

  public static boolean hasPin(Context c) {
    return AppSettings.prefs(c).contains("pin_hash");
  }

  public static boolean matches(Context c, String pin) throws Exception {
    SharedPreferences p = AppSettings.prefs(c);
    return MessageDigest.isEqual(
        Base64.decode(p.getString("pin_hash", ""), Base64.NO_WRAP),
        hash(pin.toCharArray(), Base64.decode(p.getString("pin_salt", ""), Base64.NO_WRAP)));
  }

  public static void set(Context c, String pin) throws Exception {
    byte[] salt = new byte[24];
    new SecureRandom().nextBytes(salt);
    boolean saved =
        AppSettings.prefs(c)
            .edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(
                "pin_hash", Base64.encodeToString(hash(pin.toCharArray(), salt), Base64.NO_WRAP))
            .remove("pin_failures")
            .remove("pin_blocked_until")
            .commit();
    if (!saved) throw new java.io.IOException(Str.t(R.string.pin_could_not_be_saved_to));
  }

  public static AlertDialog unlock(Activity a, Runnable success) {
    EditText input = new EditText(a);
    input.setHint(Str.t(R.string.pin));
    input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    input.setPadding(32, 20, 32, 20);
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle(Str.t(R.string.unlock_qvrlite))
            .setMessage(
                Str.t(R.string.enter_your_pin_to_view_settings))
            .setView(input)
            .setPositiveButton(Str.t(R.string.unlock), null)
            .setNegativeButton(Str.t(R.string.cancel), (x, y) -> a.finish())
            .create();
    d.setOnCancelListener(x -> a.finish());
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      SharedPreferences p = AppSettings.prefs(a);
                      long until = p.getLong("pin_blocked_until", 0);
                      if (System.currentTimeMillis() < until) {
                        input.setError(
                            Str.f(R.string.try_again_in_seconds, ((until - System.currentTimeMillis()) / 1000 + 1)));
                        return;
                      }
                      try {
                        if (matches(a, input.getText().toString())) {
                          p.edit().remove("pin_failures").remove("pin_blocked_until").apply();
                          d.dismiss();
                          if (!a.isFinishing() && !a.isDestroyed()) success.run();
                        } else {
                          int n = p.getInt("pin_failures", 0) + 1;
                          p.edit()
                              .putInt("pin_failures", n)
                              .putLong(
                                  "pin_blocked_until",
                                  System.currentTimeMillis() + (n >= 5 ? 30000 : 1000))
                              .apply();
                          input.setText("");
                          input.setError(Str.t(R.string.incorrect_pin));
                        }
                      } catch (Exception e) {
                        input.setError(Str.t(R.string.unable_to_check_pin));
                      }
                    }));
    d.show();
    d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    return d;
  }

  public static void change(Activity a, Runnable done) {
    LinearLayout fields = new LinearLayout(a);
    fields.setOrientation(LinearLayout.VERTICAL);
    fields.setPadding(36, 12, 36, 12);
    EditText first = new EditText(a), second = new EditText(a);
    for (EditText t : new EditText[] {first, second}) {
      t.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
      fields.addView(t);
    }
    first.setHint(Str.t(R.string.new_pin_4_12_digits));
    second.setHint(Str.t(R.string.repeat_new_pin));
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle(Str.t(R.string.set_pin))
            .setMessage(
                Str.t(R.string.there_is_no_default_pin_keep))
            .setView(fields)
            .setNegativeButton(Str.t(R.string.cancel), null)
            .setPositiveButton(Str.t(R.string.save), null)
            .create();
    d.setOnShowListener(
        x ->
            d.getButton(-1)
                .setOnClickListener(
                    v -> {
                      String pin = first.getText().toString();
                      if (!pin.matches("[0-9]{4,12}")) {
                        first.setError(Str.t(R.string.use_4_12_digits));
                        return;
                      }
                      if (!pin.equals(second.getText().toString())) {
                        second.setError(Str.t(R.string.pins_do_not_match));
                        return;
                      }
                      try {
                        set(a, pin);
                        d.dismiss();
                        done.run();
                      } catch (Exception e) {
                        first.setError(Str.t(R.string.unable_to_save_pin));
                      }
                    }));
    d.show();
    d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  }
}
