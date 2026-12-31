package com.frontibarrio.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.OutputStream;

public class MainActivity extends Activity {
  static final String HOST = "obinckr-cell.github.io";
  static final String URL = "https://obinckr-cell.github.io/frontibarrio/?ap=1";
  static final String PERM = "android.permission.POST_NOTIFICATIONS";
  static final int ARCH = 21;
  static volatile boolean VISIBLE = false;
  static volatile String RUTA = "";
  WebView web;
  ValueCallback<Uri[]> fileCb;
  Uri cameraUri;
  boolean yaPedido;
  static final String MIC = "android.permission.RECORD_AUDIO";
  PermissionRequest pideMic;

  static String limpia(String r) { return r == null ? "" : r.replaceAll("[^A-Za-z0-9:_\\-]", ""); }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (b == null && getIntent() != null) RUTA = limpia(getIntent().getStringExtra("ruta"));
    Notifs.canales(this);
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
      yaPedido = true;
      requestPermissions(new String[] {PERM}, 31);
    }
    registrarPush(0);
    int fondo = Color.parseColor("#1d2a14");
    getWindow().setStatusBarColor(fondo);
    getWindow().setNavigationBarColor(fondo);
    web = new WebView(this);
    web.setBackgroundColor(fondo);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setTextZoom(100);
    s.setCacheMode(WebSettings.LOAD_DEFAULT);
    s.setUserAgentString(s.getUserAgentString() + " FrontiApp/2.1");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        String e = u.getScheme();
        if ("blob".equals(e) || "data".equals(e) || "javascript".equals(e) || "about".equals(e)) return false;
        boolean apk = u.getPath() != null && u.getPath().endsWith(".apk");
        if (HOST.equals(u.getHost()) && !apk) return false;
        abrirFuera(u);
        return true;
      }
      @SuppressWarnings("deprecation")
      @Override public void onReceivedError(WebView v, int c, String d, String url) { if (url != null && url.startsWith(URL)) sinInternet(); }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) { return elegir(cb, p); }
      @Override public void onPermissionRequest(PermissionRequest r) { runOnUiThread(() -> microfono(r)); }
      @Override public void onPermissionRequestCanceled(PermissionRequest r) { if (pideMic == r) pideMic = null; }
    });
    web.addJavascriptInterface(new Puente(this), "WifoodNative");
    setContentView(web);
    web.loadUrl(URL);
  }

  /** Pide a Google el registro de este celular; si aún no está listo, reintenta. */
  void registrarPush(final int intento) {
    try {
      FirebaseMessaging.getInstance().getToken().addOnCompleteListener(t -> {
        if (t.isSuccessful()) {
          Notifs.prefs(this).edit().putString("token", t.getResult()).apply();
          js("window.pushToken&&pushToken()");
        } else if (intento < 8 && web != null) web.postDelayed(() -> registrarPush(intento + 1), 5000L * (intento + 1));
      });
    } catch (Exception e) { /* celular sin servicios de Google: queda el respaldo */ }
  }

  void js(String c) { try { if (web != null) web.evaluateJavascript(c, null); } catch (Exception e) { /* cerrándose */ } }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    String r = i == null ? "" : limpia(i.getStringExtra("ruta"));
    if (r.length() > 0) js("window.wifoodAbrir&&window.wifoodAbrir('" + r + "')");
  }
  @Override protected void onResume() {
    super.onResume();
    VISIBLE = true;
    js("window.__wfFondo=false;window.wifoodFrente&&wifoodFrente()");
  }
  @Override protected void onPause() {
    VISIBLE = false;
    Notifs.subirUltimo(this, System.currentTimeMillis());
    js("window.__wfFondo=true");
    super.onPause();
  }
  @Override protected void onDestroy() {
    if (web != null) { web.destroy(); web = null; }
    super.onDestroy();
  }
  @SuppressWarnings("deprecation")
  @Override public void onBackPressed() {
    if (web == null) { super.onBackPressed(); return; }
    web.evaluateJavascript("(function(){try{return window.wifoodBack?!!window.wifoodBack():false}catch(e){return false}})()",
        v -> { if (!"true".equals(v)) super.onBackPressed(); });
  }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
    if (c == 32) {
      PermissionRequest m = pideMic;
      pideMic = null;
      if (m == null) return;
      if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) m.grant(new String[] {PermissionRequest.RESOURCE_AUDIO_CAPTURE});
      else m.deny();
      return;
    }
    js("window.pintarNotif&&pintarNotif()");
  }

  /** Solo la página de Frontibarrio puede usar el micrófono, y solo para grabar audio. */
  void microfono(PermissionRequest r) {
    boolean audio = false;
    for (String x : r.getResources()) if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(x)) audio = true;
    if (!audio || !"https".equals(r.getOrigin().getScheme()) || !HOST.equals(r.getOrigin().getHost())) { r.deny(); return; }
    if (checkSelfPermission(MIC) == PackageManager.PERMISSION_GRANTED) { r.grant(new String[] {PermissionRequest.RESOURCE_AUDIO_CAPTURE}); return; }
    if (pideMic != null) pideMic.deny();
    pideMic = r;
    requestPermissions(new String[] {MIC}, 32);
  }

  void pedirPermiso() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED && !yaPedido) {
      yaPedido = true;
      requestPermissions(new String[] {PERM}, 31);
      return;
    }
    try {
      startActivity(new Intent(Build.VERSION.SDK_INT >= 26 ? Settings.ACTION_APP_NOTIFICATION_SETTINGS : Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Build.VERSION.SDK_INT >= 26 ? null : Uri.parse("package:" + getPackageName()))
          .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception e) { /* sin esa pantalla */ }
  }

  void abrirFuera(Uri u) {
    try { startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { /* nadie lo abre */ }
  }

  void sinInternet() {
    web.loadDataWithBaseURL(URL, "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
        + "<body style='margin:0;background:#1d2a14;color:#eee;font-family:sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center'>"
        + "<div style='padding:24px'><h2 style='margin:0 0 8px'>Sin conexión</h2><p style='color:#aaa;line-height:1.5'>La app necesita internet. Revisa tu conexión y vuelve a intentar.</p>"
        + "<button onclick=\"location.href='" + URL + "'\" style='margin-top:16px;border:0;border-radius:14px;padding:14px 22px;background:#5d8a2f;color:#fff;font-size:16px;font-weight:bold'>Volver a intentar</button></div></body></html>",
        "text/html", "UTF-8", null);
  }

  /* fotos: galería o cámara */
  boolean elegir(ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams p) {
    if (fileCb != null) { fileCb.onReceiveValue(null); fileCb = null; }
    Intent i = p.createIntent();
    if (p.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    boolean imagen = false;
    for (String t : p.getAcceptTypes()) if (t != null && t.startsWith("image")) imagen = true;
    Intent ch = Intent.createChooser(i, "Elegir archivo");
    cameraUri = null;
    if (imagen) {
      try {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, "Frontibarrio_" + System.currentTimeMillis() + ".jpg");
        v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        cameraUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
      } catch (Exception e) { cameraUri = null; }
      if (cameraUri != null) ch.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[] {new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
          .putExtra(MediaStore.EXTRA_OUTPUT, cameraUri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION)});
    }
    try { startActivityForResult(ch, ARCH); fileCb = cb; return true; }
    catch (Exception e) { soltarCamara(); return false; }
  }
  void soltarCamara() {
    try { if (cameraUri != null) getContentResolver().delete(cameraUri, null, null); } catch (Exception e) { /* ya no está */ }
    cameraUri = null;
  }
  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req != ARCH) { super.onActivityResult(req, res, d); return; }
    Uri[] r = null;
    boolean camara = false;
    if (res == RESULT_OK) {
      ClipData c = d == null ? null : d.getClipData();
      if (c != null && c.getItemCount() > 0) { r = new Uri[c.getItemCount()]; for (int k = 0; k < r.length; k++) r[k] = c.getItemAt(k).getUri(); }
      else if (d != null && d.getData() != null) r = new Uri[] {d.getData()};
      else if (cameraUri != null) { r = new Uri[] {cameraUri}; camara = true; }
    }
    if (camara) cameraUri = null; else soltarCamara();
    ValueCallback<Uri[]> cb = fileCb;
    fileCb = null;
    if (cb != null) cb.onReceiveValue(r);
  }

  String guardar(String n, String mime, String b64) {
    if (Build.VERSION.SDK_INT < 29) return "viejo";
    try {
      ContentValues v = new ContentValues();
      v.put(MediaStore.MediaColumns.DISPLAY_NAME, n);
      v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
      v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Frontibarrio");
      Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
      if (u == null) return "error";
      try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(Base64.decode(b64, Base64.DEFAULT)); }
      runOnUiThread(() -> {
        try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION)); } catch (Exception e) { /* sin visor */ }
      });
      return "ok";
    } catch (Exception e) { return "error"; }
  }
}
