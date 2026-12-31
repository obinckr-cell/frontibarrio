package com.frontibarrio.app;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import org.json.JSONArray;
import org.json.JSONObject;

/** Red de seguridad cada 15 minutos: muestra lo que por algún motivo no llegó por push. */
public class Revisor extends JobService {
  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      try { revisar(getApplicationContext()); } catch (Throwable t) { /* se intenta en la próxima */ }
      jobFinished(p, false);
    }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return true; }

  static synchronized void revisar(Context c) throws Exception {
    JSONObject cfg = Notifs.cfg(c);
    String uid = cfg.optString("uid"), key = cfg.optString("key"), proj = cfg.optString("proj");
    String rt = Notifs.prefs(c).getString("rt", cfg.optString("rt"));
    if (uid.isEmpty() || rt.isEmpty() || MainActivity.VISIBLE) return;
    JSONObject s = new JSONObject(post("https://securetoken.googleapis.com/v1/token?key=" + key,
        "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8"), "application/x-www-form-urlencoded", null));
    String nuevo = s.optString("refresh_token");
    if (!nuevo.isEmpty()) Notifs.prefs(c).edit().putString("rt", nuevo).apply();
    JSONObject valor = new JSONObject().put("stringValue", uid);
    JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
        .put("from", new JSONArray().put(new JSONObject().put("collectionId", "chats")))
        .put("where", new JSONObject().put("fieldFilter", new JSONObject()
            .put("field", new JSONObject().put("fieldPath", "miembros")).put("op", "ARRAY_CONTAINS").put("value", valor)))
        .put("limit", 100));
    JSONArray r = new JSONArray(post("https://firestore.googleapis.com/v1/projects/" + proj + "/databases/(default)/documents:runQuery",
        q.toString(), "application/json", s.optString("id_token")));
    long desde = Notifs.prefs(c).getLong("lastMsg", System.currentTimeMillis()), max = desde;
    for (int i = 0; i < r.length(); i++) {
      JSONObject d = r.getJSONObject(i).optJSONObject("document");
      if (d == null) continue;
      JSONObject f = d.optJSONObject("fields");
      if (f == null) continue;
      long u = num(f, "ultimo");
      if (u <= desde || uid.equals(txt(f, "ultimoPor"))) continue;
      JSONObject leido = f.optJSONObject("leido");
      leido = leido == null ? null : leido.optJSONObject("mapValue");
      leido = leido == null ? null : leido.optJSONObject("fields");
      if (leido != null && num(leido, uid) >= u) continue;
      max = Math.max(max, u);
      String nombre = d.optString("name"), id = nombre.substring(nombre.lastIndexOf('/') + 1);
      boolean soyTienda = uid.equals(txt(f, "dueno"));
      String t = soyTienda ? txt(f, "cliN") : txt(f, "tn");
      if (t.isEmpty()) t = soyTienda ? "Cliente" : "Tienda";
      if (!MainActivity.VISIBLE) Notifs.mostrar(c, t, txt(f, "ultimoTxt"), "chat:" + MainActivity.limpia(id));
    }
    Notifs.subirUltimo(c, max);
  }

  static String txt(JSONObject f, String k) { JSONObject v = f.optJSONObject(k); return v == null ? "" : v.optString("stringValue", ""); }
  static long num(JSONObject f, String k) {
    JSONObject v = f.optJSONObject(k);
    if (v == null) return 0;
    if (v.has("integerValue")) return Long.parseLong(v.optString("integerValue", "0"));
    return (long) v.optDouble("doubleValue", 0);
  }

  static String post(String url, String cuerpo, String tipo, String auth) throws Exception {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    try {
      h.setConnectTimeout(15000); h.setReadTimeout(20000); h.setRequestMethod("POST"); h.setDoOutput(true);
      h.setRequestProperty("Content-Type", tipo);
      if (auth != null) h.setRequestProperty("Authorization", "Bearer " + auth);
      try (OutputStream o = h.getOutputStream()) { o.write(cuerpo.getBytes("UTF-8")); }
      if (h.getResponseCode() >= 400) throw new Exception("HTTP " + h.getResponseCode());
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      try (InputStream e = h.getInputStream()) { byte[] t = new byte[8192]; int n; while ((n = e.read(t)) > 0) b.write(t, 0, n); }
      return b.toString("UTF-8");
    } finally { h.disconnect(); }
  }
}
