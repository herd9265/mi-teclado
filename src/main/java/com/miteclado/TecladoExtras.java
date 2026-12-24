package com.miteclado;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import org.json.JSONArray;

public class TecladoExtras extends TecladoCorrector {

    private ScrollView panel;
    private LinearLayout lista;

    private int px(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void iconos(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            String nombre = null;
            switch (t.getText().toString()) {
                case "⇧": nombre = "ic_mayus"; break;
                case "⌫": nombre = "ic_borrar"; break;
                case "↵": nombre = "ic_enter"; break;
                case "☺": nombre = "ic_voz"; break;
                case "📋": nombre = "ic_portapapeles"; break;
                case "🎤": nombre = "ic_emoji"; break;
            }
            if (nombre == null) return;
            int id = getResources().getIdentifier(
                nombre, "drawable", getPackageName());
            if (id == 0) return;
            Drawable d = getDrawable(id).mutate();
            d.setTint(t.getCurrentTextColor());
            t.setText("");
            t.setForeground(d);
            t.setForegroundGravity(Gravity.CENTER);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                iconos(g.getChildAt(i));
            }
        }
    }

    private ClipboardManager portapapeles() {
        return (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        portapapeles().addPrimaryClipChangedListener(this::capturar);
    }

    private void capturar() {
        ClipData c = portapapeles().getPrimaryClip();
        if (c == null || c.getItemCount() == 0) return;
        if (c.getDescription().getExtras() != null
                && c.getDescription().getExtras().getBoolean(
                    "android.content.extra.IS_SENSITIVE")) return;
        CharSequence t = c.getItemAt(0).getText();
        if (t == null || t.toString().trim().isEmpty()) return;
        ArrayList<String> textos = leer();
        textos.remove(t.toString());
        textos.add(0, t.toString());
        while (textos.size() > 10) textos.remove(10);
        guardar(textos);
    }

    private ArrayList<String> leer() {
        ArrayList<String> textos = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(
                getSharedPreferences("copiados", 0).getString("t", "[]"));
            for (int i = 0; i < a.length(); i++) textos.add(a.getString(i));
        } catch (Exception e) {
            textos.clear();
        }
        return textos;
    }

    private void guardar(ArrayList<String> textos) {
        getSharedPreferences("copiados", 0).edit()
            .putString("t", new JSONArray(textos).toString()).apply();
    }

    private TextView texto(String s, int tamano) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamano);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(px(14), px(10), px(14), px(10));
        return t;
    }

    private void llenar() {
        lista.removeAllViews();
        TextView cerrar = texto("✕ Cerrar", 16);
        cerrar.setOnClickListener(v -> panel.setVisibility(View.GONE));
        lista.addView(cerrar);
        ArrayList<String> textos = leer();
        if (textos.isEmpty()) {
            lista.addView(texto("Copia un texto y aparecerá aquí", 15));
        }
        for (String s : textos) {
            TextView t = texto(s, 15);
            t.setMaxLines(2);
            t.setOnClickListener(v -> {
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) ic.commitText(s, 1);
                panel.setVisibility(View.GONE);
            });
            t.setOnLongClickListener(v -> {
                ArrayList<String> quedan = leer();
                quedan.remove(s);
                guardar(quedan);
                llenar();
                return true;
            });
            lista.addView(t);
        }
    }

    private void dictar() {
        InputMethodManager imm =
            (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        for (InputMethodInfo m : imm.getEnabledInputMethodList()) {
            for (InputMethodSubtype s :
                    imm.getEnabledInputMethodSubtypeList(m, true)) {
                if ("voice".equals(s.getMode())) {
                    switchInputMethod(m.getId(), s);
                    return;
                }
            }
        }
        Toast.makeText(this, "Activa el dictado por voz de Google",
            Toast.LENGTH_LONG).show();
    }

    private boolean sobreEspacio(View v, float x, float y) {
        if (v instanceof TextView
                && "espacio".contentEquals(((TextView) v).getText())) {
            int[] p = new int[2];
            v.getLocationOnScreen(p);
            return x >= p[0] && x <= p[0] + v.getWidth()
                && y >= p[1] && y <= p[1] + v.getHeight();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (sobreEspacio(g.getChildAt(i), x, y)) return true;
            }
        }
        return false;
    }

    @Override
    public View onCreateInputView() {
        LinearLayout caja = (LinearLayout) super.onCreateInputView();
        LinearLayout barra = (LinearLayout) caja.getChildAt(0);
        TextView copiar = texto("📋", 18);
        copiar.setOnClickListener(v -> {
            llenar();
            panel.getLayoutParams().height = caja.getHeight()
                - caja.getChildAt(1).getPaddingBottom();
            panel.setVisibility(View.VISIBLE);
            panel.requestLayout();
        });
        barra.addView(copiar, 0, new LinearLayout.LayoutParams(px(52), -1));
        TextView voz = texto("🎤", 18);
        voz.setOnClickListener(v -> dictar());
        barra.addView(voz, new LinearLayout.LayoutParams(px(52), -1));

        FrameLayout capa = new FrameLayout(this) {
            private float inicio;
            private boolean enEspacio, moviendo;

            @Override
            public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    inicio = e.getX();
                    moviendo = false;
                    enEspacio = panel.getVisibility() != View.VISIBLE
                        && sobreEspacio(this, e.getRawX(), e.getRawY());
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                        && enEspacio && Math.abs(e.getX() - inicio) > px(16)) {
                    moviendo = true;
                    inicio = e.getX();
                }
                return moviendo;
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                if (moviendo
                        && e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    while (Math.abs(e.getX() - inicio) >= px(12)) {
                        boolean derecha = e.getX() > inicio;
                        sendDownUpKeyEvents(derecha
                            ? KeyEvent.KEYCODE_DPAD_RIGHT
                            : KeyEvent.KEYCODE_DPAD_LEFT);
                        inicio += derecha ? px(12) : -px(12);
                    }
                }
                return true;
            }
        };
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        panel = new ScrollView(this);
        panel.setBackgroundColor(0xFF1B1D22);
        panel.addView(lista);
        panel.setVisibility(View.GONE);
        capa.addView(caja, new FrameLayout.LayoutParams(-1, -2));
        capa.addView(panel, new FrameLayout.LayoutParams(-1, 0));
        capa.getViewTreeObserver().addOnPreDrawListener(() -> {
            iconos(capa);
            return true;
        });
        return capa;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (panel != null) panel.setVisibility(View.GONE);
    }
}
