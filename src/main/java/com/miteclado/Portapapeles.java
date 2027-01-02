package com.miteclado;

import android.view.ViewGroup;
import android.view.MotionEvent;
import android.util.TypedValue;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.List;
import java.util.ArrayList;
import java.text.Normalizer;
import android.widget.HorizontalScrollView;
import android.text.TextUtils;
import android.widget.ImageView;
import android.graphics.Color;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

public class Portapapeles {

    private static final int[] COLORES = {0xFFE06666, 0xFFF6B26B,
        0xFFFFD966, 0xFF6AA84F, 0xFF76A5AF, 0xFF6FA8DC, 0xFF8E7CC3,
        0xFFC27BA0};

    // mientras no es null, las teclas escriben el nombre del grupo
    InputConnection escribiendo;

    private final TecladoExtras teclado;
    private final float dp;
    private FrameLayout raiz, capaMenu;
    private LinearLayout cuerpo;
    private View editor;
    private final List<View> cajas = new ArrayList<>(); // grupos en pantalla
    private boolean menuNegro;

    Portapapeles(TecladoExtras teclado) {
        this.teclado = teclado;
        dp = teclado.getResources().getDisplayMetrics().density;
    }

    // ---------- datos ----------

    private static final long VIDA = 60 * 60 * 1000;

    private static JSONObject leer(Context c) {
        JSONObject d = cargar(c);
        try {
            JSONArray items = d.getJSONArray("items");
            long ahora = System.currentTimeMillis();
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject o = items.getJSONObject(i);
                if (o.getBoolean("fijo") || o.getInt("g") != 0
                        || !o.has("h")) {
                    o.put("h", ahora);
                } else if (ahora - o.getLong("h") >= VIDA) {
                    items.remove(i);
                }
            }
            guardar(c, d);
        } catch (Exception e) {
            android.util.Log.w("PressKey", "no se pudo limpiar", e);
        }
        return d;
    }

    private static JSONObject cargar(Context c) {
        SharedPreferences p = c.getSharedPreferences("copiados", 0);
        try {
            String s = p.getString("d", null);
            if (s != null) return new JSONObject(s);
            JSONObject d = new JSONObject();
            JSONArray items = new JSONArray();
            JSONArray viejos = new JSONArray(p.getString("t", "[]"));
            for (int i = 0; i < viejos.length(); i++) {
                items.put(item(viejos.getString(i)));
            }
            return d.put("items", items).put("grupos", new JSONArray());
        } catch (Exception e) {
            JSONObject d = new JSONObject();
            try {
                d.put("items", new JSONArray()).put("grupos",
                    new JSONArray());
            } catch (Exception imposible) {
                return d;
            }
            return d;
        }
    }

    private static JSONObject item(String t) throws Exception {
        return new JSONObject().put("t", t).put("fijo", false).put("g", 0)
            .put("h", System.currentTimeMillis());
    }

    private static void guardar(Context c, JSONObject d) {
        c.getSharedPreferences("copiados", 0).edit()
            .putString("d", d.toString()).apply();
    }

    static void capturar(Context c, String texto) {
        try {
            JSONObject d = leer(c);
            JSONArray viejos = d.getJSONArray("items");
            for (int i = 0; i < viejos.length(); i++) {
                JSONObject o = viejos.getJSONObject(i);
                if (o.getString("t").trim().equals(texto.trim())) {
                    // ya está: no se copia ni se mueve; solo vuelve a
                    // contar su hora para que no se borre recién copiado
                    o.put("h", System.currentTimeMillis());
                    guardar(c, d);
                    return;
                }
            }
            JSONObject nuevo = item(texto);
            nuevo.put("h", System.currentTimeMillis());
            JSONArray items = new JSONArray().put(nuevo);
            int sueltos = 0;
            for (int i = 0; i < viejos.length(); i++) {
                JSONObject o = viejos.getJSONObject(i);
                boolean protegido = o.getBoolean("fijo") || o.getInt("g") != 0;
                if (protegido || ++sueltos < 15) items.put(o);
            }
            guardar(c, d.put("items", items));
        } catch (Exception e) {
            android.util.Log.w("PressKey", "no se guardó la copia", e);
        }
    }

    // ---------- pantalla ----------

    private int px(int v) {
        return Math.round(v * dp);
    }

    private TextView texto(String s, int tamano) {
        TextView t = new TextView(teclado);
        t.setText(s);
        t.setTextSize(tamano);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(10), px(6), px(10), px(6));
        return t;
    }

    private void conIcono(TextView t, int res) {
        t.setCompoundDrawables(
            Temas.dibujo(teclado, res, 0xFFFFFFFF, 20), null, null, null);
        t.setCompoundDrawablePadding(px(10));
    }

    private GradientDrawable fondo(int relleno, int borde) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(relleno);
        g.setCornerRadius(px(10));
        if (borde != 0) g.setStroke(px(1), borde);
        return g;
    }

    FrameLayout vista() {
        raiz = new FrameLayout(teclado);
        raiz.setBackgroundColor(0xFF1B1D22);
        raiz.setClickable(true);
        cuerpo = new LinearLayout(teclado);
        cuerpo.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(cuerpo, new FrameLayout.LayoutParams(-1, -1));
        capaMenu = new FrameLayout(teclado);
        capaMenu.setVisibility(View.GONE);
        capaMenu.setOnClickListener(v -> capaMenu.setVisibility(View.GONE));
        raiz.addView(capaMenu, new FrameLayout.LayoutParams(-1, -1));
        raiz.setVisibility(View.GONE);
        return raiz;
    }

    void cerrar() {
        cerrarEditor();
        if (raiz != null) {
            capaMenu.setVisibility(View.GONE);
            raiz.setVisibility(View.GONE);
        }
    }

    void pintar() {
        pintar(true);
    }

    private void pintar(boolean animado) {
        capaMenu.setVisibility(View.GONE);
        cuerpo.removeAllViews();
        cajas.clear();
        LinearLayout barra = new LinearLayout(teclado);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        TextView atras = texto("Portapapeles", 17);
        conIcono(atras, R.drawable.ic_atras);
        atras.setOnClickListener(v -> cerrar());
        barra.addView(atras, new LinearLayout.LayoutParams(0, -1, 1));
        TextView lupa = texto("", 24);
        conIcono(lupa, R.drawable.ic_buscar);
        Barra.pulsable(lupa);
        lupa.setOnClickListener(v -> abrirBuscador(q -> {
            List<String> r = new ArrayList<>();
            try {
                JSONArray items = leer(teclado).getJSONArray("items");
                for (int i = 0; i < items.length(); i++) {
                    String s = items.getJSONObject(i).getString("t");
                    if (simple(s).contains(q)) r.add(s);
                }
            } catch (Exception ex) {
                android.util.Log.w("PressKey", "no se pudo leer", ex);
            }
            return r;
        }, 14, s -> {
            cerrar(); // primero se suelta el buscador
            pegar(s);
        }, () -> {
            raiz.setVisibility(View.VISIBLE);
            pintar(false);
        }));
        barra.addView(lupa);
        TextView mas = texto("", 24);
        conIcono(mas, R.drawable.ic_suma);
        Barra.pulsable(mas);
        mas.setOnClickListener(v -> abrirEditor(0, 0));
        barra.addView(mas);
        cuerpo.addView(barra, new LinearLayout.LayoutParams(-1, px(44)));

        ScrollView rollo = new ScrollView(teclado);
        LinearLayout columnas = new LinearLayout(teclado);
        columnas.setPadding(px(4), 0, px(4), px(8));
        rollo.addView(columnas);
        cuerpo.addView(rollo, new LinearLayout.LayoutParams(-1, 0, 1));
        try {
            JSONObject d = leer(teclado);
            JSONArray items = d.getJSONArray("items");
            JSONArray grupos = d.getJSONArray("grupos");
            if (items.length() == 0 && grupos.length() == 0) {
                columnas.addView(texto("Copia un texto y aparecerá aquí", 15));
                return;
            }
            LinearLayout sueltos = columna(columnas, 2);
            for (int pasada = 0; pasada < 2; pasada++) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject o = items.getJSONObject(i);
                    // primero los fijados
                    if (o.getInt("g") == 0
                            && o.getBoolean("fijo") == (pasada == 0)) {
                        sueltos.addView(tarjeta(i, o), margen());
                    }
                }
            }
            if (grupos.length() > 0) {
                LinearLayout derecha = columna(columnas, 3);
                for (int g = 0; g < grupos.length(); g++) {
                    derecha.addView(
                        caja(grupos.getJSONObject(g), items), margen());
                }
            }
            if (animado) entrar(columnas);
        } catch (Exception e) {
            columnas.addView(texto("No se pudo leer el portapapeles", 15));
        }
    }

    private void entrar(LinearLayout columnas) {
        int orden = 0;
        for (int c = 0; c < columnas.getChildCount(); c++) {
            LinearLayout col = (LinearLayout) columnas.getChildAt(c);
            for (int i = 0; i < col.getChildCount(); i++) {
                View v = col.getChildAt(i);
                v.setAlpha(0f);
                v.setTranslationY(px(24));
                v.animate().alpha(1f).translationY(0)
                    .setStartDelay(30L * orden++).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator());
            }
        }
    }

    private LinearLayout columna(LinearLayout padre, int peso) {
        LinearLayout c = new LinearLayout(teclado);
        c.setOrientation(LinearLayout.VERTICAL);
        padre.addView(c, new LinearLayout.LayoutParams(0, -2, peso));
        return c;
    }

    private LinearLayout.LayoutParams margen() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(px(4), px(6), px(4), 0);
        return p;
    }

    private View tarjeta(int i, JSONObject o) throws Exception {
        LinearLayout t = new LinearLayout(teclado);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setBackground(fondo(0xFF2A2C33, 0xFF3A3C44));
        String s = o.getString("t");
        TextView contenido = texto(s, 14);
        contenido.setMaxLines(2);
        contenido.setMinHeight(px(44));
        t.addView(contenido, new LinearLayout.LayoutParams(0, -2, 1));
        if (o.getBoolean("fijo")) {
            ImageView pin = new ImageView(teclado);
            pin.setImageDrawable(Temas.dibujo(
                teclado, R.drawable.ic_pin, 0xFFFFFFFF, 18));
            t.addView(pin);
        }
        if (o.getInt("g") == 0) {
            TextView puntos = texto("⋮", 20);
            Barra.pulsable(puntos);
            puntos.setOnClickListener(v -> menuItem(v, s));
            t.addView(puntos);
        } else {
            t.setPadding(0, 0, px(8), 0);
        }
        arrastrable(t, s, o.getInt("g"));
        Barra.pulsable(t);
        t.setOnClickListener(v -> pegar(s));
        return t;
    }

    private View caja(JSONObject g, JSONArray items) throws Exception {
        int id = g.getInt("id");
        int color = g.getInt("c");
        LinearLayout c = new LinearLayout(teclado);
        c.setTag(id);
        cajas.add(c);
        c.setOrientation(LinearLayout.VERTICAL);
        // toda la tarjeta del grupo con su color
        c.setBackground(fondo(color, color));
        int sobre = Color.luminance(color) > 0.35f
            ? 0xFF000000 : 0xFFFFFFFF;
        c.setPadding(0, 0, 0, px(8));
        LinearLayout titulo = new LinearLayout(teclado);
        titulo.setGravity(Gravity.CENTER_VERTICAL);
        TextView nombre = texto("●  " + g.getString("n"), 15);
        nombre.setTextColor(sobre);
        nombre.setSingleLine(true);
        titulo.addView(nombre, new LinearLayout.LayoutParams(0, -2, 1));
        TextView puntos = texto("⋮", 20);
        Barra.pulsable(puntos);
        puntos.setTextColor(sobre);
        puntos.setOnClickListener(v -> menuGrupo(v, id, color));
        titulo.addView(puntos);
        c.addView(titulo);
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.getJSONObject(i);
            if (o.getInt("g") == id) c.addView(tarjeta(i, o), margen());
        }
        return c;
    }

    // ---------- arrastrar a un grupo ----------

    // mantener presionado levanta el texto; al soltarlo sobre un grupo
    // entra en él. Sin moverlo, dentro de un grupo sale el menú negro
    private void arrastrable(View t, String s, int grupo) {
        boolean[] tomado = {false, false}; // levantado, movido
        float[] inicio = new float[2], ultimo = new float[2];
        View[] copia = {null}, destino = {null};
        t.setOnLongClickListener(v -> {
            tomado[0] = true;
            tomado[1] = false;
            inicio[0] = ultimo[0];
            inicio[1] = ultimo[1];
            v.getParent().requestDisallowInterceptTouchEvent(true);
            v.performHapticFeedback(
                android.view.HapticFeedbackConstants.LONG_PRESS);
            FrameLayout capa = (FrameLayout) raiz.getParent();
            TextView c = texto(s, 14);
            c.setMaxLines(2);
            c.setEllipsize(TextUtils.TruncateAt.END);
            c.setBackground(fondo(0xFF2A2C33, 0xFF00B57A));
            int[] a = new int[2], b = new int[2];
            v.getLocationOnScreen(a);
            capa.getLocationOnScreen(b);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                v.getWidth(), v.getHeight(), Gravity.TOP | Gravity.LEFT);
            p.leftMargin = a[0] - b[0];
            p.topMargin = a[1] - b[1];
            capa.addView(c, p);
            c.setElevation(px(8));
            c.animate().scaleX(1.1f).scaleY(1.1f).setDuration(120);
            copia[0] = c;
            v.setAlpha(0.25f);
            return true;
        });
        t.setOnTouchListener((v, e) -> {
            ultimo[0] = e.getRawX();
            ultimo[1] = e.getRawY();
            if (!tomado[0]) return false; // toque y deslizar, como siempre
            int accion = e.getActionMasked();
            float dx = e.getRawX() - inicio[0], dy = e.getRawY() - inicio[1];
            if (accion == MotionEvent.ACTION_MOVE) {
                if (Math.hypot(dx, dy) > px(10)) tomado[1] = true;
                copia[0].setTranslationX(dx);
                copia[0].setTranslationY(dy);
                View nuevo = cajaEn(e.getRawX(), e.getRawY());
                if (nuevo != destino[0]) {
                    escala(destino[0], 1f);
                    escala(nuevo, 1.05f);
                    destino[0] = nuevo;
                }
                desplazar(v, e.getRawY());
            } else if (accion == MotionEvent.ACTION_UP
                    || accion == MotionEvent.ACTION_CANCEL) {
                tomado[0] = false;
                ((ViewGroup) copia[0].getParent()).removeView(copia[0]);
                v.setAlpha(1f);
                v.setPressed(false);
                View soltado = destino[0];
                escala(soltado, 1f);
                destino[0] = null;
                if (accion != MotionEvent.ACTION_UP) return true;
                if (!tomado[1]) {
                    if (grupo != 0) {
                        menuNegro = true;
                        menuItem(v, s);
                    }
                } else if (soltado != null
                        && (Integer) soltado.getTag() != grupo) {
                    int id = (Integer) soltado.getTag();
                    cambiar(d -> buscar(d, s).put("g", id));
                }
            }
            return true;
        });
    }

    private static void escala(View v, float e) {
        if (v != null) v.animate().scaleX(e).scaleY(e).setDuration(100);
    }

    private View cajaEn(float x, float y) {
        int[] a = new int[2];
        for (View c : cajas) {
            c.getLocationOnScreen(a);
            if (x >= a[0] && x <= a[0] + c.getWidth()
                    && y >= a[1] && y <= a[1] + c.getHeight()) return c;
        }
        return null;
    }

    // cerca del borde la lista sube o baja sola, para llegar a otros grupos
    private void desplazar(View v, float y) {
        android.view.ViewParent p = v.getParent();
        while (p != null && !(p instanceof ScrollView)) p = p.getParent();
        if (p == null) return;
        ScrollView rollo = (ScrollView) p;
        int[] a = new int[2];
        rollo.getLocationOnScreen(a);
        if (y < a[1] + px(30)) rollo.scrollBy(0, -px(10));
        else if (y > a[1] + rollo.getHeight() - px(30)) {
            rollo.scrollBy(0, px(10));
        }
    }

    // ---------- menús ----------

    private void menu(View ancla, String[] nombres, Runnable[] acciones) {
        capaMenu.removeAllViews();
        LinearLayout m = new LinearLayout(teclado);
        m.setOrientation(LinearLayout.VERTICAL);
        // el mismo gris mate de los demás menús
        m.setBackground(fondo(0xFF34363F, 0xFF555866));
        int corrido = menuNegro ? ancla.getWidth() : 0;
        menuNegro = false;
        m.setElevation(px(8));
        for (int i = 0; i < nombres.length; i++) {
            int n = i;
            TextView t = texto(nombres[i], 15);
            t.setPadding(px(16), px(9), px(20), px(9));
            if (nombres[i].startsWith("📋  ")) {
                t.setText(nombres[i].substring(4));
                conIcono(t, R.drawable.ic_portapapeles);
            } else if (nombres[i].startsWith("📌  ")) {
                t.setText(nombres[i].substring(4));
                conIcono(t, R.drawable.ic_pin);
            } else if (nombres[i].startsWith("🗑  ")) {
                t.setText(nombres[i].substring(4));
                conIcono(t, R.drawable.ic_papelera);
            } else if (nombres[i].startsWith("＋  ")) {
                t.setText(nombres[i].substring(3));
                conIcono(t, R.drawable.ic_suma);
            } else if (nombres[i].startsWith("🎨  ")) {
                t.setText(nombres[i].substring(4));
                Iconos paleta = new Iconos(2, 0xFFFFFFFF, px(20));
                paleta.setBounds(0, 0, px(20), px(20));
                t.setCompoundDrawables(paleta, null, null, null);
                t.setCompoundDrawablePadding(px(10));
            }
            t.setOnClickListener(v -> acciones[n].run());
            m.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView rollo = new ScrollView(teclado);
        rollo.addView(m);
        capaMenu.addView(rollo, new FrameLayout.LayoutParams(px(180), -2));
        int[] a = new int[2];
        int[] base = new int[2];
        ancla.getLocationInWindow(a);
        raiz.getLocationInWindow(base);
        capaMenu.setVisibility(View.VISIBLE);
        rollo.setAlpha(0f);
        rollo.post(() -> {
            float x = Math.max(px(4), a[0] - base[0] + corrido - rollo.getWidth());
            float y = Math.max(px(4), Math.min(a[1] - base[1],
                raiz.getHeight() - rollo.getHeight() - px(4)));
            rollo.setX(x);
            rollo.setY(y);
            rollo.setPivotX(rollo.getWidth());
            rollo.setPivotY(0);
            rollo.setScaleX(0.7f);
            rollo.setScaleY(0.7f);
            rollo.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(200)
                .setInterpolator(new OvershootInterpolator(1.2f));
        });
    }

    private interface Cambio {
        void aplicar(JSONObject d) throws Exception;
    }

    private void cambiar(Cambio c) {
        try {
            JSONObject d = leer(teclado);
            c.aplicar(d);
            guardar(teclado, d);
        } catch (Exception e) {
            android.util.Log.w("PressKey", "no se pudo cambiar", e);
        }
        pintar(false);
    }

    private static JSONObject buscar(JSONObject d, String s)
            throws Exception {
        JSONArray items = d.getJSONArray("items");
        for (int i = 0; i < items.length(); i++) {
            if (items.getJSONObject(i).getString("t").equals(s)) {
                return items.getJSONObject(i);
            }
        }
        throw new Exception("no está");
    }

    private void pegar(String s) {
        InputConnection ic = teclado.getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
        cerrar();
    }

    private void borrar(String s) {
        cambiar(d -> {
            JSONArray items = d.getJSONArray("items");
            for (int i = items.length() - 1; i >= 0; i--) {
                if (items.getJSONObject(i).getString("t").equals(s)) {
                    items.remove(i);
                }
            }
        });
    }

    private void menuItem(View ancla, String s) {
        try {
            JSONObject o = buscar(leer(teclado), s);
            boolean fijo = o.getBoolean("fijo");
            boolean agrupado = o.getInt("g") != 0;
            menu(ancla, new String[] {"📋  Pegar",
                    fijo ? "📌  Quitar fijado" : "📌  Fijar",
                    agrupado ? "⧉  Desagrupar" : "＋  Añadir a grupo",
                    "🗑  Eliminar"},
                new Runnable[] {
                    () -> pegar(s),
                    () -> cambiar(d -> buscar(d, s).put("fijo", !fijo)),
                    () -> {
                        if (agrupado) {
                            cambiar(d -> buscar(d, s).put("g", 0));
                        } else {
                            elegirGrupo(ancla, s);
                        }
                    },
                    () -> borrar(s)});
        } catch (Exception e) {
            pintar(false);
        }
    }

    private void elegirGrupo(View ancla, String s) {
        try {
            JSONArray grupos = leer(teclado).getJSONArray("grupos");
            String[] nombres = new String[grupos.length() + 1];
            Runnable[] acciones = new Runnable[grupos.length() + 1];
            for (int i = 0; i < grupos.length(); i++) {
                JSONObject g = grupos.getJSONObject(i);
                int id = g.getInt("id");
                nombres[i] = "●  " + g.getString("n");
                acciones[i] =
                    () -> cambiar(d -> buscar(d, s).put("g", id));
            }
            nombres[grupos.length()] = "＋  Grupo nuevo";
            acciones[grupos.length()] = () -> {
                pendiente = s;
                abrirEditor(0, 0);
            };
            menu(ancla, nombres, acciones);
        } catch (Exception e) {
            pintar(false);
        }
    }

    private void menuGrupo(View ancla, int id, int color) {
        menu(ancla, new String[] {"🎨  Editar grupo", "⧉  Desagrupar",
                "🗑  Eliminar"},
            new Runnable[] {
                () -> abrirEditor(id, color),
                () -> quitarGrupo(id, false),
                () -> quitarGrupo(id, true)});
    }

    private void quitarGrupo(int id, boolean conTextos) {
        cambiar(d -> {
            JSONArray grupos = d.getJSONArray("grupos");
            for (int i = grupos.length() - 1; i >= 0; i--) {
                if (grupos.getJSONObject(i).getInt("id") == id) {
                    grupos.remove(i);
                }
            }
            JSONArray items = d.getJSONArray("items");
            for (int i = items.length() - 1; i >= 0; i--) {
                JSONObject o = items.getJSONObject(i);
                if (o.getInt("g") != id) continue;
                if (conTextos) items.remove(i);
                else o.put("g", 0);
            }
        });
    }

    // ---------- buscar ----------

    // el teclado queda libre para escribir lo que se busca
    void abrirBuscador(Function<String, List<String>> fuente, int tamano,
            Consumer<String> alElegir, Runnable alSalir) {
        cerrarEditor();
        StringBuilder busca = new StringBuilder();
        FrameLayout capa = (FrameLayout) raiz.getParent();
        View arriba = ((LinearLayout) teclado.base()).getChildAt(0);
        teclado.mostrarHerramientas();
        capaMenu.setVisibility(View.GONE);
        raiz.setVisibility(View.GONE);

        LinearLayout e = new LinearLayout(teclado);
        e.setOrientation(LinearLayout.VERTICAL);
        e.setBackgroundColor(0xFF1B1D22);
        e.setClickable(true);
        LinearLayout uno = new LinearLayout(teclado);
        uno.setGravity(Gravity.CENTER_VERTICAL);
        boolean deEmojis = tamano >= 20;
        TextView salir = texto(deEmojis ? "" : "✕", 18);
        if (deEmojis) conIcono(salir, R.drawable.ic_atras);
        salir.setOnClickListener(v -> {
            cerrar();
            alSalir.run();
        });
        TextView campo = texto("", 16);
        campo.setSingleLine(true);
        campo.setBackground(fondo(0xFF2A2C33, 0xFF3A3C44));
        conIcono(campo, R.drawable.ic_buscar);
        TextView borrarTodo = texto("✕", 14);
        HorizontalScrollView rollo = new HorizontalScrollView(teclado);
        LinearLayout fila = new LinearLayout(teclado);
        rollo.addView(fila);
        if (deEmojis) {
            // arriba: volver y resultados; abajo: la barra de búsqueda
            LinearLayout resultados = new LinearLayout(teclado);
            resultados.addView(salir, -2, -1);
            resultados.addView(rollo,
                new LinearLayout.LayoutParams(0, -1, 1));
            e.addView(resultados,
                new LinearLayout.LayoutParams(-1, 0, 1.3f));
            campo.setBackground(null);
            uno.setBackground(fondo(0xFF2A2C33, 0));
            uno.addView(campo,
                new LinearLayout.LayoutParams(0, px(34), 1));
            uno.addView(borrarTodo);
            LinearLayout abajo = new LinearLayout(teclado);
            abajo.setGravity(Gravity.CENTER_VERTICAL);
            abajo.setPadding(px(8), 0, px(8), 0);
            abajo.addView(uno,
                new LinearLayout.LayoutParams(0, px(34), 1));
            e.addView(abajo, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            uno.addView(salir);
            uno.addView(campo,
                new LinearLayout.LayoutParams(0, px(34), 1));
            e.addView(uno, new LinearLayout.LayoutParams(-1, 0, 1));
            e.addView(rollo, new LinearLayout.LayoutParams(-1, 0, 1));
        }

        Runnable filtrar = () -> {
            boolean vacio = busca.length() == 0;
            campo.setText(vacio && deEmojis ? "Buscar emojis" : busca + "|");
            borrarTodo.setVisibility(vacio ? View.GONE : View.VISIBLE);
            fila.removeAllViews();
            for (String s : fuente.apply(simple(busca.toString()))) {
                TextView r = texto(s.replace('\n', ' '), tamano);
                r.setSingleLine(true);
                r.setEllipsize(TextUtils.TruncateAt.END);
                r.setMaxWidth(px(200));
                if (deEmojis) {
                    r.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 30);
                    r.setIncludeFontPadding(false);
                    r.setPadding(px(6), 0, px(6), 0);
                    r.setGravity(Gravity.CENTER);
                } else {
                    r.setBackground(fondo(0xFF2A2C33, 0xFF3A3C44));
                }
                r.setOnClickListener(v -> alElegir.accept(s));
                LinearLayout.LayoutParams p =
                    new LinearLayout.LayoutParams(-2, -1);
                p.setMargins(px(4), deEmojis ? 0 : px(3),
                    px(2), deEmojis ? 0 : px(3));
                fila.addView(r, p);
            }
            if (fila.getChildCount() == 0) {
                fila.addView(texto("No hay resultados", 14));
            }
        };
        borrarTodo.setOnClickListener(v -> {
            busca.setLength(0);
            filtrar.run();
        });
        filtrar.run();

        escribiendo = new InputConnectionWrapper(
                new BaseInputConnection(campo, false), true) {
            @Override
            public boolean commitText(CharSequence t, int pos) {
                busca.append(t);
                filtrar.run();
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent k) {
                if (k.getAction() == KeyEvent.ACTION_DOWN
                        && k.getKeyCode() == KeyEvent.KEYCODE_DEL
                        && busca.length() > 0) {
                    busca.setLength(busca.offsetByCodePoints(
                        busca.length(), -1));
                    filtrar.run();
                }
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int antes, int despues) {
                busca.setLength(Math.max(0, busca.length() - antes));
                filtrar.run();
                return true;
            }

            @Override
            public CharSequence getTextBeforeCursor(int n, int f) {
                return busca.toString();
            }

            @Override
            public CharSequence getSelectedText(int f) {
                return null;
            }
        };

        editor = e;
        capa.addView(e, new FrameLayout.LayoutParams(-1,
            Math.max(arriba.getHeight(), px(82)), Gravity.TOP));
        e.setAlpha(0f);
        e.setTranslationY(px(30));
        e.animate().alpha(1f).translationY(0).setDuration(220);
    }

    // sin mayúsculas ni tildes, para comparar
    private static String simple(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase();
    }

    // ---------- crear o editar un grupo ----------

    private String pendiente;
    private final StringBuilder nombre = new StringBuilder();
    private int colorElegido;

    private String nombreDe(int id) {
        try {
            JSONArray g = leer(teclado).getJSONArray("grupos");
            for (int i = 0; i < g.length(); i++) {
                if (g.getJSONObject(i).getInt("id") == id) {
                    return g.getJSONObject(i).getString("n");
                }
            }
            return "Grupo " + (g.length() + 1);
        } catch (Exception e) {
            return "Grupo";
        }
    }

    // id 0 = grupo nuevo. El teclado queda libre para escribir el nombre
    private void abrirEditor(int id, int color) {
        cerrarEditor();
        nombre.setLength(0);
        nombre.append(nombreDe(id));
        colorElegido = color == 0 ? COLORES[5] : color;
        FrameLayout capa = (FrameLayout) raiz.getParent();
        View arriba = ((LinearLayout) teclado.base()).getChildAt(0);
        teclado.mostrarHerramientas();
        capaMenu.setVisibility(View.GONE);
        raiz.setVisibility(View.GONE);

        LinearLayout e = new LinearLayout(teclado);
        e.setOrientation(LinearLayout.VERTICAL);
        e.setBackgroundColor(0xFF1B1D22);
        e.setClickable(true);
        LinearLayout uno = new LinearLayout(teclado);
        uno.setGravity(Gravity.CENTER_VERTICAL);
        TextView salir = texto("✕", 18);
        salir.setOnClickListener(v -> terminar(id, false));
        uno.addView(salir);
        TextView campo = texto("", 17);
        campo.setSingleLine(true);
        campo.setBackground(fondo(0xFF2A2C33, 0xFF3A3C44));
        uno.addView(campo, new LinearLayout.LayoutParams(0, px(34), 1));
        TextView listo = texto("Listo", 16);
        listo.setTextColor(0xFF00B57A);
        listo.setOnClickListener(v -> terminar(id, true));
        uno.addView(listo);
        e.addView(uno, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout puntos = new LinearLayout(teclado);
        TextView[] circulos = new TextView[COLORES.length];
        for (int i = 0; i < COLORES.length; i++) {
            int n = i;
            circulos[i] = texto("●", 28);
            circulos[i].setGravity(Gravity.CENTER);
            circulos[i].setPadding(0, 0, 0, 0);
            circulos[i].setTextColor(COLORES[i]);
            circulos[i].setOnClickListener(v -> {
                colorElegido = COLORES[n];
                marcar(circulos);
            });
            puntos.addView(circulos[i],
                new LinearLayout.LayoutParams(0, -1, 1));
        }
        marcar(circulos);
        e.addView(puntos, new LinearLayout.LayoutParams(-1, 0, 1));

        Runnable escribir = () -> campo.setText(
            (id == 0 ? "Nuevo: " : "Editar: ") + nombre + "|");
        escribir.run();
        escribiendo = new InputConnectionWrapper(
                new BaseInputConnection(campo, false), true) {
            @Override
            public boolean commitText(CharSequence t, int pos) {
                if (nombre.length() + t.length() <= 24) nombre.append(t);
                escribir.run();
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent k) {
                if (k.getAction() != KeyEvent.ACTION_DOWN) return true;
                if (k.getKeyCode() == KeyEvent.KEYCODE_DEL
                        && nombre.length() > 0) {
                    nombre.setLength(nombre.offsetByCodePoints(
                        nombre.length(), -1));
                    escribir.run();
                } else if (k.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                    terminar(id, true);
                }
                return true;
            }

            @Override
            public boolean performEditorAction(int accion) {
                terminar(id, true);
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int antes, int despues) {
                nombre.setLength(Math.max(0, nombre.length() - antes));
                escribir.run();
                return true;
            }

            @Override
            public CharSequence getTextBeforeCursor(int n, int f) {
                return nombre.toString();
            }

            @Override
            public CharSequence getSelectedText(int f) {
                return null;
            }
        };

        editor = e;
        // cubre herramientas y sugerencias; las teclas siguen libres
        capa.addView(e, new FrameLayout.LayoutParams(-1,
            Math.max(arriba.getHeight(), px(82)), Gravity.TOP));
        e.setAlpha(0f);
        e.setTranslationY(px(30));
        e.animate().alpha(1f).translationY(0).setDuration(220);
    }

    private void marcar(TextView[] circulos) {
        for (int i = 0; i < circulos.length; i++) {
            boolean activo = COLORES[i] == colorElegido;
            circulos[i].animate().scaleX(activo ? 1.45f : 1f)
                .scaleY(activo ? 1.45f : 1f).setDuration(180);
        }
    }

    private void cerrarEditor() {
        escribiendo = null;
        if (editor != null) {
            ((FrameLayout) editor.getParent()).removeView(editor);
            editor = null;
        }
    }

    private void terminar(int id, boolean guardar) {
        String n = nombre.toString().trim();
        cerrarEditor();
        raiz.setVisibility(View.VISIBLE);
        String mover = pendiente;
        pendiente = null;
        if (!guardar) {
            pintar(false);
            return;
        }
        cambiar(d -> {
            JSONArray grupos = d.getJSONArray("grupos");
            JSONObject g = null;
            int mayor = 0;
            for (int i = 0; i < grupos.length(); i++) {
                int otro = grupos.getJSONObject(i).getInt("id");
                mayor = Math.max(mayor, otro);
                if (otro == id) g = grupos.getJSONObject(i);
            }
            if (g == null) {
                g = new JSONObject().put("id", mayor + 1);
                grupos.put(g);
            }
            g.put("n", n.isEmpty() ? "Grupo" : n).put("c", colorElegido);
            if (mover != null) buscar(d, mover).put("g", g.getInt("id"));
        });
    }
}
