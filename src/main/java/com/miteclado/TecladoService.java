package com.miteclado;

import android.content.SharedPreferences;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.io.File;

public class TecladoService extends InputMethodService {

    private static final String LETRAS = "qwertyuiopasdfghjklñzxcvbnm,.";
    private static final String ATAJOS = "1234567890@#&*-+=()%_$\"':;/!?";
    private static final String[] SIGNOS = {"!", "¿", "¡", ",", ".", "?"};

    private ImageView fondo;
    private LinearLayout teclas;
    private boolean mayus = false;
    private boolean simbolos = false;
    private boolean emojis = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences.OnSharedPreferenceChangeListener alCambiar;

    private final Runnable borrar = new Runnable() {
        public void run() {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            handler.postDelayed(this, 60);
        }
    };

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        alCambiar = (datos, clave) -> {
            if (teclas != null) pintar();
        };
        getSharedPreferences("diseno", 0)
            .registerOnSharedPreferenceChangeListener(alCambiar);
    }

    @Override
    public View onCreateInputView() {
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF202124);

        fondo = new ImageView(this);
        fondo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        raiz.addView(fondo, new FrameLayout.LayoutParams(-1, dp(260)));

        teclas = new LinearLayout(this);
        teclas.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(teclas, new FrameLayout.LayoutParams(-1, dp(260)));

        raiz.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, 0, 0, in.getSystemWindowInsetBottom());
            return in;
        });

        pintar();
        return raiz;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        mayus = false;
        cargarFondo();
        pintar();
        autoMayus();
    }

    @Override
    public void onUpdateSelection(int a, int b, int c, int d,
            int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        autoMayus();
    }

    private boolean especial() {
        EditorInfo info = getCurrentInputEditorInfo();
        if (info == null) return true;
        int tipo = info.inputType;
        if ((tipo & InputType.TYPE_MASK_CLASS)
                != InputType.TYPE_CLASS_TEXT) return true;
        int v = tipo & InputType.TYPE_MASK_VARIATION;
        return v == InputType.TYPE_TEXT_VARIATION_URI
            || v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            || v == InputType.TYPE_TEXT_VARIATION_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    private void autoMayus() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || teclas == null || especial()) return;
        CharSequence antes = ic.getTextBeforeCursor(3, 0);
        if (antes == null) return;
        String s = antes.toString();
        boolean toca = s.isEmpty() || s.endsWith("\n")
            || s.matches("(?s).*[.!?] +");
        if (toca != mayus) {
            mayus = toca;
            pintar();
        }
    }

    private void cargarFondo() {
        try {
            File f = new File(getFilesDir(), "fondo");
            Drawable d = ImageDecoder.decodeDrawable(
                ImageDecoder.createSource(f),
                (decoder, info, source) -> decoder.setTargetSampleSize(
                    Math.max(1, info.getSize().getWidth() / 1080)));
            fondo.setImageDrawable(d);
            if (d instanceof AnimatedImageDrawable) {
                ((AnimatedImageDrawable) d).start();
            }
        } catch (Exception e) {
            fondo.setImageDrawable(null);
        }
    }

    private String[] filas() {
        if (emojis) {
            return new String[] {
                "😀 😂 🤣 😊 😍 🥰 😘 😎",
                "😭 😢 😡 🤔 😴 🙄 😅 😉",
                "👍 👎 👏 🙏 💪 🔥 💯 🎉",
                "💔 💀 👀 🤝 🕷 🎮 ⚽ ⌫",
                "ABC espacio ↵" };
        }
        String[] f = Diseno.filas(this, simbolos);
        f[f.length - 1] = f[f.length - 1].replaceFirst(",", "☺ ,");
        return f;
    }

    private void pintar() {
        int alto = dp(Diseno.alto(this));
        fondo.getLayoutParams().height = alto;
        teclas.getLayoutParams().height = alto;
        fondo.requestLayout();
        teclas.requestLayout();
        teclas.removeAllViews();
        for (String fila : filas()) {
            LinearLayout linea = new LinearLayout(this);
            teclas.addView(linea, new LinearLayout.LayoutParams(-1, 0, 1));
            for (String k : fila.trim().split("\\s+")) {
                if (k.isEmpty()) continue;
                linea.addView(tecla(k), new LinearLayout.LayoutParams(
                    0, -1, k.equals("espacio") ? 4 : 1));
            }
        }
    }

    private String atajo(String k) {
        if (simbolos || emojis || k.length() != 1) return null;
        int i = LETRAS.indexOf(k);
        return i < 0 ? null : ATAJOS.substring(i, i + 1);
    }

    private TextView burbuja(String texto) {
        TextView b = new TextView(this);
        b.setText(texto);
        b.setTextSize(28);
        b.setTextColor(0xFF1E222B);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(0, dp(8), 0, 0);
        GradientDrawable forma = new GradientDrawable();
        forma.setColor(0xFFF1F3F6);
        forma.setCornerRadius(dp(8));
        b.setBackground(forma);
        return b;
    }

    private PopupWindow globo(View tecla, View dentro, int ancho, int x) {
        int[] pos = new int[2];
        tecla.getLocationInWindow(pos);
        PopupWindow p = new PopupWindow(dentro, ancho,
            tecla.getHeight() * 2);
        p.setClippingEnabled(false);
        p.setTouchable(false);
        p.showAtLocation(tecla, Gravity.NO_GRAVITY,
            x, pos[1] - tecla.getHeight());
        return p;
    }

    private View tecla(String k) {
        TextView t = new TextView(this);
        String texto = mayus && k.length() == 1 ? k.toUpperCase() : k;
        String atajo = atajo(k);

        if (atajo == null) {
            t.setText(texto);
        } else {
            SpannableString s = new SpannableString(atajo + "\n" + texto);
            s.setSpan(new RelativeSizeSpan(0.55f), 0, atajo.length(), 0);
            t.setText(s);
        }
        t.setIncludeFontPadding(false);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(k.codePointCount(0, k.length()) > 1 ? 14 : 22);
        t.setGravity(Gravity.CENTER);

        GradientDrawable forma = new GradientDrawable();
        t.setBackground(new InsetDrawable(forma, dp(2)));
        Diseno.aplicar(this, t, forma);

        int vocal = k.length() == 1 ? "aeiou".indexOf(k) : -1;
        String tilde = vocal < 0 ? null
            : (mayus ? "ÁÉÍÓÚ" : "áéíóú").substring(vocal, vocal + 1);
        boolean conGlobo = k.codePointCount(0, k.length()) == 1
            && !"⇧⌫↵☺".contains(k);
        int anim = Diseno.animacion(this);

        t.setOnTouchListener(new View.OnTouchListener() {
            private float inicioY;
            private String larga;
            private PopupWindow ventana;
            private TextView[] opciones;
            private int elegida;
            private int izquierda;

            private final Runnable largo = new Runnable() {
                public void run() {
                    vibrar(t);
                    if (k.equals(".")) {
                        fila();
                    } else {
                        larga = atajo;
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(atajo);
                        }
                    }
                }
            };

            private void cerrar() {
                if (ventana != null) ventana.dismiss();
                ventana = null;
            }

            private void fila() {
                cerrar();
                LinearLayout caja = new LinearLayout(TecladoService.this);
                opciones = new TextView[SIGNOS.length];
                for (int i = 0; i < SIGNOS.length; i++) {
                    opciones[i] = burbuja(SIGNOS[i]);
                    caja.addView(opciones[i],
                        new LinearLayout.LayoutParams(0, -1, 1));
                }
                int[] pos = new int[2];
                t.getLocationInWindow(pos);
                int ancho = t.getWidth() * SIGNOS.length;
                izquierda = Math.max(0, Math.min(
                    pos[0] - t.getWidth() * 4,
                    teclas.getWidth() - ancho));
                marcar(4);
                ventana = globo(t, caja, ancho, izquierda);
            }

            private void marcar(int n) {
                elegida = n;
                for (int i = 0; i < opciones.length; i++) {
                    opciones[i].getBackground().setTint(
                        i == n ? 0xFF262A33 : 0xFFF1F3F6);
                    opciones[i].setTextColor(
                        i == n ? 0xFFFFFFFF : 0xFF1E222B);
                }
            }

            public boolean onTouch(View v, MotionEvent e) {
                int accion = e.getAction();
                if (accion == MotionEvent.ACTION_DOWN) {
                    larga = null;
                    opciones = null;
                    inicioY = e.getY();
                    vibrar(v);
                    if (conGlobo && anim != 1) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        ventana = globo(v, burbuja(texto),
                            v.getWidth(), pos[0]);
                    }
                    if (anim != 0 || !conGlobo) {
                        v.animate().scaleX(0.82f).scaleY(0.82f)
                            .alpha(0.6f).setDuration(50);
                    }
                    if (k.equals("⌫")) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                        handler.postDelayed(borrar, 400);
                    } else if (atajo != null) {
                        handler.postDelayed(largo, 350);
                    }
                } else if (accion == MotionEvent.ACTION_MOVE) {
                    boolean arriba = inicioY - e.getY() > dp(20);
                    if (opciones != null) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        int n = (int) ((pos[0] + e.getX() - izquierda)
                            / v.getWidth());
                        marcar(Math.max(0,
                            Math.min(SIGNOS.length - 1, n)));
                    } else if (tilde != null && larga == null) {
                        if (arriba) handler.removeCallbacks(largo);
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(arriba ? tilde : texto);
                        }
                    }
                } else if (accion == MotionEvent.ACTION_UP
                        || accion == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f)
                        .alpha(1f).setDuration(120);
                    handler.removeCallbacks(largo);
                    cerrar();
                    if (k.equals("⌫")) {
                        handler.removeCallbacks(borrar);
                    } else if (accion == MotionEvent.ACTION_UP) {
                        if (opciones != null) {
                            pulsar(SIGNOS[elegida], SIGNOS[elegida]);
                        } else if (larga != null) {
                            pulsar(larga, larga);
                        } else if (tilde != null
                                && inicioY - e.getY() > dp(20)) {
                            pulsar(k, tilde);
                        } else {
                            pulsar(k, texto);
                        }
                    }
                }
                return true;
            }
        });
        return t;
    }

    private void vibrar(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void escribir(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean signo = s.equals(".") || s.equals(",");
        if (!especial()) {
            CharSequence dos = ic.getTextBeforeCursor(2, 0);
            boolean trasSigno = dos != null
                && dos.toString().matches("[.,] ");
            if (trasSigno && s.equals(" ")) return;
            if (signo) {
                if (trasSigno) ic.deleteSurroundingText(1, 0);
                CharSequence uno = ic.getTextBeforeCursor(1, 0);
                boolean numero = uno != null && uno.length() == 1
                    && Character.isDigit(uno.charAt(0));
                if (!numero) s += " ";
            }
        }
        ic.commitText(s, 1);
    }

    private void pulsar(String k, String texto) {
        if (k.equals("⇧")) {
            mayus = !mayus;
            pintar();
        } else if (k.equals("☺")) {
            emojis = true;
            pintar();
        } else if (k.equals("123") || k.equals("ABC")) {
            simbolos = !emojis && !simbolos;
            emojis = false;
            pintar();
        } else if (k.equals("↵")) {
            sendKeyChar('\n');
        } else {
            if (mayus) {
                mayus = false;
                pintar();
            }
            escribir(k.equals("espacio") ? " " : texto);
        }
    }
}));
                marcar(4);
                ventana = globo(t, caja, ancho, izquierda);
            }

            private void marcar(int n) {
                elegida = n;
                for (int i = 0; i < opciones.length; i++) {
                    opciones[i].getBackground().setTint(
                        i == n ? 0xFF262A33 : 0xFFF1F3F6);
                    opciones[i].setTextColor(
                        i == n ? 0xFFFFFFFF : 0xFF1E222B);
                }
            }

            public boolean onTouch(View v, MotionEvent e) {
                int accion = e.getAction();
                if (accion == MotionEvent.ACTION_DOWN) {
                    larga = null;
                    opciones = null;
                    inicioY = e.getY();
                    vibrar(v);
                    if (conGlobo && anim != 1) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        ventana = globo(v, burbuja(texto),
                            v.getWidth(), pos[0]);
                    }
                    if (anim != 0 || !conGlobo) {
                        v.animate().scaleX(0.82f).scaleY(0.82f)
                            .alpha(0.6f).setDuration(50);
                    }
                    if (k.equals("⌫")) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                        handler.postDelayed(borrar, 400);
                    } else if (atajo != null) {
                        handler.postDelayed(largo, 350);
                    }
                } else if (accion == MotionEvent.ACTION_MOVE) {
                    boolean arriba = inicioY - e.getY() > dp(20);
                    if (opciones != null) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        int n = (int) ((pos[0] + e.getX() - izquierda)
                            / v.getWidth());
                        marcar(Math.max(0,
                            Math.min(SIGNOS.length - 1, n)));
                    } else if (tilde != null && larga == null) {
                        if (arriba) handler.removeCallbacks(largo);
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(arriba ? tilde : texto);
                        }
                    }
                } else if (accion == MotionEvent.ACTION_UP
                        || accion == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f)
                        .alpha(1f).setDuration(120);
                    handler.removeCallbacks(largo);
                    cerrar();
                    if (k.equals("⌫")) {
                        handler.removeCallbacks(borrar);
                    } else if (accion == MotionEvent.ACTION_UP) {
                        if (opciones != null) {
                            pulsar(SIGNOS[elegida], SIGNOS[elegida]);
                        } else if (larga != null) {
                            pulsar(larga, larga);
                        } else if (tilde != null
                                && inicioY - e.getY() > dp(20)) {
                            pulsar(k, tilde);
                        } else {
                            pulsar(k, texto);
                        }
                    }
                }
                return true;
            }
        });
        return t;
    }

    private void vibrar(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void escribir(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean signo = s.equals(".") || s.equals(",");
        if (!especial()) {
            CharSequence dos = ic.getTextBeforeCursor(2, 0);
            boolean trasSigno = dos != null
                && dos.toString().matches("[.,] ");
            if (trasSigno && s.equals(" ")) return;
            if (signo) {
                if (trasSigno) ic.deleteSurroundingText(1, 0);
                CharSequence uno = ic.getTextBeforeCursor(1, 0);
                boolean numero = uno != null && uno.length() == 1
                    && Character.isDigit(uno.charAt(0));
                if (!numero) s += " ";
            }
        }
        ic.commitText(s, 1);
    }

    private void pulsar(String k, String texto) {
        if (k.equals("⇧")) {
            mayus = !mayus;
            pintar();
        } else if (k.equals("☺")) {
            emojis = true;
            pintar();
        } else if (k.equals("123") || k.equals("ABC")) {
            simbolos = !emojis && !simbolos;
            emojis = false;
            pintar();
        } else if (k.equals("↵")) {
            sendKeyChar('\n');
        } else {
            if (mayus) {
                mayus = false;
                pintar();
            }
            escribir(k.equals("espacio") ? " " : texto);
        }
    }
});
                    if (opciones != null) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        int n = (int) ((pos[0] + e.getX() - izquierda)
                            / v.getWidth());
                        marcar(Math.max(0,
                            Math.min(SIGNOS.length - 1, n)));
                    } else if (tilde != null && larga == null) {
                        if (arriba) handler.removeCallbacks(largo);
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(arriba ? tilde : texto);
                        }
                    }
                } else if (accion == MotionEvent.ACTION_UP
                        || accion == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f)
                        .alpha(1f).setDuration(120);
                    handler.removeCallbacks(largo);
                    cerrar();
                    if (k.equals("⌫")) {
                        handler.removeCallbacks(borrar);
                    } else if (accion == MotionEvent.ACTION_UP) {
                        if (opciones != null) {
                            pulsar(SIGNOS[elegida], SIGNOS[elegida]);
                        } else if (larga != null) {
                            pulsar(larga, larga);
                        } else if (tilde != null
                                && inicioY - e.getY() > dp(20)) {
                            pulsar(k, tilde);
                        } else {
                            pulsar(k, texto);
                        }
                    }
                }
                return true;
            }
        });
        return t;
    }

    private void vibrar(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void pulsar(String k, String texto) {
        if (k.equals("⇧")) {
            mayus = !mayus;
            pintar();
        } else if (k.equals("☺")) {
            emojis = true;
            pintar();
        } else if (k.equals("123") || k.equals("ABC")) {
            simbolos = !emojis && !simbolos;
            emojis = false;
            pintar();
        } else if (k.equals("↵")) {
            sendKeyChar('\n');
        } else if (getCurrentInputConnection() != null) {
            getCurrentInputConnection().commitText(
                k.equals("espacio") ? " " : texto, 1);
            if (mayus) {
                mayus = false;
                pintar();
            }
        }
    }
}
