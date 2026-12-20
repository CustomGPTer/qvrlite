// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.lite;

import java.io.File;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Host-test stand-in for Str: reads the same res/values/strings.xml the app uses. */
public final class Str {
  private static Map<Integer, String> text;

  private Str() {}

  public static String t(int id) {
    String value = load().get(id);
    if (value == null) throw new AssertionError("Missing string resource " + id);
    return value;
  }

  public static String f(int id, Object... args) {
    return String.format(t(id), args);
  }

  private static synchronized Map<Integer, String> load() {
    if (text != null) return text;
    try {
      Map<String, Integer> ids = new HashMap<>();
      for (Field field : R.string.class.getFields()) ids.put(field.getName(), field.getInt(null));
      File file = new File(System.getProperty("qvr.strings", "app/src/main/res/values/strings.xml"));
      NodeList nodes =
          DocumentBuilderFactory.newInstance()
              .newDocumentBuilder()
              .parse(file)
              .getDocumentElement()
              .getElementsByTagName("string");
      Map<Integer, String> map = new HashMap<>();
      for (int n = 0; n < nodes.getLength(); n++) {
        Element e = (Element) nodes.item(n);
        Integer id = ids.get(e.getAttribute("name"));
        if (id != null) map.put(id, unescape(e.getTextContent()));
      }
      text = map;
      return map;
    } catch (Exception e) {
      throw new AssertionError("Cannot read strings.xml: " + e);
    }
  }

  private static String unescape(String raw) {
    boolean quoted = raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"");
    String s = quoted ? raw.substring(1, raw.length() - 1) : raw;
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        char n = s.charAt(++i);
        out.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
      } else out.append(c);
    }
    return out.toString();
  }
}
