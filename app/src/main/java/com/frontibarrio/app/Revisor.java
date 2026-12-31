package com.frontibarrio.app;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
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
    String uid = cfg.optString("uid"), proj = cfg.optString("proj");
    if (uid.isEmpty() || MainActivity.VISIBLE) return;
    String idToken = Red.sesion(c, cfg);
    JSONObject valor = new JSONObject().put("stringValue", uid);
    JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
        .put("from", new JSONArray().put(new JSONObject().put("collectionId", "chats")))
        .put("where", new JSONObject().put("fieldFilter", new JSONObject()
            .put("field", new JSONObject().put("fieldPath", "miembros")).put("op", "ARRAY_CONTAINS").put("value", valor)))
        .put("limit", 100));
    JSONArray r = new JSONArray(Red.pedir("POST", Red.docs(c, proj) + ":runQuery",
        q.toString(), "application/json", idToken));
    long desde = Notifs.prefs(c).getLong("lastMsg", System.currentTimeMillis()), max = desde;
    for (int i = 0; i < r.length(); i++) {
      JSONObject d = r.getJSONObject(i).optJSONObject("document");
      if (d == null) continue;
      JSONObject f = d.optJSONObject("fields");
      if (f == null) continue;
      long u = Red.num(f, "ultimo");
      if (u <= desde || uid.equals(Red.txt(f, "ultimoPor"))) continue;
      JSONObject leido = f.optJSONObject("leido");
      leido = leido == null ? null : leido.optJSONObject("mapValue");
      leido = leido == null ? null : leido.optJSONObject("fields");
      if (leido != null && Red.num(leido, uid) >= u) continue;
      max = Math.max(max, u);
      String nombre = d.optString("name"), id = nombre.substring(nombre.lastIndexOf('/') + 1);
      boolean soyTienda = uid.equals(Red.txt(f, "dueno"));
      String t = soyTienda ? Red.txt(f, "cliN") : Red.txt(f, "tn");
      if (t.isEmpty()) t = soyTienda ? "Cliente" : "Tienda";
      if (!MainActivity.VISIBLE) Notifs.mostrar(c, t, Red.txt(f, "ultimoTxt"), "chat:" + MainActivity.limpia(id));
    }
    Notifs.subirUltimo(c, max);
  }
}
