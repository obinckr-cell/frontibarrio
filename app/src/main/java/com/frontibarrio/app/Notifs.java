package com.frontibarrio.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Build;
import org.json.JSONObject;

final class Notifs {
  static final int JOB = 7101;

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("frontibarrio", Context.MODE_PRIVATE); }
  static NotificationManager nm(Context c) { return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); }

  static JSONObject cfg(Context c) {
    try { return new JSONObject(prefs(c).getString("cfg", "{}")); } catch (Exception e) { return new JSONObject(); }
  }
  static String uid(Context c) { return cfg(c).optString("uid", ""); }

  static void canales(Context c) {
    if (Build.VERSION.SDK_INT < 26) return;
    NotificationChannel m = new NotificationChannel("msg", "Mensajes y pedidos", NotificationManager.IMPORTANCE_HIGH);
    m.setDescription("Cuando te escriben por el chat o cambia un pedido");
    m.enableVibration(true);
    m.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
    nm(c).createNotificationChannel(m);
  }

  /** La página manda la cuenta activa; vacío = cerró sesión o apagó los avisos. */
  static void configurar(Context c, String json) {
    if (json == null || json.length() == 0) {
      prefs(c).edit().remove("cfg").remove("rt").remove("push").remove("lastMsg").apply();
      ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancel(JOB);
      servicio(c, false);
      nm(c).cancelAll();
      return;
    }
    SharedPreferences p = prefs(c);
    SharedPreferences.Editor e = p.edit().putString("cfg", json);
    /* la página trae la llave de sesión más reciente */
    e.remove("rt");
    if (p.getLong("lastMsg", 0) == 0) e.putLong("lastMsg", System.currentTimeMillis());
    e.apply();
    canales(c);
    programar(c);
    servicio(c, !p.getBoolean("push", false));
  }

  /** push activo: ya no hace falta el aviso fijo que mantenía despierta la app. */
  static void push(Context c, boolean si) {
    prefs(c).edit().putBoolean("push", si).apply();
    servicio(c, !si && uid(c).length() > 0);
  }

  static void servicio(Context c, boolean si) {
    try {
      Intent i = new Intent(c, Servicio.class);
      if (!si) { c.stopService(i); return; }
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    } catch (Exception e) { /* android no deja iniciarlo en segundo plano: queda el revisor */ }
  }

  static void programar(Context c) {
    try {
      JobScheduler j = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if (j.getPendingJob(JOB) != null) return;
      j.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Revisor.class))
          .setPeriodic(900000).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    } catch (Exception e) { /* sin revisor */ }
  }

  static void subirUltimo(Context c, long f) {
    if (f > prefs(c).getLong("lastMsg", 0)) prefs(c).edit().putLong("lastMsg", f).apply();
  }

  static int idDe(String ruta) { return ("msg|" + ruta).hashCode(); }

  /** El mismo aviso puede llegar por push y por la página: se muestra una sola vez. */
  static synchronized void mostrar(Context c, String titulo, String texto, String ruta) { mostrar(c, titulo, texto, ruta, false); }

  static synchronized void mostrar(Context c, String titulo, String texto, String ruta, boolean callado) {
    if (titulo == null || titulo.length() == 0) titulo = "Frontibarrio";
    if (texto == null || texto.length() == 0) texto = "Mensaje nuevo";
    SharedPreferences p = prefs(c);
    String clave = ruta + "\n" + texto;
    long ahora = System.currentTimeMillis();
    if (!callado && clave.equals(p.getString("ultClave", "")) && ahora - p.getLong("ultHora", 0) < 20000) return;
    if (!callado) p.edit().putString("ultClave", clave).putLong("ultHora", ahora).commit();
    canales(c);
    int id = idDe(ruta);
    p.edit().remove("resp_" + id).commit();
    Intent i = new Intent(c, MainActivity.class).putExtra("ruta", ruta)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
    PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "msg")
        : new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
    b.setSmallIcon(R.drawable.ic_notif).setContentTitle(titulo).setContentText(texto)
        .setStyle(new Notification.BigTextStyle().bigText(texto)).setAutoCancel(true).setColor(0xFF8DC63F)
        .setCategory(Notification.CATEGORY_MESSAGE).setWhen(ahora).setShowWhen(true).setContentIntent(pi);
    b.setOnlyAlertOnce(callado);
    if (ruta.startsWith("chat:")) {
      Intent r = new Intent(c, Respuesta.class).setAction("responder." + ruta).putExtra("ruta", ruta).putExtra("titulo", titulo)
          .addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
      PendingIntent pr = PendingIntent.getBroadcast(c, id, r, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
      b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_notif), "Responder", pr)
          .addRemoteInput(new RemoteInput.Builder("texto").setLabel("Escribe un mensaje").build()).build());
    }
    try { b.setLargeIcon(BitmapFactory.decodeResource(c.getResources(), R.drawable.logo_notif)); } catch (Throwable t) { /* sin logo */ }
    try { nm(c).notify(id, b.build()); } catch (Exception e) { /* sin permiso */ }
  }

  /** Ya se envió: se quita, salvo que en ese momento haya llegado otro mensaje de ese chat. */
  static synchronized void enviado(Context c, String ruta) {
    String k = "resp_" + idDe(ruta);
    if (!prefs(c).getBoolean(k, false)) return;
    prefs(c).edit().remove(k).commit();
    quitar(c, ruta);
  }

  /** Lo que se ve después de contestar: sin sonido, hasta que el mensaje quede enviado. */
  static synchronized void respondido(Context c, String titulo, String texto, String ruta) {
    prefs(c).edit().putBoolean("resp_" + idDe(ruta), true).commit();
    canales(c);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "msg") : new Notification.Builder(c);
    b.setSmallIcon(R.drawable.ic_notif).setContentTitle(titulo).setContentText("Tú: " + texto).setAutoCancel(true)
        .setOnlyAlertOnce(true).setColor(0xFF8DC63F);
    try { nm(c).notify(idDe(ruta), b.build()); } catch (Exception e) { /* sin permiso */ }
  }

  static void quitar(Context c, String ruta) { nm(c).cancel(idDe(ruta)); }

  static boolean permitido(Context c) { return nm(c).areNotificationsEnabled(); }
}
