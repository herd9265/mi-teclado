package com.miteclado;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// barra de herramientas y menú ⋯ del teclado
public class Barra {

    static final int ALTO = 40;

    private final TecladoExtras teclado;
    private final float dp;
    private LinearLayout menu, fila;
    private TextView puntos;

    Barra(TecladoExtras teclado) {
        this.teclado = teclado;
        dp = teclado.getResources().getDisplayMetrics().density;
    }

    static boolean incognito(Context c) {
        return c.getSharedPreferences("modo", 0)
            .getBoolean("incognito", false);
    }

    private int px(int v) {
        return Math.round(v * dp);
    }

    private TextView texto(String s, int tamano) {
        TextView t = new TextView(teclado);
        t.setText(s);
        t.setTextSize(tamano);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    static void pulsable(View v) {
        StateListAnimator estados = new StateListAnimator();
        estados.addState(new int[] {android.R.attr.state_pressed},
            escala(v, 0.85f, 80));
        estados.addState(new int[0], escala(v, 1f, 200));
        v.setStateListAnimator(estados);
    }

    private static ObjectAnimator escala(View v, float a, int ms) {
        return ObjectAnimator.ofPropertyValuesHolder(v,
            PropertyValuesHolder.ofFloat(View.SCALE_X, a),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, a)).setDuration(ms);
    }

    // añade la fila de herramientas encima de las sugerencias
    void montar(LinearLayout caja, Runnable portapapeles, Runnable voz) {
        View sugerencias = caja.getChildAt(0);
        LinearLayout.LayoutParams antes =
            (LinearLayout.LayoutParams) sugerencias.getLayoutParams();
        caja.removeViewAt(0);
        LinearLayout arriba = new LinearLayout(teclado);
        arriba.setOrientation(LinearLayout.VERTICAL);
        fila = new LinearLayout(teclado);
        fila.setBackgroundColor(0xFF1B1D22);
        boton("🎤", 18, voz);
        boton("📋", 18, portapapeles);
        boton("A文", 16, this::traducir);
        puntos = boton("⋯", 24, this::alternar);
        arriba.addView(fila, new LinearLayout.LayoutParams(-1, px(ALTO)));
        arriba.addView(sugerencias, antes);
        caja.addView(arriba, 0, new LinearLayout.LayoutParams(-1, -2));

        TextView flecha = texto("︿", 14);
        pulsable(flecha);
        flecha.setOnClickListener(v -> {
            boolean oculta = fila.getVisibility() == View.VISIBLE;
            cerrar();
            fila.setVisibility(oculta ? View.GONE : View.VISIBLE);
            flecha.animate().rotation(oculta ? 180 : 0).setDuration(250);
            if (!oculta) {
                fila.setAlpha(0f);
                fila.setTranslationY(px(16));
                fila.animate().alpha(1f).translationY(0).setDuration(220);
            }
        });
        ((LinearLayout) sugerencias).addView(flecha, 0,
            new LinearLayout.LayoutParams(px(40), -1));
    }

    private TextView boton(String s, int tamano, Runnable accion) {
        TextView t = texto(s, tamano);
        pulsable(t);
        t.setOnClickListener(v -> {
            if (accion != null) {
                if (!s.equals("⋯")) cerrar();
                accion.run();
            }
        });
        fila.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        return t;
    }

    private void traducir() {
        InputConnection ic = teclado.getCurrentInputConnection();
        if (ic == null) return;
        CharSequence s = ic.getSelectedText(0);
        if (s == null || s.length() == 0) s = ic.getTextBeforeCursor(1000, 0);
        if (s == null || s.toString().trim().isEmpty()) {
            avisar("Escribe o selecciona un texto para traducir");
            return;
        }
        Intent i = new Intent(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .setPackage("com.google.android.apps.translate")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, s.toString())
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            teclado.startActivity(i);
        } catch (Exception e) {
            avisar("Instala o activa el Traductor de Google");
        }
    }

    private void avisar(String s) {
        Toast.makeText(teclado, s, Toast.LENGTH_SHORT).show();
    }

    private void abrirApp(int pagina) {
        cerrar();
        teclado.startActivity(new Intent(teclado, Ajustes.class)
            .putExtra("pagina", pagina)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    View crearMenu(FrameLayout capa) {
        menu = new LinearLayout(teclado);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackgroundColor(0xFF1B1D22);
        menu.setClickable(true);
        menu.setVisibility(View.GONE);
        capa.addView(menu,
            new FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM));
        return menu;
    }

    private void llenar() {
        menu.removeAllViews();
        LinearLayout linea = null;
        String[] nombres = {"Idiomas", "Ajustes", "Temas", "Tamaño",
            "Incógnito"};
        for (int i = 0; i < nombres.length; i++) {
            if (i % 4 == 0) {
                linea = new LinearLayout(teclado);
                linea.setWeightSum(4);
                menu.addView(linea, new LinearLayout.LayoutParams(-1, -2));
            }
            View carta = carta(i, nombres[i]);
            LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(0, px(76), 1);
            p.setMargins(px(6), px(10), px(6), 0);
            linea.addView(carta, p);
            carta.setScaleX(0.6f);
            carta.setScaleY(0.6f);
            carta.setAlpha(0f);
            carta.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setStartDelay(40L * i).setDuration(280)
                .setInterpolator(new OvershootInterpolator(1.6f));
        }
    }

    private View carta(int n, String nombre) {
        LinearLayout c = new LinearLayout(teclado);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setCornerRadius(px(12));
        boolean activo = n == 4 && incognito(teclado);
        fondo.setColor(activo ? 0xFF00875C : 0xFF2A2C33);
        c.setBackground(fondo);
        if (n == 0 || n == 2 || n == 3) {
            ImageView icono = new ImageView(teclado);
            icono.setImageDrawable(new Iconos(
                n == 0 ? 0 : n == 2 ? 2 : 3, 0xFFFFFFFF, px(26)));
            c.addView(icono, px(26), px(26));
        } else {
            c.addView(texto(n == 1 ? "⚙" : "👓", 20), -2, px(30));
        }
        c.addView(texto(nombre, 12));
        pulsable(c);
        c.setOnClickListener(v -> elegir(n));
        return c;
    }

    private void elegir(int n) {
        if (n == 0) {
            abrirApp(1);
        } else if (n == 1) {
            abrirApp(0);
        } else if (n == 2) {
            abrirApp(3);
        } else if (n == 3) {
            cerrar();
            SharedPreferences.Editor e = Ajustador.datos(teclado).edit();
            Ajustador.borrar(e, "Tema");
            e.putString("ajustando", "general").apply();
        } else {
            boolean nuevo = !incognito(teclado);
            teclado.getSharedPreferences("modo", 0).edit()
                .putBoolean("incognito", nuevo).apply();
            avisar(nuevo ? "Incógnito: no aprendo palabras ni guardo copias"
                : "Incógnito desactivado");
            llenar();
        }
    }

    private void alternar() {
        if (menu.getVisibility() == View.VISIBLE) {
            cerrar();
            return;
        }
        teclado.cerrarPaneles();
        LinearLayout caja = (LinearLayout) teclado.base();
        int abajo = caja.getChildAt(1).getPaddingBottom();
        FrameLayout.LayoutParams p =
            (FrameLayout.LayoutParams) menu.getLayoutParams();
        p.height = caja.getHeight() - abajo - fila.getHeight();
        p.bottomMargin = abajo;
        menu.setLayoutParams(p);
        llenar();
        menu.setVisibility(View.VISIBLE);
        menu.setAlpha(0f);
        menu.setTranslationY(px(60));
        menu.animate().alpha(1f).translationY(0).setDuration(240)
            .withEndAction(null)
            .setInterpolator(new DecelerateInterpolator());
        puntos.setText("✕");
    }

    void cerrar() {
        if (menu == null || menu.getVisibility() != View.VISIBLE) return;
        puntos.setText("⋯");
        menu.animate().alpha(0f).translationY(px(60)).setDuration(160)
            .withEndAction(() -> menu.setVisibility(View.GONE));
    }

    void mostrarFila() {
        fila.setVisibility(View.VISIBLE);
    }

    boolean abierto() {
        return menu != null && menu.getVisibility() == View.VISIBLE;
    }
}
