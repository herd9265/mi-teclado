package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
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

    static int pestana = 0;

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
        if (d.contains("colorTecla")) {
            int elegido = d.getInt("colorTecla", 0) & 0x00FFFFFF;
            forma.setColor(elegido | 0xCC000000);
            t.setTextColor(android.graphics.Color.luminance(
                elegido | 0xFF000000) > 0.4f ? 0xFF000000 : 0xFFFFFFFF);
        }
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
        if (d.contains("colorTexto")) {
            t.setTextColor(d.getInt("colorTexto", 0xFFFFFFFF));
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

    static boolean nuevo = false;
    static Runnable edicionLibre;
    private static java.util.function.IntConsumer irA;
    private static final java.util.ArrayList<String> ids =
        new java.util.ArrayList<>();
    private static final java.util.ArrayList<View> puntos =
        new java.util.ArrayList<>();

    // al entrar a Temas siempre se empieza en Todos
    static void reiniciar(Activity a) {
        if (nuevo) {
            nuevo = false;
            cancelar(a);
        }
        pestana = 0;
        pestanaAnterior = -1;
    }

    static void deslizar(int paso) {
        if (irA != null) irA.accept(pestana + paso);
    }

    private static void registrar(String id, View carta) {
        ids.add(id);
        puntos.add(carta.findViewWithTag("radio"));
    }

    // mueve la marca al tema elegido sin redibujar la pantalla
    private static void marcar(Activity a, View carta, String id,
            int letra) {
        for (int i = 0; i < ids.size(); i++) {
            View punto = puntos.get(i);
            boolean activo = ids.get(i).equals(id);
            punto.setBackground(circulo(a, activo, letra));
            if (activo) {
                punto.setScaleX(0.2f);
                punto.setScaleY(0.2f);
                punto.animate().scaleX(1f).scaleY(1f).setDuration(380)
                    .setInterpolator(
                        new android.view.animation.OvershootInterpolator(3));
            }
        }
        View vista = ((android.view.ViewGroup) carta).getChildAt(0);
        vista.setScaleX(1.15f);
        vista.setScaleY(1.15f);
        vista.animate().scaleX(1f).scaleY(1f).setDuration(420)
            .setInterpolator(
                new android.view.animation.DecelerateInterpolator());
    }
    // todo lo que cambie el editor va aquí: así se descarta si no se guarda
    private static final String[] DEL_EDITOR = {"anim", "color", "forma", "base",
        "bordes", "colorBorde", "colorTecla", "opacidad", "opacidadImagen",
        "alto",
        "largos", "imagen", "tema", "rgbBorde", "rgbTecla", "rgbTexto", "textoTam", "fuente", "colorTexto", "altoLibreTema",
        "margenIzqTema", "margenDerTema", "margenAbajoTema"};

    // deja el editor como nuevo y recuerda lo que había
    private static void empezar(Activity a) {
        editando = null;
        // la copia se guarda en disco: sobrevive a un cierre forzado
        SharedPreferences.Editor previo = previo(a).edit().clear();
        java.util.Map<String, ?> actual = datos(a).getAll();
        for (String k : DEL_EDITOR) {
            Object v = actual.get(k);
            if (v instanceof Integer) previo.putInt(k, (Integer) v);
            else if (v instanceof Boolean) previo.putBoolean(k, (Boolean) v);
            else if (v instanceof String) previo.putString(k, (String) v);
        }
        File foto = new File(a.getFilesDir(), "fondo");
        previo.putBoolean("habiaFondo", foto.exists());
        previo.putBoolean("activo", true).commit();
        File copia = new File(a.getFilesDir(), "fondo_anterior");
        try {
            if (foto.exists()) copiar(foto, copia);
            else copia.delete();
        } catch (Exception e) {
            copia.delete();
        }
        SharedPreferences.Editor e = datos(a).edit();
        for (String k : DEL_EDITOR) {
            if (!k.equals("anim")) e.remove(k); // es un ajuste general
        }
        e.putBoolean("imagen", false).apply();
    }

    // si se sale sin guardar, vuelve el diseño que estaba puesto
    static void cancelar(Context a) {
        editando = null;
        if (!previo(a).getBoolean("activo", false)) return;
        java.util.Map<String, ?> anterior = previo(a).getAll();
        File copia = new File(a.getFilesDir(), "fondo_anterior");
        try {
            if (copia.exists()) {
                copiar(copia, new File(a.getFilesDir(), "fondo"));
            } else if (!previo(a).getBoolean("habiaFondo", true)) {
                new File(a.getFilesDir(), "fondo").delete();
            }
        } catch (Exception e) {
            Toast.makeText(a, "No se pudo recuperar la imagen",
                Toast.LENGTH_SHORT).show();
        }
        SharedPreferences.Editor e = datos(a).edit();
        for (String k : DEL_EDITOR) {
            Object v = anterior.get(k);
            if (v instanceof Integer) e.putInt(k, (Integer) v);
            else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
            else if (v instanceof String) e.putString(k, (String) v);
            else e.remove(k);
        }
        e.putLong("version", System.currentTimeMillis()).apply();
        previo(a).edit().clear().apply();
    }

    private static SharedPreferences previo(Context c) {
        return c.getSharedPreferences("editor_previo", 0);
    }

    // si la app se cerró a la fuerza mientras se editaba, lo deshace
    static void recuperar(Context c) {
        if (!nuevo) cancelar(c);
    }

    static Drawable dibujo(Context c, int id, int color, int tamano) {
        Drawable d = c.getDrawable(id).mutate();
        d.setTint(color);
        d.setBounds(0, 0, px(c, tamano), px(c, tamano));
        return d;
    }

    static void pantalla(Activity a, LinearLayout lista, int letra,
            Runnable repintar, Runnable elegirImagen) {
        if (nuevo) {
            editor(a, lista, letra, elegirImagen);
            return;
        }
        ids.clear();
        puntos.clear();
        irA = n -> {
            if (n == pestana || n < 0 || n > 2) return;
            int lado = n > pestana ? 1 : -1;
            pestana = n;
            lista.removeAllViews();
            pantalla(a, lista, letra, repintar, elegirImagen);
            for (int k = 1; k < lista.getChildCount(); k++) {
                View parte = lista.getChildAt(k);
                parte.setAlpha(0f);
                parte.setTranslationX(lado * px(a, 90));
                parte.animate().alpha(1f).translationX(0f)
                    .setDuration(280).setInterpolator(
                        new android.view.animation.DecelerateInterpolator());
            }
        };
        LinearLayout marcoBarra = caja(a, lista);
        marcoBarra.setOrientation(LinearLayout.VERTICAL);
        LinearLayout barra = new LinearLayout(a);
        marcoBarra.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        String[] nombres = {"Todos", "Tuyos", "Crear"};
        for (int i = 0; i < 3; i++) {
            int n = i;
            TextView t = texto(a, nombres[i], 19,
                i == pestana ? 0xFF00B57A : letra);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> irA.accept(n));
            barra.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        linea(a, marcoBarra);
        if (pestana == 2) {
            LinearLayout inicio = caja(a, lista);
            inicio.setOrientation(LinearLayout.VERTICAL);
            inicio.setGravity(Gravity.CENTER);
            inicio.setPadding(0, px(a, 16), 0, px(a, 12));
            Button iniciar = new Button(a);
            iniciar.setText("Iniciar");
            iniciar.setAllCaps(false);
            iniciar.setTextColor(0xFFFFFFFF);
            iniciar.setBackground(fondo(a, 0xFF00B57A, 0));
            iniciar.setOnClickListener(v -> {
                empezar(a);
                nuevo = true;
                repintar.run();
            });
            inicio.addView(iniciar, px(a, 140), px(a, 44));
        }
        if (pestana == 0) {
            listos(a, cuadricula(a, lista), letra, repintar, true);
        } else if (pestana == 1) {
            seccion(a, lista, "Descargados", letra);
            if (descargados(a).isEmpty()) {
                lista.addView(texto(a, "Aún no has descargado temas. Ve a "
                    + "Todos y toca uno.", 14, letra));
            } else {
                LinearLayout bajados = cuadricula(a, lista);
                listos(a, bajados, letra, repintar, false);
                completar(a, bajados);
            }
            seccion(a, lista, "Creados", letra);
            if (guardados(a).length() == 0) {
                lista.addView(texto(a, "Aún no has creado temas. Ve a "
                    + "Crear y toca Iniciar.", 14, letra));
            } else {
                LinearLayout creados = cuadricula(a, lista);
                tuyos(a, creados, letra, repintar);
                completar(a, creados);
            }
        } else {
            LinearLayout creados = cuadricula(a, lista);
            tuyos(a, creados, letra, repintar);
            completar(a, creados);
        }
        lista.setPadding(0, 0, 0, px(a, 90));
    }

    private static LinearLayout cuadricula(Activity a, LinearLayout lista) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(px(a, 9), 0, px(a, 9), 0);
        lista.addView(c);
        return c;
    }

    // si queda una tarjeta sola, deja libre la otra mitad
    private static void completar(Activity a, LinearLayout cuadricula) {
        int filas = cuadricula.getChildCount();
        if (filas > 0 && ((LinearLayout) cuadricula.getChildAt(filas - 1))
                .getChildCount() == 1) {
            poner(a, cuadricula, new View(a));
        }
    }

    private static void seccion(Activity a, LinearLayout lista,
            String nombre, int letra) {
        TextView t = texto(a, nombre, 17, letra);
        t.setTypeface(android.graphics.Typeface.create(
            "sans-serif-medium", android.graphics.Typeface.NORMAL));
        lista.addView(t);
    }

    private static GradientDrawable fondo(Context c, int relleno, int borde) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(relleno);
        g.setCornerRadius(px(c, 8));
        if (borde != 0) g.setStroke(px(c, 1), borde);
        return g;
    }

    private static LinearLayout caja(Activity a, LinearLayout lista) {
        LinearLayout c = new LinearLayout(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(fondo(a, 0, marco(a)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(px(a, 14), px(a, 8), px(a, 14), px(a, 4));
        lista.addView(c, p);
        return c;
    }

    private static int pestanaAnterior = -1;

    private static void linea(Activity a, LinearLayout marcoBarra) {
        LinearLayout carril = new LinearLayout(a);
        carril.setWeightSum(3);
        LinearLayout hueco = new LinearLayout(a);
        hueco.setGravity(Gravity.CENTER);
        View raya = new View(a);
        raya.setBackground(fondo(a, 0xFF00B57A, 0));
        hueco.addView(raya, px(a, 56), px(a, 4));
        carril.addView(hueco, new LinearLayout.LayoutParams(0, -2, 1));
        marcoBarra.addView(carril, new LinearLayout.LayoutParams(-1, -2));
        int desde = pestanaAnterior < 0 ? pestana : pestanaAnterior;
        int hasta = pestana;
        pestanaAnterior = pestana;
        // se coloca antes de dibujar, para que no destelle en "Todos"
        hueco.getViewTreeObserver().addOnPreDrawListener(
                new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                hueco.getViewTreeObserver().removeOnPreDrawListener(this);
                hueco.setTranslationX(desde * hueco.getWidth());
                hueco.animate().translationX(hasta * hueco.getWidth())
                    .setDuration(260).setInterpolator(
                        new android.view.animation.DecelerateInterpolator());
                return true;
            }
        });
    }

    private static void poner(Activity a, LinearLayout cuadricula,
            View carta) {
        int n = cuadricula.getChildCount();
        LinearLayout fila = n == 0
            ? null : (LinearLayout) cuadricula.getChildAt(n - 1);
        if (fila == null || fila.getChildCount() == 2) {
            fila = new LinearLayout(a);
            cuadricula.addView(fila);
        }
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(0, -2, 1);
        int m = px(a, 5);
        p.setMargins(m, m, m, m);
        fila.addView(carta, p);
    }

    private static java.util.List<String> descargados(Context c) {
        String s = c.getSharedPreferences("temas", 0)
            .getString("descargados", "");
        return new java.util.ArrayList<>(s.isEmpty()
            ? java.util.Collections.<String>emptyList()
            : java.util.Arrays.asList(s.split(",")));
    }

    private static void guardarDescargados(Context c,
            java.util.List<String> nombres) {
        c.getSharedPreferences("temas", 0).edit()
            .putString("descargados", String.join(",", nombres)).apply();
    }

    // en Todos la tarjeta muestra descargar, o listo si ya se bajó
    private static void tienda(Activity a, View carta, String id) {
        View icono = carta.findViewWithTag("radio");
        icono.getLayoutParams().width = px(a, 30);
        icono.getLayoutParams().height = px(a, 30);
        boolean bajado = descargados(a).contains(id);
        icono.setBackground(bajado
            ? dibujo(a, R.drawable.ic_listo, 0xFF00B57A, 30)
            : new Iconos(6, 0xFF00B57A, px(a, 30)));
        carta.setOnClickListener(v -> {
            java.util.List<String> nombres = descargados(a);
            if (nombres.contains(id)) {
                Toast.makeText(a, "Ya está en Tuyos",
                    Toast.LENGTH_SHORT).show();
                return;
            }
            nombres.add(id);
            guardarDescargados(a, nombres);
            icono.setBackground(
                dibujo(a, R.drawable.ic_listo, 0xFF00B57A, 30));
            icono.setTranslationY(-px(a, 14));
            icono.setAlpha(0f);
            icono.animate().translationY(0).alpha(1f).setDuration(350)
                .setInterpolator(
                    new android.view.animation.OvershootInterpolator(2));
            Toast.makeText(a, id + " descargado en Tuyos",
                Toast.LENGTH_SHORT).show();
        });
    }

    private static void listos(Activity a, LinearLayout lista, int letra,
            Runnable repintar, boolean enTienda) {
        for (int i = 0; i < LISTOS.length; i++) {
            Object[] t = LISTOS[i];
            String id = (String) t[0];
            if (!enTienda && !descargados(a).contains(id)) continue;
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
                    .remove("opacidadImagen")
                    .remove("colorTecla")
                    .remove("rgbBorde").remove("rgbTecla").remove("rgbTexto")
                    .remove("textoTam").remove("fuente")
                    .remove("colorTexto")
                    .remove("altoLibreTema").remove("margenIzqTema")
                    .remove("margenDerTema").remove("margenAbajoTema")
                    .apply();
                marcar(a, carta, id, letra);
            });
            if (enTienda) {
                tienda(a, carta, id);
            } else {
                registrar(id, carta);
                carta.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(a)
                        .setTitle("¿Quitar " + id + " de Tuyos?")
                        .setPositiveButton("Quitar", (d, w) -> {
                            java.util.List<String> nombres = descargados(a);
                            nombres.remove(id);
                            guardarDescargados(a, nombres);
                            repintar.run();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
                    return true;
                });
            }
            poner(a, lista, carta);
        }
    }

    private static View carta(Activity a, String nombre, int base,
            int color, File imagen, boolean activo, int letra) {
        LinearLayout carta = new LinearLayout(a);
        carta.setOrientation(LinearLayout.VERTICAL);
        android.widget.FrameLayout vista =
            new android.widget.FrameLayout(a);
        vista.setBackgroundColor(base);
        if (imagen != null && imagen.exists()) {
            ImageView foto = new ImageView(a);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            android.graphics.Bitmap mapa =
                BitmapFactory.decodeFile(imagen.getPath(), o);
            foto.setImageBitmap(
                mapa != null ? mapa : FondoVideo.cuadro(imagen));
            foto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            vista.addView(foto, -1, -1);
        }
        if (imagen == null || !imagen.exists()) {
            vista.addView(teclasDe(a, color), -1, -1);
        }
        carta.addView(vista, new LinearLayout.LayoutParams(-1, px(a, 125)));
        LinearLayout pie = new LinearLayout(a);
        pie.setGravity(Gravity.CENTER_VERTICAL);
        pie.setPadding(0, 0, px(a, 12), 0);
        TextView etiqueta = texto(a, nombre, 14, letra);
        etiqueta.setSingleLine(true);
        pie.addView(etiqueta, new LinearLayout.LayoutParams(0, -2, 1));
        View radio = new View(a);
        radio.setTag("radio");
        radio.setBackground(circulo(a, activo, letra));
        pie.addView(radio, px(a, 22), px(a, 22));
        carta.addView(pie, new LinearLayout.LayoutParams(-1, px(a, 44)));
        carta.setBackground(fondo(a, marco(a) == 0xFF3A3A3A
            ? 0xFF2A2A2A : 0xFFEEEEEE, 0));
        ((GradientDrawable) carta.getBackground())
            .setCornerRadius(px(a, 12));
        carta.setClipToOutline(true);
        return carta;
    }

    private static View teclasDe(Activity a, int color) {
        LinearLayout teclas = new LinearLayout(a);
        teclas.setOrientation(LinearLayout.VERTICAL);
        int[] rellenos = {0x99000000, 0x33FFFFFF, 0x55FFFFFF,
            0xFF552222, 0xFF223355, 0xFFFFFFFF};
        for (int f = 0; f < 3; f++) {
            LinearLayout linea = new LinearLayout(a);
            for (int k = 0; k < 7 - f; k++) {
                View tecla = new View(a);
                GradientDrawable g = new GradientDrawable();
                g.setColor(color >= 0 && color < rellenos.length
                    ? rellenos[color] : color);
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
        return teclas;
    }

    private static Drawable circulo(Context c, boolean activo, int letra) {
        GradientDrawable aro = new GradientDrawable();
        aro.setShape(GradientDrawable.OVAL);
        aro.setStroke(px(c, 2), activo ? 0xFF00B57A : letra);
        if (!activo) return aro;
        GradientDrawable punto = new GradientDrawable();
        punto.setShape(GradientDrawable.OVAL);
        punto.setColor(0xFF00B57A);
        android.graphics.drawable.LayerDrawable capas =
            new android.graphics.drawable.LayerDrawable(
                new Drawable[] {aro, punto});
        int hueco = px(c, 5);
        capas.setLayerInset(1, hueco, hueco, hueco, hueco);
        return capas;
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

    static void guardar(Activity a) {
        try {
            SharedPreferences d = datos(a);
            JSONArray lista = guardados(a);
            // al editar se reemplaza el mismo tema
            String id = editando != null ? editando
                : "tema_" + System.currentTimeMillis();
            boolean imagen = d.getBoolean("imagen", true)
                && new File(a.getFilesDir(), "fondo").exists();
            if (imagen) {
                copiar(new File(a.getFilesDir(), "fondo"),
                    new File(a.getFilesDir(), id));
            } else {
                new File(a.getFilesDir(), id).delete();
            }
            JSONObject t = new JSONObject();
            t.put("id", id);
            t.put("imagen", imagen);
            for (String k : new String[] {"color", "forma", "base",
                    "bordes", "colorBorde", "colorTecla", "opacidad",
                    "opacidadImagen", "alto", "largos", "textoTam", "fuente",
                    "colorTexto", "altoLibreTema", "margenIzqTema",
                    "margenDerTema", "margenAbajoTema", "rgbBorde", "rgbTecla", "rgbTexto"}) {
                Object v = d.getAll().get(k);
                if (v != null) t.put(k, v);
            }
            int puesto = lista.length();
            for (int i = 0; i < lista.length(); i++) {
                if (lista.getJSONObject(i).optString("id").equals(id)) {
                    puesto = i;
                }
            }
            lista.put(puesto, t);
            editando = null;
            a.getSharedPreferences("temas", 0).edit()
                .putString("lista", lista.toString()).apply();
            d.edit().putString("tema", id).apply();
            previo(a).edit().clear().apply();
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
                    "colorBorde", "colorTecla", "opacidad", "opacidadImagen", "alto",
                    "textoTam", "fuente", "colorTexto", "altoLibreTema",
                    "margenIzqTema", "margenDerTema", "margenAbajoTema", "rgbBorde", "rgbTecla", "rgbTexto"}) {
                if (t.has(k)) e.putInt(k, t.getInt(k));
                else e.remove(k);
            }
            for (String k : new String[] {"bordes", "largos",
                    "rgbBorde", "rgbTecla", "rgbTexto"}) {
                if (t.has(k)) e.putBoolean(k, t.getBoolean(k));
                else e.remove(k);
            }
            e.putLong("version", System.currentTimeMillis()).apply();
        } catch (Exception e) {
            Toast.makeText(a, "No se pudo aplicar",
                Toast.LENGTH_SHORT).show();
        }
    }

    static String editando; // id del tema que se está editando

    private static void tuyos(Activity a, LinearLayout lista, int letra,
            Runnable repintar) {
        JSONArray todos = guardados(a);
        for (int i = 0; i < todos.length(); i++) {
            JSONObject t = todos.optJSONObject(i);
            String id = t.optString("id");
            File foto = t.optBoolean("imagen")
                ? new File(a.getFilesDir(), id) : null;
            View carta = carta(a, "Mi tema " + (i + 1),
                t.optInt("base", 0xFF202124), t.optInt("colorTecla", t.optInt("color", 0)), foto,
                id.equals(datos(a).getString("tema", "")), letra);
            int n = i;
            carta.setOnClickListener(v -> {
                usar(a, t);
                marcar(a, carta, id, letra);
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
            // lápiz junto al círculo: editar este tema
            ImageView lapiz = new ImageView(a);
            lapiz.setImageDrawable(dibujo(a, R.drawable.ic_lapiz, letra, 20));
            lapiz.setPadding(px(a, 6), px(a, 10), px(a, 10), px(a, 10));
            lapiz.setOnClickListener(v -> {
                empezar(a);
                usar(a, t); // el editor arranca con el diseño del tema
                editando = id;
                nuevo = true;
                repintar.run();
            });
            LinearLayout pie =
                (LinearLayout) ((LinearLayout) carta).getChildAt(1);
            pie.addView(lapiz, 1);
            registrar(id, carta);
            poner(a, lista, carta);
        }
    }

    // el menú se muestra arriba y el teclado sigue abierto
    private static void conTeclado(AlertDialog d) {
        android.view.Window w = d.getWindow();
        w.addFlags(android.view.WindowManager.LayoutParams
            .FLAG_ALT_FOCUSABLE_IM);
        w.setGravity(Gravity.TOP);
        w.clearFlags(android.view.WindowManager.LayoutParams
            .FLAG_DIM_BEHIND);
        d.show();
    }

    private static void elegir(Activity a, String titulo, String[] nombres,
            int[] valores, String clave) {
        conTeclado(new AlertDialog.Builder(a)
            .setTitle(titulo)
            .setItems(nombres, (d, i) ->
                datos(a).edit().putInt(clave, valores[i]).apply())
            .create());
    }

    private static void cambio(Activity a, LinearLayout fila,
            String clave, boolean inicial) {
        Switch s = new Switch(a);
        s.setChecked(datos(a).getBoolean(clave, inicial));
        int[][] estados = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new android.content.res.ColorStateList(estados,
            new int[] {0xFF00B57A, 0xFF999999}));
        s.setTrackTintList(new android.content.res.ColorStateList(estados,
            new int[] {0x8800B57A, 0x66999999}));
        s.setOnCheckedChangeListener((v, si) ->
            datos(a).edit().putBoolean(clave, si).apply());
        s.setPadding(0, 0, px(a, 12), 0);
        fila.addView(s);
    }

    private static TextView renglon(Activity a, LinearLayout lista,
            String nombre, int letra, LinearLayout[] salida) {
        LinearLayout fila = caja(a, lista);
        TextView t = texto(a, nombre, 17, letra);
        fila.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        salida[0] = fila;
        return t;
    }

    private static void abrir(Activity a, TextView flecha,
            AlertDialog menu) {
        flecha.setCompoundDrawables(
            dibujo(a, R.drawable.ic_arriba, 0xFF00B57A, 26),
            null, null, null);
        menu.setOnDismissListener(d -> flecha.setCompoundDrawables(
            dibujo(a, R.drawable.ic_abajo,
                flecha.getCurrentTextColor(), 26), null, null, null));
        conTeclado(menu);
    }

    private static TextView flecha(Activity a, int letra) {
        TextView t = texto(a, "", 17, letra);
        t.setCompoundDrawables(
            dibujo(a, R.drawable.ic_abajo, letra, 26), null, null, null);
        return t;
    }

    private static AlertDialog masOpciones(Activity a) {
        String[] nombres = {"Color de teclas", "Forma de teclas",
            "Animación al pulsar", "Color de fondo", "Quitar imagen"};
        return new AlertDialog.Builder(a)
            .setTitle("Más opciones")
            .setItems(nombres, (d, i) -> {
                if (i == 0) {
                    coloresDeTecla(a);
                } else if (i == 1) {
                    elegir(a, "Forma de teclas", new String[] {"Redondeadas",
                        "Cuadradas", "Píldora"}, new int[] {0, 1, 2}, "forma");
                } else if (i == 2) {
                    elegir(a, "Animación al pulsar", new String[] {"Globo",
                        "Encoger", "Ambas"}, new int[] {0, 1, 2}, "anim");
                } else if (i == 3) {
                    elegir(a, "Color de fondo",
                        new String[] {"Gris", "Negro", "Claro", "Morado",
                            "Verde", "Azul"},
                        new int[] {0xFF202124, 0xFF000000, 0xFFD5D8DE,
                            0xFF3A1C5A, 0xFF0E4D3A, 0xFF10294D}, "base");
                } else {
                    datos(a).edit().putBoolean("imagen", false).apply();
                }
            })
            .create();
    }

    private static final String[] FUENTES = {"Normal", "Delgada",
        "Negrita", "Condensada", "Serif", "Máquina", "Cursiva", "Informal"};

    static android.graphics.Typeface fuente(Context c) {
        return fuenteDe(datos(c).getInt("fuente", 0));
    }

    private static android.graphics.Typeface fuenteDe(int i) {
        String[] familias = {"sans-serif", "sans-serif-light", "sans-serif",
            "sans-serif-condensed", "serif", "monospace", "cursive",
            "casual"};
        return android.graphics.Typeface.create(familias[i], i == 2
            ? android.graphics.Typeface.BOLD
            : android.graphics.Typeface.NORMAL);
    }

    private static TextView etiquetaTamano;

    // cada fuente se muestra escrita con su propio estilo
    private static void elegirFuente(Activity a) {
        android.widget.ArrayAdapter<String> lista =
            new android.widget.ArrayAdapter<String>(a,
                    android.R.layout.simple_list_item_1, FUENTES) {
                @Override
                public View getView(int i, View vieja,
                        android.view.ViewGroup padre) {
                    TextView t = (TextView) super.getView(i, vieja, padre);
                    t.setTypeface(fuenteDe(i));
                    t.setTextSize(20);
                    return t;
                }
            };
        conTeclado(new AlertDialog.Builder(a)
            .setTitle("Fuente del texto")
            .setAdapter(lista, (d, i) ->
                datos(a).edit().putInt("fuente", i).apply())
            .create());
    }

    private static void elegirTamanoTexto(Activity a) {
        int[] valores = {80, 100, 118, 135};
        conTeclado(new AlertDialog.Builder(a)
            .setTitle("Tamaño del texto")
            .setItems(new String[] {"Pequeño", "Normal", "Grande",
                    "Muy grande"}, (d, i) -> {
                SharedPreferences.Editor e =
                    datos(a).edit().putInt("textoTam", valores[i]);
                // texto muy grande necesita un teclado grande
                if (valores[i] >= 135 && datos(a).getInt("alto", 1) < 2) {
                    e.putInt("alto", 2);
                    if (etiquetaTamano != null) {
                        etiquetaTamano.setText("Tamaño:  Grande");
                    }
                    Toast.makeText(a, "El teclado pasó a tamaño Grande",
                        Toast.LENGTH_SHORT).show();
                }
                e.apply();
            })
            .create());
    }

    static float escalaTexto(Context c) {
        return datos(c).getInt("textoTam", 100) / 100f;
    }

    private static AlertDialog opcionesTexto(Activity a) {
        String[] nombres = {"Tamaño del texto", "Fuente del texto",
            "Color del texto"};
        return new AlertDialog.Builder(a)
            .setTitle("Texto")
            .setItems(nombres, (d, i) -> {
                if (i == 0) {
                    elegirTamanoTexto(a);
                } else if (i == 1) {
                    elegirFuente(a);
                } else {
                    coloresDeTexto(a);
                }
            })
            .create();
    }

    private static void coloresDeTexto(Activity a) {
        int[] listos = {0xFFFFFFFF, 0xFF000000, 0xFFFF1744, 0xFF00E676,
            0xFFFFEA00};
        conRgb(a, "rgbTexto", Selector.abrir(a, "Color del texto",
            new String[] {"Automático", "Blanco", "Negro", "Rojo",
                "Verde", "Amarillo"},
            i -> {
                if (i == 0) {
                    datos(a).edit().remove("colorTexto")
                        .remove("rgbTexto").apply();
                } else {
                    datos(a).edit().remove("rgbTexto")
                        .putInt("colorTexto", listos[i - 1]).apply();
                }
            },
            datos(a).getInt("colorTexto", 0xFFFFFFFF),
            c -> datos(a).edit().remove("rgbTexto")
                .putInt("colorTexto", c).apply()))
            .show();
    }

    private static void activar(View v, boolean si) {
        v.setEnabled(si);
        v.animate().alpha(si ? 1f : 0.3f).setDuration(200);
    }

    private static void coloresDeTecla(Activity a) {
        int[] tipos = {0, 1, 2, 5};
        conRgb(a, "rgbTecla", Selector.abrir(a, "Color de teclas",
            new String[] {"Oscuro", "Sin fondo", "Cristal", "Blanco"},
            i -> datos(a).edit().remove("colorTecla").remove("rgbTecla")
                .putInt("color", tipos[i]).apply(),
            datos(a).getInt("colorTecla", 0xFFE53935),
            c -> datos(a).edit().remove("rgbTecla")
                .putInt("colorTecla", c).apply()))
            .show();
    }

    private static AlertDialog conRgb(Activity a, String clave,
            AlertDialog dialogo) {
        dialogo.setButton(AlertDialog.BUTTON_NEUTRAL, "Efecto RGB",
            (d, w) -> {
                SharedPreferences.Editor e =
                    datos(a).edit().putBoolean(clave, true);
                if (clave.equals("rgbBorde")) e.putBoolean("bordes", true);
                e.apply();
            });
        return dialogo;
    }

    private static AlertDialog coloresDeBorde(Activity a) {
        int[] listos = {0xFFFFFFFF, 0xFFFF1744, 0xFF00B0FF, 0xFF00E676,
            0xFFD500F9, 0xFFFFEA00};
        AlertDialog dialogo = Selector.abrir(a, "Color del borde",
            new String[] {"Blanco", "Rojo", "Azul", "Verde", "Morado",
                "Amarillo"},
            i -> datos(a).edit().putInt("colorBorde", listos[i])
                .remove("rgbBorde").putBoolean("bordes", true).apply(),
            datos(a).getInt("colorBorde", 0xFFFF1744),
            c -> datos(a).edit().putInt("colorBorde", c)
                .remove("rgbBorde").putBoolean("bordes", true).apply());
        conRgb(a, "rgbBorde", dialogo).show();
        return dialogo;
    }

    static void verde(SeekBar barra) {
        android.content.res.ColorStateList color =
            android.content.res.ColorStateList.valueOf(0xFF00B57A);
        barra.setProgressTintList(color);
        barra.setThumbTintList(color);
    }

    static int marco(Context c) {
        boolean oscuro = (c.getResources().getConfiguration().uiMode
            & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return oscuro ? 0xFF3A3A3A : 0xFFDDDDDD;
    }

    private static void medidor(Activity a, LinearLayout lista,
            String nombre, String clave, int inicial, int letra) {
        LinearLayout fila = new LinearLayout(a);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        lista.addView(fila);
        int actual = datos(a).getInt(clave, inicial);
        fila.addView(texto(a, "Opacidad\n" + nombre, 15, letra),
            px(a, 96), -2);
        SeekBar barra = new SeekBar(a);
        barra.setMax(100);
        barra.setProgress(actual);
        verde(barra);
        fila.addView(barra, new LinearLayout.LayoutParams(0, -2, 1));
        TextView porciento = texto(a, actual + "%", 17, letra);
        porciento.setGravity(Gravity.END);
        porciento.setSingleLine(true);
        fila.addView(porciento, px(a, 80), -2);
        barra.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                porciento.setText(p + "%");
                datos(a).edit().putInt(clave, p).apply();
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
    }

    private static void editor(Activity a, LinearLayout lista, int letra,
            Runnable elegirImagen) {
        LinearLayout imagen = caja(a, lista);
        imagen.setPadding(px(a, 12), px(a, 12), px(a, 12), px(a, 12));
        ImageView muestra = new ImageView(a);
        File foto = new File(a.getFilesDir(), "fondo");
        if (datos(a).getBoolean("imagen", true) && foto.exists()) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            android.graphics.Bitmap mapa =
                BitmapFactory.decodeFile(foto.getPath(), o);
            muestra.setImageBitmap(
                mapa != null ? mapa : FondoVideo.cuadro(foto));
            muestra.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            muestra.setImageDrawable(
                dibujo(a, R.drawable.ic_imagen, letra, 48));
            muestra.setColorFilter(letra);
        }
        imagen.addView(muestra,
            new LinearLayout.LayoutParams(0, px(a, 80), 1));
        TextView agregar = texto(a, "Agregar imagen", 16, letra);
        agregar.setCompoundDrawables(null,
            dibujo(a, R.drawable.ic_mas, letra, 40), null, null);
        agregar.setGravity(Gravity.CENTER);
        imagen.addView(agregar, new LinearLayout.LayoutParams(0, -2, 1));
        imagen.setOnClickListener(v -> elegirImagen.run());
        agregar.setOnClickListener(v -> elegirImagen.run());

        LinearLayout[] fila = new LinearLayout[1];
        renglon(a, lista, "Agregar bordes", letra, fila);
        TextView lapiz = texto(a, "", 17, letra);
        lapiz.setCompoundDrawables(
            dibujo(a, R.drawable.ic_lapiz, letra, 26), null, null, null);
        lapiz.setOnClickListener(v -> coloresDeBorde(a));
        fila[0].addView(lapiz);
        cambio(a, fila[0], "bordes", false);
        Switch bordes = (Switch) fila[0].getChildAt(
            fila[0].getChildCount() - 1);
        activar(lapiz, bordes.isChecked());
        bordes.setOnCheckedChangeListener((v, si) -> {
            datos(a).edit().putBoolean("bordes", si).apply();
            activar(lapiz, si);
        });

        LinearLayout filaBordes = (LinearLayout) bordes.getParent();
        filaBordes.setOnClickListener(v -> bordes.toggle());

        renglon(a, lista, "Símbolos", letra, fila);
        cambio(a, fila[0], "largos", true);
        Switch simbolos = (Switch) fila[0].getChildAt(
            fila[0].getChildCount() - 1);
        fila[0].setOnClickListener(v -> simbolos.toggle());

        renglon(a, lista, "Texto", letra, fila);
        TextView abrirTexto = flecha(a, letra);
        fila[0].addView(abrirTexto);
        fila[0].setOnClickListener(v ->
            abrir(a, abrirTexto, opcionesTexto(a)));

        String[] tamanos = {"Pequeño", "Normal", "Grande", "Muy grande"};
        TextView tamano = renglon(a, lista, "Tamaño:  "
            + tamanos[datos(a).getInt("alto", 1)], letra, fila);
        TextView abrirTamano = flecha(a, letra);
        fila[0].addView(abrirTamano);
        etiquetaTamano = tamano;
        fila[0].setOnClickListener(v -> {
            // con texto muy grande solo caben los tamaños grandes
            int desde = datos(a).getInt("textoTam", 100) >= 135 ? 2 : 0;
            java.util.List<String> visibles = new java.util.ArrayList<>(
                java.util.Arrays.asList(tamanos)
                    .subList(desde, tamanos.length));
            visibles.add(0, "Edición libre");
            abrir(a, abrirTamano, new AlertDialog.Builder(a)
                .setTitle("Tamaño")
                .setItems(visibles.toArray(new String[0]), (d, i) -> {
                    if (i == 0) {
                        if (edicionLibre != null) edicionLibre.run();
                        return;
                    }
                    SharedPreferences.Editor e = datos(a).edit()
                        .putInt("alto", i - 1 + desde);
                    Ajustador.borrar(e, "Tema");
                    // 0: este tema usa el tamaño elegido, no el libre
                    e.putInt("altoLibreTema", 0).apply();
                    tamano.setText("Tamaño:  " + visibles.get(i));
                })
                .create());
        });

        renglon(a, lista, "Más opciones", letra, fila);
        TextView abrirMas = flecha(a, letra);
        fila[0].addView(abrirMas);
        fila[0].setOnClickListener(v ->
            abrir(a, abrirMas, masOpciones(a)));

        medidor(a, lista, "Teclas:", "opacidad", 80, letra);
        medidor(a, lista, "Imagen:", "opacidadImagen", 100, letra);
        lista.setPadding(0, 0, 0, px(a, 90));
    }
}
