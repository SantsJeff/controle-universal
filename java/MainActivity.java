package app.controle;

import android.app.Activity;
import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONObject;
import java.util.ArrayDeque;

public class MainActivity extends Activity {
  WebView w;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    w = new WebView(this);
    w.getSettings().setJavaScriptEnabled(true);
    w.addJavascriptInterface(new Bridge(), "Native");
    w.loadUrl("file:///android_asset/index.html");
    setContentView(w);
  }

  void js(String ev, JSONObject d) {
    runOnUiThread(() -> w.evaluateJavascript("onNative('" + ev + "'," + d + ")", null));
  }

  void res(String ev, boolean ok, String msg) {
    try { js(ev, new JSONObject().put("ok", ok).put("msg", msg)); } catch (Exception e) {}
  }

  class Bridge {
    @JavascriptInterface public void scan() { discover(); }
    @JavascriptInterface public void connect(String host) {
      new Thread(() -> Tv.connect(MainActivity.this, host, (ok, m) -> res("connect", ok, m))).start();
    }
    @JavascriptInterface public void pair(String host, String code) {
      new Thread(() -> Tv.pair(MainActivity.this, host, code, (ok, m) -> res("pair", ok, m))).start();
    }
    @JavascriptInterface public void key(String host, String k) {
      new Thread(() -> Tv.key(host, k, (ok, m) -> res("key", ok, m))).start();
    }
  }

  void discover() {
    NsdManager nsd = (NsdManager) getSystemService(Context.NSD_SERVICE);
    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    WifiManager.MulticastLock ml = wm.createMulticastLock("tv");
    ml.acquire();
    ArrayDeque<NsdServiceInfo> q = new ArrayDeque<>();
    boolean[] busy = {false};
    Runnable[] step = new Runnable[1];
    step[0] = () -> {
      NsdServiceInfo s;
      synchronized (q) {
        if (busy[0] || (s = q.poll()) == null) return;
        busy[0] = true;
      }
      nsd.resolveService(s, new NsdManager.ResolveListener() {
        public void onResolveFailed(NsdServiceInfo i, int e) { done(); }
        public void onServiceResolved(NsdServiceInfo i) {
          try {
            js("tv", new JSONObject().put("host", i.getHost().getHostAddress()).put("name", i.getServiceName()));
          } catch (Exception e) {}
          done();
        }
        void done() { synchronized (q) { busy[0] = false; } step[0].run(); }
      });
    };
    NsdManager.DiscoveryListener dl = new NsdManager.DiscoveryListener() {
      public void onServiceFound(NsdServiceInfo s) { synchronized (q) { q.add(s); } step[0].run(); }
      public void onStartDiscoveryFailed(String t, int e) {}
      public void onStopDiscoveryFailed(String t, int e) {}
      public void onDiscoveryStarted(String t) {}
      public void onDiscoveryStopped(String t) {}
      public void onServiceLost(NsdServiceInfo s) {}
    };
    nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, dl);
    new Handler(Looper.getMainLooper()).postDelayed(() -> {
      try { nsd.stopServiceDiscovery(dl); } catch (Exception e) {}
      ml.release();
      res("scan_end", true, "");
    }, 8000);
  }
}
