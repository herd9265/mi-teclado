package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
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
        TextView codigo = new TextView(a);
        codigo.setGravity(Gravity.CENTER);
        codigo.setPadding(0, m / 2, 0, m / 2);
        Paleta paleta = new Paleta(a, inicial, color -> {
            mostrar(codigo, color);
            libre.accept(color);
        });
        mostrar(codigo, inicial);
        derecha.addView(paleta, Math.round(180 * dp), Math.round(200 * dp));
        derecha.addView(codigo, -1, -2);
        todo.addView(derecha);

        AlertDialog dialogo = new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setView(todo)
            .setPositiveButton("Listo", null)
            .create();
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

    private static void mostrar(TextView t, int color) {
        t.setText(String.format("#%06X", color & 0xFFFFFF));
        t.setBackgroundColor(color | 0xFF000000);
        t.setTextColor(Color.luminance(color) > 0.4f
            ? 0xFF000000 : 0xFFFFFFFF);
    }

    static class Paleta extends View {

        private final float[] hsv = new float[3];
        private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final IntConsumer alCambiar;
        private boolean enTono;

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
            int puro = Color.HSVToColor(new float[] {hsv[0], 1, 1});
            pincel.setStyle(Paint.Style.FILL);
            pincel.setShader(new LinearGradient(0, 0, ancho, 0,
                Color.WHITE, puro, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, ancho, alto, pincel);
            pincel.setShader(new LinearGradient(0, 0, 0, alto,
                0x00000000, Color.BLACK, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, ancho, alto, pincel);

            float x = getWidth() * 0.88f;
            int[] tonos = new int[7];
            for (int i = 0; i < 7; i++) {
                tonos[i] = Color.HSVToColor(new float[] {i * 60 % 360, 1, 1});
            }
            pincel.setShader(new LinearGradient(0, 0, 0, alto,
                tonos, null, Shader.TileMode.CLAMP));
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
            alCambiar.accept(Color.HSVToColor(hsv));
            return true;
        }
    }
}
