package com.frontibarrio.app;

import android.app.RemoteInput;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import java.util.UUID;

/** Recibe lo que se escribió en «Responder» y lo deja en cola: si no hay internet, sale cuando vuelva. */
public class Respuesta extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    Bundle b = RemoteInput.getResultsFromIntent(i);
    CharSequence t = b == null ? null : b.getCharSequence("texto");
    String ruta = MainActivity.limpia(i.getStringExtra("ruta")), titulo = i.getStringExtra("titulo");
    String x = t == null ? "" : t.toString().trim();
    if (!ruta.startsWith("chat:")) return;
    if (x.isEmpty()) { Notifs.quitar(c, ruta); return; }
    if (x.length() > 500) x = x.substring(0, 500);
    String id = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    PersistableBundle e = new PersistableBundle();
    e.putString("cid", ruta.substring(5));
    e.putString("txt", x);
    e.putString("id", id);
    e.putString("uid", Notifs.uid(c));
    e.putString("titulo", titulo == null ? "" : titulo);
    e.putLong("f", System.currentTimeMillis());
    JobInfo.Builder j = new JobInfo.Builder(0x100000 | (id.hashCode() & 0xFFFFF), new ComponentName(c, Enviador.class))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setExtras(e).setBackoffCriteria(10000, JobInfo.BACKOFF_POLICY_LINEAR);
    if (Build.VERSION.SDK_INT >= 31) j.setExpedited(true);
    JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    boolean ok = js.schedule(j.build()) == JobScheduler.RESULT_SUCCESS;
    if (!ok && Build.VERSION.SDK_INT >= 31) ok = js.schedule(j.setExpedited(false).build()) == JobScheduler.RESULT_SUCCESS;
    if (ok) Notifs.respondido(c, titulo, x, ruta);
    else Notifs.mostrar(c, titulo, "No se envió tu respuesta. Toca para abrir el chat.", ruta, true);
  }
}
