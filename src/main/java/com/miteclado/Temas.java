package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.json.JSONArray;
import org.json.JSONObject;

public class Temas {

    private static int pestana = 0;

    // nombre, color de tecla, forma, fondo, color de borde (0 = sin borde)
    private static final Object[][] LISTOS = {
        {"Oscuro", 0, 0, 0xFF202124, 0},
        {"Claro", 5, 0, 0xFFD5D8DE, 0},
        {"Neón rojo", 3, 0, 0xFF000000, 0xFFFF1744},
        {"Neón azul", 4, 0, 0xFF000000, 0xFF00B0FF},
        {"Morado", 2, 2, 0xFF3A1C5A, 0},
        {"Bosque", 2, 0, 0xFF0E4D3A, 0}};

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    static void retocar(Context c, TextView t, GradientDrawable forma) {
        SharedPreferences d = datos(c);
        float dp = c.getResources().getDisplayMetrics().density;
        if (d.contains("opacidad") && forma.getColor() != null) {
            int color = forma.getColor().getDefaultColor();
            if ((color >>> 24) != 0) {
                int alfa = d.getInt("opacidad", 80) * 255 / 100;
                forma.setColor((color & 0x00FFFFFF) | (alfa << 24));
            }
        }
        if (d.contains("bordes")) {
            int ancho = d.getBoolean("bordes", false)
                ? Math.round(2 * dp) : 0;
            forma.setStroke(ancho, d.getInt("colorBorde", 0xFFFFFFFF));
        }
    }

    private static int px(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static TextView texto(Activity a, String s, int tam, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(tam);
        t.setTextColor(color);
        t.setPadding(px(a, 14), px(a, 12), px(a, 14), px(a, 12));
        return t;
    }

    static void pantalla(Activity a, LinearLayout lista, int letra,
            Runnable repintar, Runnable elegirImagen) {
        LinearLayout barra = new LinearLayout(a);
        String[] nombres = {"Todos", "Tuyos", "Crear"};
        for (int i = 0; i < 3; i++) {
            int n = i;
            TextView t = texto(a, nombres[i], 18,
                i == pestana ? 0xFF00B57A : letra);
            t.setGravity(Gravity.CENTER);
            if (i == pestana) {
                t.setPaintFlags(t.getPaintFlags()
                    | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            }
            t.setOnClickListener(v -> {
                pestana = n;
                repintar.run();
            });
            barra.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        lista.addView(barra);
        if (pestana == 0) listos(a, lista, letra, repintar);
        else if (pestana == 1) tuyos(a, lista, letra, repintar);
        else crear(a, lista, letra, elegirImagen);
    }

    private static void listos(Activity a, LinearLayout lista, int letra,
            Runnable repintar) {
        LinearLayout fila = null;
        for (int i = 0; i < LISTOS.length; i++) {
            Object[] t = LISTOS[i];
            if (i % 2 == 0) {
                fila = new LinearLayout(a);
                lista.addView(fila);
            }
            String id = (String) t[0];
            View carta = carta(a, id, (int) t[3], (int) t[1], null,
                id.equals(datos(a).getString("tema", "")), letra);
            carta.setOnClickListener(v -> {
                int borde = (int) t[4];
                datos(a).edit()
                    .putString("tema", id)
                    .putInt("color", (int) t[1])
                    .putInt("forma", (int) t[2])
                    .putInt("base", (int) t[3])
                    .putBoolean("bordes", borde != 0)
                    .putInt("colorBorde", borde)
                    .putBoolean("imagen", false)
                    .remove("opacidad")
                    .apply();
                repintar.run();
            });
            fila.addView(carta, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    private static View carta(Activity a, String nombre, int base,
            int color, File imagen, boolean activo, int letra) {
        LinearLayout carta = new LinearLayout(a);
        carta.setOrientation(LinearLayout.VERTICAL);
        carta.setPadding(px(a, 8), px(a, 8), px(a, 8), px(a, 8));
        android.widget.FrameLayout vista =
            new android.widget.FrameLayout(a);
        vista.setBackgroundColor(base);
        if (imagen != null && imagen.exists()) {
            ImageView foto = new ImageView(a);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            foto.setImageBitmap(
                BitmapFactory.decodeFile(imagen.getPath(), o));
            foto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            vista.addView(foto, -1, -1);
        }
        LinearLayout teclas = new LinearLayout(a);
        teclas.setOrientation(LinearLayout.VERTICAL);
        int[] rellenos = {0x99000000, 0x33FFFFFF, 0x55FFFFFF,
            0xFF552222, 0xFF223355, 0xFFFFFFFF};
        for (int f = 0; f < 3; f++) {
            LinearLayout linea = new LinearLayout(a);
            for (int k = 0; k < 7 - f; k++) {
                View tecla = new View(a);
                GradientDrawable g = new GradientDrawable();
                g.setColor(rellenos[color]);
                g.setCornerRadius(px(a, 3));
                tecla.setBackground(g);
                LinearLayout.LayoutParams p =
                    new LinearLayout.LayoutParams(0, px(a, 18), 1);
                p.setMargins(px(a, 2), px(a, 2), px(a, 2), px(a, 2));
                linea.addView(tecla, p);
            }
            teclas.addView(linea);
        }
        teclas.setGravity(Gravity.BOTTOM);
        teclas.setPadding(px(a, 4), px(a, 4), px(a, 4), px(a, 4));
        vista.addView(teclas, -1, -1);
        carta.addView(vista, new LinearLayout.LayoutParams(-1, px(a, 100)));
        carta.addView(texto(a, (activo ? "◉ " : "○ ") + nombre, 14,
            activo ? 0xFF00B57A : letra));
        return carta;
    }

    private static JSONArray guardados(Context c) {
        try {
            return new JSONArray(c.getSharedPreferences("temas", 0)
                .getString("lista", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static void copiar(File de, File a) throws Exception {
        Files.copy(de.toPath(), a.toPath(),
            StandardCopyOption.REPLACE_EXISTING);
    }

    private static void guardar(Activity a) {
        try {
            SharedPreferences d = datos(a);
            JSONArray lista = guardados(a);
            String id = "tema_" + System.currentTimeMillis();
            boolean imagen = d.getBoolean("imagen", true)
                && new File(a.getFilesDir(), "fondo").exists();
            if (imagen) {
                copiar(new File(a.getFilesDir(), "fondo"),
                    new File(a.getFilesDir(), id));
            }
            JSONObject t = new JSONObject();
            t.put("id", id);
            t.put("imagen", imagen);
            for (String k : new String[] {"color", "forma", "base",
                    "bordes", "colorBorde", "opacidad", "alto", "largos"}) {
                Object v = d.getAll().get(k);
                if (v != null) t.put(k, v);
            }
            lista.put(t);
            a.getSharedPreferences("temas", 0).edit()
                .putString("lista", lista.toString()).apply();
            d.edit().putString("tema", id).apply();
            Toast.makeText(a, "Guardado en Tuyos",
                Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(a, "No se pudo guardar",
                Toast.LENGTH_SHORT).show();
        }
    }

    private static void usar(Activity a, JSONObject t) {
        try {
            String id = t.getString("id");
            boolean imagen = t.getBoolean("imagen");
            if (imagen) {
                copiar(new File(a.getFilesDir(), id),
                    new File(a.getFilesDir(), "fondo"));
            }
            SharedPreferences.Editor e = datos(a).edit();
            e.putString("tema", id).putBoolean("imagen", imagen);
            for (String k : new String[] {"color", "forma", "base",
                    "colorBorde", "opacidad", "alto"}) {
                if (t.has(k)) e.putInt(k, t.getInt(k));
                else e.remove(k);
            }
            for (String k : new String[] {"bordes", "largos"}) {
                if (t.has(k)) e.putBoolean(k, t.getBoolean(k));
                else e.remove(k);
            }
            e.putLong("version", System.currentTimeMillis()).apply();
        } catch (Exception e) {
            Toast.makeText(a, "No se pudo aplicar",
                Toast.LENGTH_SHORT).show();
        }
    }

    private static void tuyos(Activity a, LinearLayout lista, int letra,
            Runnable repintar) {
        JSONArray todos = guardados(a);
        if (todos.length() == 0) {
            lista.addView(texto(a, "Aún no tienes temas. Ve a Crear y "
                + "toca Guardar tema.", 16, letra));
            return;
        }
        lista.addView(texto(a, "Mantén presionado un tema para borrarlo.",
            13, letra));
        LinearLayout fila = null;
        for (int i = 0; i < todos.length(); i++) {
            JSONObject t = todos.optJSONObject(i);
            if (i % 2 == 0) {
                fila = new LinearLayout(a);
                lista.addView(fila);
            }
            String id = t.optString("id");
            File foto = t.optBoolean("imagen")
                ? new File(a.getFilesDir(), id) : null;
            View carta = carta(a, "Mi tema " + (i + 1),
                t.optInt("base", 0xFF202124), t.optInt("color", 0), foto,
                id.equals(datos(a).getString("tema", "")), letra);
            int n = i;
            carta.setOnClickListener(v -> {
                usar(a, t);
                repintar.run();
            });
            carta.setOnLongClickListener(v -> {
                new AlertDialog.Builder(a)
                    .setTitle("¿Borrar este tema?")
                    .setPositiveButton("Borrar", (d, w) -> {
                        todos.remove(n);
                        new File(a.getFilesDir(), id).delete();
                        a.getSharedPreferences("temas", 0).edit()
                            .putString("lista", todos.toString()).apply();
                        repintar.run();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
                return true;
            });
            fila.addView(carta, new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (todos.length() % 2 == 1) {
            fila.addView(new View(a),
                new LinearLayout.LayoutParams(0, 1, 1));
        }
    }

    private static void opcion(Activity a, LinearLayout lista, String s,
            int letra, Runnable accion) {
        TextView t = texto(a, s, 17, letra);
        t.setOnClickListener(v -> accion.run());
        lista.addView(t);
    }

    private static void interruptor(Activity a, LinearLayout lista,
            String nombre, String clave, boolean inicial, int letra) {
        Switch s = new Switch(a);
        s.setText(nombre);
        s.setTextSize(17);
        s.setTextColor(letra);
        s.setPadding(px(a, 14), px(a, 10), px(a, 14), px(a, 10));
        s.setChecked(datos(a).getBoolean(clave, inicial));
        s.setOnCheckedChangeListener((v, si) ->
            datos(a).edit().putBoolean(clave, si).apply());
        lista.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }

    private static void elegir(Activity a, String titulo, String[] nombres,
            int[] valores, String clave) {
        new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setItems(nombres, (d, i) ->
                datos(a).edit().putInt(clave, valores[i]).apply())
            .show();
    }

    private static void crear(Activity a, LinearLayout lista, int letra,
            Runnable elegirImagen) {
        opcion(a, lista, "🖼  Agregar imagen o GIF", letra, elegirImagen);
        opcion(a, lista, "Quitar imagen", letra, () ->
            datos(a).edit().putBoolean("imagen", false).apply());
        opcion(a, lista, "Color de fondo", letra, () ->
            elegir(a, "Color de fondo",
                new String[] {"Gris", "Negro", "Claro", "Morado",
                    "Verde", "Azul"},
                new int[] {0xFF202124, 0xFF000000, 0xFFD5D8DE, 0xFF3A1C5A,
                    0xFF0E4D3A, 0xFF10294D}, "base"));
        interruptor(a, lista, "Agregar bordes", "bordes", false, letra);
        opcion(a, lista, "✏️  Color del borde", letra, () ->
            elegir(a, "Color del borde",
                new String[] {"Blanco", "Rojo", "Azul", "Verde", "Morado",
                    "Amarillo"},
                new int[] {0xFFFFFFFF, 0xFFFF1744, 0xFF00B0FF, 0xFF00E676,
                    0xFFD500F9, 0xFFFFEA00}, "colorBorde"));
        interruptor(a, lista, "Símbolos", "largos", true, letra);

        LinearLayout temporal = new LinearLayout(a);
        Diseno.botones(a, temporal);
        String[] nombres = {"Color de teclas", "Forma de teclas",
            "Animación al pulsar", "Tamaño"};
        for (int i = 0; i < nombres.length; i++) {
            Button original = (Button) temporal.getChildAt(i);
            opcion(a, lista, nombres[i], letra, original::performClick);
        }

        int actual = datos(a).getInt("opacidad", 80);
        TextView t = texto(a, "Opacidad: " + actual + "%", 17, letra);
        lista.addView(t);
        SeekBar barra = new SeekBar(a);
        barra.setMax(100);
        barra.setProgress(actual);
        barra.setPadding(px(a, 24), px(a, 8), px(a, 24), px(a, 16));
        barra.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                t.setText("Opacidad: " + p + "%");
                datos(a).edit().putInt("opacidad", p).apply();
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        lista.addView(barra, new LinearLayout.LayoutParams(-1, -2));

        Button listo = new Button(a);
        listo.setText("✓  Guardar tema");
        listo.setOnClickListener(v -> guardar(a));
        lista.addView(listo);
        lista.setPadding(0, 0, 0, px(a, 90));
    }
}
