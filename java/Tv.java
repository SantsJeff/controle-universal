package app.controle;

import android.content.Context;

class Tv {
  interface Cb { void done(boolean ok, String msg); }
  static void connect(Context c, String host, Cb cb) { cb.done(false, "Parte 2 (conversa com a TV) ainda não instalada."); }
  static void pair(Context c, String host, String code, Cb cb) { connect(c, host, cb); }
  static void key(String host, String key, Cb cb) { cb.done(false, "Parte 2 ainda não instalada."); }
}
