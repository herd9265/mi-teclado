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
import android.view.Gravity;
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

    private View tecla(String k) {
        TextView t = new TextView(this);
        String texto = mayus && k.length() == 1 ? k.toUpperCase() : k;
        t.setText(texto);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(k.codePointCount(0, k.length()) > 1 ? 14 : 22);
        t.setGravity(Gravity.CENTER);

        GradientDrawable forma = new GradientDrawable();
        t.setBackground(new InsetDrawable(forma, dp(2)));
        Diseno.aplicar(this, t, forma);

        if (k.equals("⌫")) {
            t.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                    handler.postDelayed(borrar, 400);
                } else if (e.getAction() == MotionEvent.ACTION_UP
                        || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    handler.removeCallbacks(borrar);
                }
                return true;
            });
        } else {
            t.setOnClickListener(v -> pulsar(k, texto));
            int vocal = k.length() == 1 ? "aeiou".indexOf(k) : -1;
            if (vocal >= 0) {
                String tilde = "áéíóú".substring(vocal, vocal + 1);
                String letra = mayus ? tilde.toUpperCase() : tilde;
                t.setOnLongClickListener(v -> {
                    pulsar(k, letra);
                    return true;
                });
            }
        }
        return t;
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
