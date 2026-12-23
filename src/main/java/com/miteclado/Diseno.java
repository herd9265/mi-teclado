package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class Diseno {

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    static void aplicar(Context c, TextView t, GradientDrawable forma) {
        int color = datos(c).getInt("color", 0);
        int tipo = datos(c).getInt("forma", 0);
        float d = c.getResources().getDisplayMetrics().density;
        int[] rellenos = {0x66000000, 0x00000000, 0x33FFFFFF,
            0x99000000, 0x99000000, 0xEEFFFFFF};
        float[] radios = {8, 0, 30};

        forma.setColor(rellenos[color]);
        forma.setCornerRadius(radios[tipo] * d);
        if (color == 3) forma.setStroke(Math.round(2 * d), 0xFFFF1744);
        if (color == 4) forma.setStroke(Math.round(2 * d), 0xFF00B0FF);
        if (color == 5) t.setTextColor(0xFF000000);
    }

    static void botones(Activity a, LinearLayout pantalla) {
        boton(a, pantalla, "Color de teclas", "color", new String[] {
            "Oscuro", "Sin fondo", "Cristal",
            "Neón rojo", "Neón azul", "Blanco"});
        boton(a, pantalla, "Forma de teclas", "forma", new String[] {
            "Redondeadas", "Cuadradas", "Píldora"});
    }

    private static void boton(Activity a, LinearLayout pantalla,
            String titulo, String clave, String[] opciones) {
        Button b = new Button(a);
        b.setText(titulo);
        b.setOnClickListener(v -> new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setItems(opciones, (dialogo, i) ->
                datos(a).edit().putInt(clave, i).apply())
            .show());
        pantalla.addView(b);
    }
}
