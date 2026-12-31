package com.frontibarrio.app;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.os.PersistableBundle;
import org.json.JSONArray;
import org.json.JSONObject;

/** Guarda en el chat la respuesta escrita desde la notificación, igual que lo hace la página. */
public class Enviador extends JobService {
  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      Context c = getApplicationContext();
      PersistableBundle e = p.getExtras();
      boolean otra = false;
      String error = null;
      try { enviar(c, e); Thread.sleep(1200); Notifs.enviado(c, "chat:" + e.getString("cid")); }
      catch (Red.Fallo f) { if (f.codigo >= 500 || f.codigo == 429) otra = true; else error = "No se pudo enviar tu respuesta. Toca para abrir el chat."; }
      catch (Prohibida f) { error = "No se envió: no se permite la palabra «" + f.getMessage() + "»."; }
      catch (java.io.IOException f) { otra = true; }
      catch (Throwable f) { error = "No se pudo enviar tu respuesta. Toca para abrir el chat."; }
      if (error != null) Notifs.mostrar(c, e.getString("titulo"), error, "chat:" + e.getString("cid"), true);
      jobFinished(p, otra);
    }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return true; }

  static final class Prohibida extends Exception { Prohibida(String p) { super(p); } }

  static void enviar(Context c, PersistableBundle e) throws Exception {
    JSONObject cfg = Notifs.cfg(c);
    String uid = cfg.optString("uid"), cid = e.getString("cid"), txt = e.getString("txt");
    long f = e.getLong("f");
    /* si cambió la cuenta, no se envía a nombre de otra persona */
    if (uid.isEmpty() || !uid.equals(e.getString("uid"))) throw new Red.Fallo(401);
    String tk = Red.sesion(c, cfg), docs = Red.docs(c, cfg.optString("proj"));
    try {
      JSONObject r = new JSONObject(Red.pedir("GET", docs + "/config/reglas", null, null, tk)).optJSONObject("fields");
      if (r != null) for (String w : Red.txt(r, "prohibidas").toLowerCase().split("[,\n]"))
        if (!w.trim().isEmpty() && txt.toLowerCase().contains(w.trim())) throw new Prohibida(w.trim());
    } catch (Red.Fallo x) { if (x.codigo != 404) throw x; }
    JSONObject chat = new JSONObject(Red.pedir("GET", docs + "/chats/" + cid, null, null, tk)).getJSONObject("fields");
    boolean tienda = uid.equals(Red.txt(chat, "dueno")) && !uid.equals(Red.txt(chat, "cli"));
    String de = tienda ? "tienda" : "cli", corto = txt.length() > 100 ? txt.substring(0, 100) : txt;
    JSONObject hora = new JSONObject().put("integerValue", String.valueOf(f));
    if (Red.num(chat, "ultimo") <= f) {
      JSONObject campos = new JSONObject()
          .put("ult", mapa(new JSONObject().put("txt", str(txt)).put("de", str(de)).put("f", hora)))
          .put("ultimo", hora).put("ultimoTxt", str(corto)).put("ultimoPor", str(uid)).put(tienda ? "lt" : "lc", hora)
          .put("leido", mapa(new JSONObject().put(uid, hora)));
      JSONArray campo = new JSONArray().put("ult").put("ultimo").put("ultimoTxt").put("ultimoPor").put(tienda ? "lt" : "lc").put("leido.`" + uid + "`");
      escribir(c, cfg, docs, tk, "chats/" + cid, campos, campo, false);
    }
    JSONObject m = new JSONObject().put("de", str(de)).put("txt", str(txt)).put("f", hora).put("t", hora)
        .put("pid", new JSONObject().put("nullValue", JSONObject.NULL)).put("uid", str(uid));
    try { escribir(c, cfg, docs, tk, "chats/" + cid + "/msgs/" + e.getString("id"), m, null, true); }
    catch (Red.Fallo x) { if (x.codigo != 409) throw x; /* ya había quedado guardado */ }
    String push = cfg.optString("push");
    if (!push.isEmpty()) try {
      Red.pedir("POST", Red.base(c, push), new JSONObject().put("a", "aviso").put("id", tk).put("cid", cid).toString(), "text/plain;charset=utf-8", null);
    } catch (Exception x) { /* el mensaje ya está guardado; el otro celular lo verá con el revisor */ }
  }

  static void escribir(Context c, JSONObject cfg, String docs, String tk, String ruta, JSONObject campos, JSONArray mascara, boolean nuevo) throws Exception {
    String nombre = "projects/" + cfg.optString("proj") + "/databases/(default)/documents/" + ruta;
    JSONObject w = new JSONObject().put("update", new JSONObject().put("name", nombre).put("fields", campos));
    if (mascara != null) w.put("updateMask", new JSONObject().put("fieldPaths", mascara));
    w.put("currentDocument", new JSONObject().put("exists", !nuevo));
    Red.pedir("POST", docs + ":commit", new JSONObject().put("writes", new JSONArray().put(w)).toString(), "application/json", tk);
  }
  static JSONObject str(String s) throws Exception { return new JSONObject().put("stringValue", s); }
  static JSONObject mapa(JSONObject f) throws Exception { return new JSONObject().put("mapValue", new JSONObject().put("fields", f)); }
}
