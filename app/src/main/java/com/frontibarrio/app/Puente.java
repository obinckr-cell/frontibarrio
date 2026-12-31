package com.frontibarrio.app;

import android.webkit.JavascriptInterface;

/** Lo que la página puede pedirle a la app (window.WifoodNative). */
final class Puente {
  final MainActivity a;
  Puente(MainActivity a) { this.a = a; }

  @JavascriptInterface public void configurar(String json) { Notifs.configurar(a.getApplicationContext(), json); }
  @JavascriptInterface public String tokenPush() { return Notifs.prefs(a).getString("token", ""); }
  @JavascriptInterface public void pushListo(String si) { Notifs.push(a.getApplicationContext(), "si".equals(si)); }
  @JavascriptInterface public void notificar(String tipo, String t, String x, String ruta) {
    Notifs.subirUltimo(a, System.currentTimeMillis());
    Notifs.mostrar(a.getApplicationContext(), t, x, MainActivity.limpia(ruta));
  }
  @JavascriptInterface public void quitar(String tipo, String ruta) { Notifs.quitar(a, MainActivity.limpia(ruta)); }
  @JavascriptInterface public String permiso() { return Notifs.permitido(a) ? "si" : "no"; }
  @JavascriptInterface public void pedirPermiso() { a.runOnUiThread(a::pedirPermiso); }
  @JavascriptInterface public String primerPlano() { return MainActivity.VISIBLE ? "si" : "no"; }
  @JavascriptInterface public String rutaPendiente() { String r = MainActivity.RUTA; MainActivity.RUTA = ""; return r; }
  @JavascriptInterface public String guardarArchivo(String n, String mime, String b64) { return a.guardar(n, mime, b64); }
  @JavascriptInterface public String microfono() { return "si"; }
  @JavascriptInterface public String version() { return "2.1"; }
}
