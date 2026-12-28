package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.IntConsumer;

public class Selector {

    // lista de colores predeterminados a la izquierda, paleta a la derecha
    static AlertDialog abrir(Activity a, String titulo, String[] nombres,
            IntConsumer predeterminado, int inicial, IntConsumer libre) {
        float dp = a.getResources().getDisplayMetrics().density;
        int m = Math.round(12 * dp);
        LinearLayout todo = new LinearLayout(a);
        todo.setPadding(m, m, m, 0);

        LinearLayout lista = new LinearLayout(a);
        lista.setOrientation(LinearLayout.VERTICAL);
        ScrollView rollo = new ScrollView(a);
        rollo.addView(lista);
        todo.addView(rollo, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout derecha = new LinearLayout(a);
        derecha.setOrientation(LinearLayout.VERTICAL);
        EditText codigo = new EditText(a);
        codigo.setGravity(Gravity.CENTER);
        codigo.setSingleLine(true);
        codigo.setHint("#RRGGBB");
        codigo.setFilters(new InputFilter[] {new InputFilter.LengthFilter(7)});
        codigo.setInputType(InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        boolean[] desdePaleta = {false};
        Paleta paleta = new Paleta(a, inicial, color -> {
            desdePaleta[0] = true;
            mostrar(codigo, color);
            desdePaleta[0] = false;
            libre.accept(color);
        });
        mostrar(codigo, inicial);
        codigo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int j,
                    int k) { }
            public void onTextChanged(CharSequence s, int i, int j, int k) { }
            public void afterTextChanged(Editable e) {
                if (desdePaleta[0]) return;
                String hex = e.toString().trim().replace("#", "");
                if (!hex.matches("[0-9a-fA-F]{6}")) return;
                int color = 0xFF000000 | Integer.parseInt(hex, 16);
                paleta.poner(color);
                pintarCampo(codigo, color);
                libre.accept(color);
            }
        });
        derecha.addView(paleta, Math.round(180 * dp), Math.round(150 * dp));
        derecha.addView(codigo, Math.round(180 * dp), -2);
        codigo.setSelectAllOnFocus(true);
        todo.addView(derecha);

        AlertDialog dialogo = new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setView(todo)
            .setPositiveButton("Listo", null)
            .create();
        // el teclado se queda abierto y la paleta se pone arriba
        android.view.Window w = dialogo.getWindow();
        w.setSoftInputMode(android.view.WindowManager.LayoutParams
            .SOFT_INPUT_STATE_ALWAYS_VISIBLE
            | android.view.WindowManager.LayoutParams
                .SOFT_INPUT_ADJUST_RESIZE);
        w.setGravity(Gravity.TOP);
        w.clearFlags(android.view.WindowManager.LayoutParams
            .FLAG_DIM_BEHIND);
        dialogo.setOnShowListener(d -> {
            codigo.requestFocus();
            codigo.postDelayed(() -> ((android.view.inputmethod
                .InputMethodManager) a.getSystemService(
                    Context.INPUT_METHOD_SERVICE))
                .showSoftInput(codigo, 0), 100);
        });
        for (int i = 0; i < nombres.length; i++) {
            int n = i;
            TextView t = new TextView(a);
            t.setText(nombres[i]);
            t.setTextSize(15);
            t.setPadding(m / 2, m, m / 2, m);
            t.setOnClickListener(v -> {
                predeterminado.accept(n);
                dialogo.dismiss();
            });
            lista.addView(t);
        }
        return dialogo;
    }

    private static void mostrar(EditText t, int color) {
        t.setText(String.format("#%06X", color & 0xFFFFFF));
        pintarCampo(t, color);
    }

    private static void pintarCampo(EditText t, int color) {
        t.setBackgroundColor(color | 0xFF000000);
        int letra = Color.luminance(color) > 0.4f ? 0xFF000000 : 0xFFFFFFFF;
        t.setTextColor(letra);
        t.setHintTextColor(letra);
    }

    static class Paleta extends View {

        private final float[] hsv = new float[3];
        private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final IntConsumer alCambiar;
        private boolean enTono;
        private Shader blancoAColor, aNegro, arcoiris;
        private float tonoDibujado = -1;
        private int anchoDibujado, altoDibujado;
        private boolean pendiente;

        // avisa como mucho cada 40 ms para que el círculo no se trabe
        private final Runnable avisar = new Runnable() {
            public void run() {
                pendiente = false;
                alCambiar.accept(Color.HSVToColor(hsv));
            }
        };

        void poner(int color) {
            Color.colorToHSV(color, hsv);
            invalidate();
        }

        Paleta(Context c, int inicial, IntConsumer alCambiar) {
            super(c);
            this.alCambiar = alCambiar;
            Color.colorToHSV(inicial, hsv);
        }

        private float cuadro() {
            return getWidth() * 0.82f;
        }

        @Override
        protected void onDraw(Canvas c) {
            float ancho = cuadro();
            float alto = getHeight();
            float x = getWidth() * 0.88f;
            boolean otroTamano = anchoDibujado != getWidth()
                || altoDibujado != getHeight();
            if (otroTamano) {
                anchoDibujado = getWidth();
                altoDibujado = getHeight();
                aNegro = new LinearGradient(0, 0, 0, alto,
                    0x00000000, Color.BLACK, Shader.TileMode.CLAMP);
                int[] tonos = new int[7];
                for (int i = 0; i < 7; i++) {
                    tonos[i] =
                        Color.HSVToColor(new float[] {i * 60 % 360, 1, 1});
                }
                arcoiris = new LinearGradient(0, 0, 0, alto,
                    tonos, null, Shader.TileMode.CLAMP);
            }
            if (otroTamano || tonoDibujado != hsv[0]) {
                tonoDibujado = hsv[0];
                blancoAColor = new LinearGradient(0, 0, ancho, 0, Color.WHITE,
                    Color.HSVToColor(new float[] {hsv[0], 1, 1}),
                    Shader.TileMode.CLAMP);
            }
            pincel.setStyle(Paint.Style.FILL);
            pincel.setShader(blancoAColor);
            c.drawRect(0, 0, ancho, alto, pincel);
            pincel.setShader(aNegro);
            c.drawRect(0, 0, ancho, alto, pincel);
            pincel.setShader(arcoiris);
            c.drawRect(x, 0, getWidth(), alto, pincel);

            pincel.setShader(null);
            pincel.setStyle(Paint.Style.STROKE);
            pincel.setStrokeWidth(5);
            pincel.setColor(Color.WHITE);
            c.drawCircle(hsv[1] * ancho, (1 - hsv[2]) * alto, 16, pincel);
            float y = hsv[0] / 360f * alto;
            c.drawRect(x - 3, y - 7, getWidth(), y + 7, pincel);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                enTono = e.getX() > cuadro();
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            float x = Math.max(0, Math.min(1, e.getX() / cuadro()));
            float y = Math.max(0, Math.min(1, e.getY() / getHeight()));
            if (enTono) {
                hsv[0] = y * 359f;
                // si el color era gris o negro, se le da viveza
                if (hsv[1] < 0.1f) hsv[1] = 1;
                if (hsv[2] < 0.2f) hsv[2] = 1;
            } else {
                hsv[1] = x;
                hsv[2] = 1 - y;
            }
            invalidate();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                removeCallbacks(avisar);
                avisar.run();
            } else if (!pendiente) {
                pendiente = true;
                postDelayed(avisar, 40);
            }
            return true;
        }
    }
}
