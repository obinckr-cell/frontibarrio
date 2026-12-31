package com.frontibarrio.app;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import org.json.JSONObject;

/** Conexiones con Firebase usando la sesión de quien usa la app. */
final class Red {
  static final class Fallo extends Exception {
    final int codigo;
    Fallo(int c) { super("HTTP " + c); codigo = c; }
  }

  /* solo en compilaciones de prueba se puede cambiar el servidor */
  static String base(Context c, String real) {
    if ((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0) return real;
    String s = Notifs.prefs(c).getString("servidorPrueba", "");
    return s.isEmpty() ? real : s;
  }
  static String docs(Context c, String proj) {
    return base(c, "https://firestore.googleapis.com") + "/v1/projects/" + proj + "/databases/(default)/documents";
  }

  static String sesion(Context c, JSONObject cfg) throws Exception {
    String rt = Notifs.prefs(c).getString("rt", cfg.optString("rt"));
    if (rt.isEmpty()) throw new Fallo(401);
    JSONObject s = new JSONObject(pedir("POST", base(c, "https://securetoken.googleapis.com") + "/v1/token?key=" + cfg.optString("key"),
        "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8"), "application/x-www-form-urlencoded", null));
    String nuevo = s.optString("refresh_token");
    if (!nuevo.isEmpty()) Notifs.prefs(c).edit().putString("rt", nuevo).apply();
    return s.getString("id_token");
  }

  static String txt(JSONObject f, String k) { JSONObject v = f.optJSONObject(k); return v == null ? "" : v.optString("stringValue", ""); }
  static long num(JSONObject f, String k) {
    JSONObject v = f.optJSONObject(k);
    if (v == null) return 0;
    if (v.has("integerValue")) return Long.parseLong(v.optString("integerValue", "0"));
    return (long) v.optDouble("doubleValue", 0);
  }

  static String pedir(String metodo, String url, String cuerpo, String tipo, String auth) throws Exception {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    try {
      h.setConnectTimeout(15000); h.setReadTimeout(20000); h.setRequestMethod(metodo);
      /* el programa de avisos contesta con una redirección: con eso basta */
      h.setInstanceFollowRedirects(false);
      if (auth != null) h.setRequestProperty("Authorization", "Bearer " + auth);
      if (cuerpo != null) {
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", tipo);
        try (OutputStream o = h.getOutputStream()) { o.write(cuerpo.getBytes("UTF-8")); }
      }
      if (h.getResponseCode() >= 400) throw new Fallo(h.getResponseCode());
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      try (InputStream e = h.getInputStream()) { byte[] t = new byte[8192]; int n; while ((n = e.read(t)) > 0) b.write(t, 0, n); }
      return b.toString("UTF-8");
    } finally { h.disconnect(); }
  }
}
