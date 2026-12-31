package com.frontibarrio.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Respaldo: mantiene la app despierta solo mientras el push no esté activo. */
public class Servicio extends Service {
  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent in, int f, int id) {
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel c = new NotificationChannel("activo", "Conexión de respaldo", NotificationManager.IMPORTANCE_MIN);
      c.setDescription("Aviso fijo que mantiene la app atenta. Puedes ocultarlo.");
      c.setShowBadge(false);
      Notifs.nm(this).createNotificationChannel(c);
    }
    PendingIntent pi = PendingIntent.getActivity(this, 7103, new Intent(this, MainActivity.class)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "activo") : new Notification.Builder(this).setPriority(Notification.PRIORITY_MIN);
    b.setSmallIcon(R.drawable.ic_notif).setContentTitle("Frontibarrio está atento a tus avisos").setContentText("Toca para abrir la app")
        .setOngoing(true).setShowWhen(false).setColor(0xFF8DC63F).setContentIntent(pi);
    try {
      if (Build.VERSION.SDK_INT >= 34) startForeground(7103, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
      else startForeground(7103, b.build());
    } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
    return START_STICKY;
  }
}
