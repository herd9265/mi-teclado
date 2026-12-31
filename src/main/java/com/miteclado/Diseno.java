package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class Diseno {

    private static final String[] BASE = {
        "1 2 3 4 5 6 7 8 9 0",
        "@ # $ % & - + ( ) /",
        "¿ ? ¡ ! \" ' : ;"};

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    private static String simbolo(Context c, int i) {
        return datos(c).getString("s" + i, BASE[i]);
    }

    static int animacion(Context c) {
        return datos(c).getInt("anim", 0);
    }

    static int alto(Context c) {
        int[] altos = {220, 260, 300, 340};
        return altos[datos(c).getInt("alto", 1)];
    }

    static final String[] NOMBRES = {"QWERTY (español)", "QWERTY", "AZERTY",
        "QWERTZ", "QZERTY", "Colemak", "Dvorak"};

    static final String[][] LETRAS_DE = {
        {"q w e r t y u i o p", "a s d f g h j k l ñ", "z x c v b n m"},
        {"q w e r t y u i o p", "a s d f g h j k l", "z x c v b n m"},
        {"a z e r t y u i o p", "q s d f g h j k l m", "w x c v b n '"},
        {"q w e r t z u i o p", "a s d f g h j k l", "y x c v b n m"},
        {"q z e r t y u i o p", "a s d f g h j k l m", "w x c v b n"},
        {"q w f p g j l u y '", "a r s t d h n e i o", "z x c v b k m"},
        {"' p y f g c r l", "a o e u i d h t n s", "q j k x b m w v z"}};

    static final String[] SIMBOLOS2 = {
        "£ € ¥ ¢ © ® ™ ~ ¿",
        "⇥ [ ] { } < > ^ ¡",
        "123 ` ; ÷ \\ | ¦ ¬ ⌫",
        "ABC espacio × § ¶ ° ↵"};

    static String[] filas(Context c, boolean simbolos) {
        if (simbolos) {
            return new String[] {
                simbolo(c, 0), simbolo(c, 1),
                "{&= " + simbolo(c, 2) + " ⌫",
                "ABC , espacio . ↵"};
        }
        int n = datos(c).getInt("disposicion", 0);
        String[] elegida = LETRAS_DE[n >= 0 && n < LETRAS_DE.length ? n : 0];
        String[] letras = {
            elegida[0],
            elegida[1],
            "⇧ " + elegida[2] + " ⌫",
            "123 , espacio . ↵"};
        if (!datos(c).getBoolean("numeros", false)) return letras;
        return new String[] {"1 2 3 4 5 6 7 8 9 0",
            letras[0], letras[1], letras[2], letras[3]};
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
        lista(a, pantalla, "Color de teclas", "color", new String[] {
            "Oscuro", "Sin fondo", "Cristal",
            "Neón rojo", "Neón azul", "Blanco"});
        lista(a, pantalla, "Forma de teclas", "forma", new String[] {
            "Redondeadas", "Cuadradas", "Píldora"});
        lista(a, pantalla, "Animación al pulsar", "anim", new String[] {
            "Globo", "Encoger", "Ambas"});
        lista(a, pantalla, "Tamaño del teclado", "alto", new String[] {
            "Pequeño", "Normal", "Grande", "Muy grande"});
        boton(a, pantalla, "Editar símbolos", () -> editar(a));
        boton(a, pantalla, "Poner o quitar fila de números", () ->
            datos(a).edit().putBoolean("numeros",
                !datos(a).getBoolean("numeros", false)).apply());
    }

    private static void editar(Activity a) {
        LinearLayout caja = new LinearLayout(a);
        caja.setOrientation(LinearLayout.VERTICAL);
        EditText[] campos = new EditText[3];
        for (int i = 0; i < 3; i++) {
            campos[i] = new EditText(a);
            campos[i].setText(simbolo(a, i));
            caja.addView(campos[i]);
        }
        new AlertDialog.Builder(a)
            .setTitle("Separa cada símbolo con un espacio")
            .setView(caja)
            .setPositiveButton("Guardar", (d, w) -> {
                SharedPreferences.Editor e = datos(a).edit();
                for (int i = 0; i < 3; i++) {
                    e.putString("s" + i,
                        campos[i].getText().toString().trim());
                }
                e.apply();
            })
            .setNeutralButton("Restablecer", (d, w) ->
                datos(a).edit().remove("s0").remove("s1")
                    .remove("s2").apply())
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private static void lista(Activity a, LinearLayout pantalla,
            String titulo, String clave, String[] opciones) {
        boton(a, pantalla, titulo, () -> new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setItems(opciones, (d, i) ->
                datos(a).edit().putInt(clave, i).apply())
            .show());
    }

    private static void boton(Activity a, LinearLayout pantalla,
            String titulo, Runnable accion) {
        Button b = new Button(a);
        b.setText(titulo);
        b.setOnClickListener(v -> accion.run());
        pantalla.addView(b);
    }
}
