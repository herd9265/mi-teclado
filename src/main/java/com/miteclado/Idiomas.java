package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;

public class Idiomas {

    // código, nombre, letras con acento (letra normal seguida de especial)
    private static final String[][] TODOS = {
        {"es", "Español", "aáeéiíoóuú"},
        {"en", "Inglés", ""},
        {"pt_br", "Portugués", "aãeéiíoóuúcç"},
        {"fr", "Francés", "aàeéiîoôuùcç"},
        {"it", "Italiano", "aàeèiìoòuù"},
        {"de", "Alemán", "aäoöuüsß"},
        {"nl", "Neerlandés", "eëiï"},
        {"ca", "Catalán", "aàeèiíoòuúcç"},
        {"sv", "Sueco", "aåoöeä"},
        {"no", "Noruego", "aåoøeæ"},
        {"da", "Danés", "aåoøeæ"},
        {"fi", "Finés", "aäoö"},
        {"pl", "Polaco", "aącćeęlłnńoósśzż"},
        {"cs", "Checo", "aácčeěiírřsšzž"},
        {"ro", "Rumano", "aăsștțiî"},
        {"hu", "Húngaro", "aáeéiíoóuú"},
        {"tr", "Turco", "cçgğiıoösşuü"},
        {"id", "Indonesio", ""}};

    static boolean anadiendo = false;

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    static String actual(Context c) {
        return datos(c).getString("idioma", "es");
    }

    static ArrayList<String> activos(Context c) {
        return new ArrayList<>(Arrays.asList(
            datos(c).getString("idiomas", "es").split(",")));
    }

    private static String[] buscar(String codigo) {
        for (String[] i : TODOS) {
            if (i[0].equals(codigo)) return i;
        }
        return TODOS[0];
    }

    static String especial(Context c, String letra) {
        String pares = buscar(actual(c))[2];
        for (int i = 0; i + 1 < pares.length(); i += 2) {
            if (letra.equals(pares.substring(i, i + 1))) {
                return pares.substring(i + 1, i + 2);
            }
        }
        return null;
    }

    static void siguiente(Context c) {
        ArrayList<String> a = activos(c);
        String n = a.get((a.indexOf(actual(c)) + 1) % a.size());
        datos(c).edit().putString("idioma", n).apply();
    }

    private static TextView texto(Activity a, String s, int tam, int color) {
        TextView t = new TextView(a);
        int p = Math.round(18 * a.getResources().getDisplayMetrics().density);
        t.setText(s);
        t.setTextSize(tam);
        t.setTextColor(color);
        t.setPadding(p, p * 2 / 3, p, p * 2 / 3);
        return t;
    }

    private static LinearLayout renglon(Activity a, String nombre,
            String marca, int letra) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout textos = new LinearLayout(a);
        textos.setOrientation(LinearLayout.VERTICAL);
        TextView arriba = texto(a, nombre, 20, letra);
        arriba.setPadding(arriba.getPaddingLeft(), 0, 0, 0);
        TextView abajo = texto(a, "Diseño: press key", 14, 0xFF888888);
        abajo.setPadding(abajo.getPaddingLeft(), 0, 0, 0);
        textos.addView(arriba);
        textos.addView(abajo);
        r.addView(textos, new LinearLayout.LayoutParams(0, -2, 1));
        TextView senal = texto(a, "", 14, letra);
        android.graphics.drawable.Drawable d = null;
        if (marca.equals("punto")) d = punto(a);
        else if (marca.equals("listo")) {
            d = Temas.dibujo(a, R.drawable.ic_listo, 0xFF00B57A, 32);
        } else if (marca.equals("mas")) {
            d = Temas.dibujo(a, R.drawable.ic_mas, 0xFF00B57A, 32);
        }
        senal.setCompoundDrawables(d, null, null, null);
        r.addView(senal);
        int p = arriba.getPaddingLeft() / 2;
        r.setPadding(0, p, 0, p);
        return r;
    }

    private static android.graphics.drawable.Drawable punto(Activity a) {
        float dp = a.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable aro =
            new android.graphics.drawable.GradientDrawable();
        aro.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        aro.setStroke(Math.round(3 * dp), 0xFF00B57A);
        android.graphics.drawable.GradientDrawable centro =
            new android.graphics.drawable.GradientDrawable();
        centro.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        centro.setColor(0xFF00B57A);
        android.graphics.drawable.LayerDrawable capas =
            new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] {aro, centro});
        int hueco = Math.round(7 * dp);
        capas.setLayerInset(1, hueco, hueco, hueco, hueco);
        int lado = Math.round(30 * dp);
        capas.setBounds(0, 0, lado, lado);
        return capas;
    }

    static void pantalla(Activity a, LinearLayout lista, int letra,
            Runnable repintar) {
        ArrayList<String> activos = activos(a);
        if (!anadiendo) {
            for (String codigo : activos) {
                boolean este = codigo.equals(actual(a));
                LinearLayout t = renglon(a, buscar(codigo)[1],
                    este ? "punto" : "", letra);
                t.setOnClickListener(v -> {
                    datos(a).edit().putString("idioma", codigo).apply();
                    repintar.run();
                });
                t.setOnLongClickListener(v -> {
                    quitar(a, codigo, repintar);
                    return true;
                });
                lista.addView(t);
            }
            lista.addView(texto(a, "Mantén presionado para quitar uno.",
                13, letra));
            return;
        }
        EditText buscador = new EditText(a);
        buscador.setHint("Buscar idioma");
        buscador.setCompoundDrawables(
            Temas.dibujo(a, R.drawable.ic_buscar, 0xFF888888, 24),
            null, null, null);
        buscador.setCompoundDrawablePadding(24);
        android.graphics.drawable.GradientDrawable borde =
            new android.graphics.drawable.GradientDrawable();
        borde.setStroke(3, Temas.marco(a));
        borde.setCornerRadius(30);
        buscador.setBackground(borde);
        buscador.setPadding(40, 30, 40, 30);
        buscador.setSingleLine(true);
        buscador.setTextColor(letra);
        buscador.setHintTextColor(0xFF888888);
        lista.addView(buscador);
        LinearLayout resultados = new LinearLayout(a);
        resultados.setOrientation(LinearLayout.VERTICAL);
        lista.addView(resultados);
        llenar(a, resultados, "", letra);
        buscador.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int j,
                    int k) { }
            public void onTextChanged(CharSequence s, int i, int j, int k) {
                llenar(a, resultados, s.toString().toLowerCase(), letra);
            }
            public void afterTextChanged(Editable e) { }
        });
    }

    private static void llenar(Activity a, LinearLayout lista,
            String filtro, int letra) {
        lista.removeAllViews();
        for (String[] i : TODOS) {
            if (!i[1].toLowerCase().contains(filtro)) continue;
            boolean puesto = activos(a).contains(i[0]);
            LinearLayout t = renglon(a, i[1], puesto ? "listo" : "mas", letra);
            t.setOnClickListener(v -> {
                ArrayList<String> nuevos = activos(a);
                if (!nuevos.contains(i[0])) nuevos.add(i[0]);
                datos(a).edit()
                    .putString("idiomas", String.join(",", nuevos)).apply();
                llenar(a, lista, filtro, letra);
            });
            lista.addView(t);
        }
    }

    private static void quitar(Activity a, String codigo, Runnable repintar) {
        ArrayList<String> quedan = activos(a);
        if (quedan.size() < 2) return;
        new AlertDialog.Builder(a)
            .setTitle("¿Quitar " + buscar(codigo)[1] + "?")
            .setPositiveButton("Quitar", (d, w) -> {
                quedan.remove(codigo);
                SharedPreferences.Editor e = datos(a).edit()
                    .putString("idiomas", String.join(",", quedan));
                if (codigo.equals(actual(a))) {
                    e.putString("idioma", quedan.get(0));
                }
                e.apply();
                repintar.run();
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }
}
