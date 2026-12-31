package com.frontibarrio.app;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/** Recibe los avisos push. Google despierta la app aunque esté cerrada. */
public class Push extends FirebaseMessagingService {
  @Override public void onNewToken(String token) {
    Notifs.prefs(this).edit().putString("token", token).apply();
  }

  @Override public void onMessageReceived(RemoteMessage m) {
    Map<String, String> d = m.getData();
    String uid = Notifs.uid(this), ruta = d.get("ruta");
    /* si cambió la cuenta en este celular, el aviso ya no es para quien está usando la app */
    if (ruta == null || uid.length() == 0 || !uid.equals(d.get("para"))) return;
    long f = 0;
    try { f = Long.parseLong(String.valueOf(d.get("f"))); } catch (NumberFormatException e) { /* sin fecha */ }
    Notifs.subirUltimo(this, f);
    if (MainActivity.VISIBLE) return; /* con la app abierta avisa la página */
    Notifs.mostrar(this, d.get("t"), d.get("x"), MainActivity.limpia(ruta));
  }
}
