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
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

public class TecladoService extends InputMethodService {

    private static final String LETRAS = "qwertyuiopasdfghjklñzxcvbnm,.";
    private static final String ATAJOS = "1234567890@#&*-+=()%_$\"':;/!?";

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
        cargarFondo();
        pintar();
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

        t.setOnTouchListener(new View.OnTouchListener() {
            private float inicioY;
            private boolean hecho;
            private final Runnable largo = new Runnable() {
                public void run() {
                    hecho = true;
                    vibrar(t);
                    pulsar(atajo, atajo);
                }
            };

            public boolean onTouch(View v, MotionEvent e) {
                int accion = e.getAction();
                if (accion == MotionEvent.ACTION_DOWN) {
                    hecho = false;
                    inicioY = e.getY();
                    vibrar(v);
                    v.animate().scaleX(0.82f).scaleY(0.82f)
                        .alpha(0.6f).setDuration(50);
                    if (k.equals("⌫")) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                        handler.postDelayed(borrar, 400);
                    } else if (atajo != null) {
                        handler.postDelayed(largo, 350);
                    }
                } else if (accion == MotionEvent.ACTION_UP
                        || accion == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f)
                        .alpha(1f).setDuration(120);
                    handler.removeCallbacks(largo);
                    if (k.equals("⌫")) {
                        handler.removeCallbacks(borrar);
                    } else if (accion == MotionEvent.ACTION_UP && !hecho) {
                        if (vocal >= 0 && inicioY - e.getY() > dp(20)) {
                            String tilde =
                                "áéíóú".substring(vocal, vocal + 1);
                            pulsar(k, mayus ? tilde.toUpperCase() : tilde);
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
