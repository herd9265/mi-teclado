package com.miteclado;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;

// barra de herramientas y menú ⋯ del teclado
public class Barra {

    static final int ALTO = 40;

    private final TecladoExtras teclado;
    private final float dp;
    private LinearLayout menu, fila;
    private TextView puntos;
    private Runnable abrirPortapapeles, dictado;
    private FrameLayout organizador;
    private LinearLayout arribaOrg;

    private static final String[] TODOS = {"voz", "porta", "trad",
        "idiomas", "ajustes", "temas", "tamano", "incognito",
        "modos", "auto", "disp"};
    private static final int MAXIMO = 5;

    private ArrayList<String> enBarra() {
        String s = teclado.getSharedPreferences("modo", 0)
            .getString("barra", "voz,porta,trad");
        ArrayList<String> ids = new ArrayList<>();
        for (String id : s.split(",")) {
            if (Arrays.asList(TODOS).contains(id)) ids.add(id);
        }
        SharedPreferences m = teclado.getSharedPreferences("modo", 0);
        if (!m.getBoolean("tamanoPuesto", false)) {
            if (!ids.contains("tamano") && ids.size() < MAXIMO) {
                ids.add("tamano");
                guardarBarra(ids);
            }
            m.edit().putBoolean("tamanoPuesto", true).apply();
        }
        return ids;
    }

    private void guardarBarra(ArrayList<String> ids) {
        teclado.getSharedPreferences("modo", 0).edit()
            .putString("barra", String.join(",", ids)).apply();
    }

    private static String nombre(String id) {
        String[] nombres = {"Voz", "Copiados", "Traducir", "Idiomas",
            "Ajustes", "Temas", "Tamaño", "Incógnito",
            "Modos", "Autocorrec.", "Disposición"};
        return nombres[Arrays.asList(TODOS).indexOf(id)];
    }

    private View icono(String id) {
        int dibujo = id.equals("idiomas") ? 0 : id.equals("temas") ? 2
            : id.equals("disp") ? 3 : -1;
        if (dibujo >= 0) {
            ImageView v = new ImageView(teclado);
            v.setImageDrawable(new Iconos(dibujo, 0xFFFFFFFF, px(24)));
            v.setScaleType(ImageView.ScaleType.CENTER);
            return v;
        }
        int res = id.equals("voz") ? R.drawable.ic_emoji // micrófono
            : id.equals("porta") ? R.drawable.ic_portapapeles
            : id.equals("trad") ? R.drawable.ic_traducir
            : id.equals("incognito") ? R.drawable.ic_incognito
            : id.equals("tamano") ? R.drawable.ic_tamano
            : id.equals("modos") ? R.drawable.ic_modos
            : id.equals("auto") ? R.drawable.ic_auto
            : R.drawable.ic_ajustes;
        ImageView v = new ImageView(teclado);
        v.setImageDrawable(Temas.dibujo(teclado, res, 0xFFFFFFFF, 24));
        v.setScaleType(ImageView.ScaleType.CENTER);
        return v;
    }

    private void llenarFila() {
        fila.removeAllViews();
        for (String id : enBarra()) {
            View v = icono(id);
            if (activo(id)) {
                v.setBackgroundColor(0xFF00875C);
            }
            pulsable(v);
            v.setOnClickListener(x -> {
                cerrar();
                elegir(id);
            });
            fila.addView(v, new LinearLayout.LayoutParams(0, -1, 1));
        }
        puntos = texto("⋯", 24);
        pulsable(puntos);
        puntos.setOnClickListener(x -> alternar());
        fila.addView(puntos, new LinearLayout.LayoutParams(0, -1, 1));
    }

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
        abrirPortapapeles = portapapeles;
        dictado = voz;
        llenarFila();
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
        menu.setPadding(px(3), 0, px(3), 0);
        TextView organizar = texto("Organizar elementos", 14);
        organizar.setBackground(redondo(0xFF2A2C33));
        organizar.setPadding(px(18), px(7), px(18), px(7));
        pulsable(organizar);
        organizar.setOnClickListener(v -> organizar());
        LinearLayout.LayoutParams centro =
            new LinearLayout.LayoutParams(-2, -2);
        centro.gravity = Gravity.CENTER_HORIZONTAL;
        centro.topMargin = px(10);
        menu.addView(organizar, centro);
        ArrayList<String> barra = enBarra();
        LinearLayout linea = null;
        int n = 0;
        for (String id : TODOS) {
            if (barra.contains(id)) continue;
            if (n % 4 == 0) {
                linea = new LinearLayout(teclado);
                linea.setWeightSum(4);
                menu.addView(linea, new LinearLayout.LayoutParams(-1, -2));
            }
            View carta = carta(id);
            pulsable(carta);
            carta.setOnClickListener(v -> elegir(id));
            linea.addView(carta, margen());
            carta.setScaleX(0.6f);
            carta.setScaleY(0.6f);
            carta.setAlpha(0f);
            carta.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setStartDelay(40L * n++).setDuration(280)
                .setInterpolator(new OvershootInterpolator(1.6f));
        }
    }

    private GradientDrawable redondo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(12));
        g.setColor(color);
        return g;
    }

    private LinearLayout.LayoutParams margen() {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(0, px(72), 1);
        p.setMargins(px(3), px(6), px(3), 0);
        return p;
    }

    private View carta(String id) {
        LinearLayout c = new LinearLayout(teclado);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackground(redondo(
            activo(id) ? 0xFF00875C : 0xFF2A2C33));
        c.addView(icono(id), -2, px(32));
        TextView t = texto(nombre(id), 12);
        t.setSingleLine(true);
        c.addView(t);
        return c;
    }

    private void elegir(String id) {
        if (id.equals("voz")) {
            cerrar();
            dictado.run();
        } else if (id.equals("porta")) {
            cerrar();
            abrirPortapapeles.run();
        } else if (id.equals("trad")) {
            cerrar();
            traducir();
        } else if (id.equals("idiomas")) {
            abrirApp(1);
        } else if (id.equals("ajustes")) {
            abrirApp(0);
        } else if (id.equals("temas")) {
            abrirApp(3);
        } else if (id.equals("modos")) {
            modos();
        } else if (id.equals("disp")) {
            disposiciones();
        } else if (id.equals("auto")) {
            boolean nuevo = !teclado.opcion("auto", true);
            Ajustador.datos(teclado).edit().putBoolean("auto", nuevo).apply();
            avisar(nuevo ? "Autocorrección activada"
                : "Autocorrección desactivada");
            llenarFila();
            if (menu.getVisibility() == View.VISIBLE) {
                puntos.setText("✕");
                llenar();
            }
        } else if (id.equals("tamano")) {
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
            llenarFila();
            if (menu.getVisibility() == View.VISIBLE) {
                puntos.setText("✕");
                llenar();
            }
        }
    }

    private boolean activo(String id) {
        return id.equals("incognito") && incognito(teclado)
            || id.equals("auto") && teclado.opcion("auto", true);
    }

    // ---------- modos y disposiciones ----------

    // panel que cubre el teclado, con flecha para volver
    private LinearLayout cubrir(String titulo, boolean agregar) {
        cerrar();
        teclado.cerrarPaneles();
        FrameLayout capa = (FrameLayout) menu.getParent();
        LinearLayout caja = (LinearLayout) teclado.base();
        int abajo = caja.getChildAt(1).getPaddingBottom();
        organizador = new FrameLayout(teclado);
        organizador.setBackgroundColor(0xFF1B1D22);
        organizador.setClickable(true);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
            -1, caja.getHeight() - abajo, Gravity.BOTTOM);
        p.bottomMargin = abajo;
        capa.addView(organizador, p);
        LinearLayout todo = new LinearLayout(teclado);
        todo.setOrientation(LinearLayout.VERTICAL);
        organizador.addView(todo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout barra = new LinearLayout(teclado);
        barra.setPadding(px(12), 0, px(12), 0);
        TextView atras = texto("‹  " + titulo, 16);
        atras.setGravity(Gravity.CENTER_VERTICAL);
        atras.setOnClickListener(v -> cerrarOrganizador());
        barra.addView(atras, new LinearLayout.LayoutParams(0, -1, 1));
        if (agregar) {
            TextView mas = texto("Agregar", 16);
            mas.setOnClickListener(v -> abrirApp(1));
            barra.addView(mas, -2, -1);
        }
        todo.addView(barra, new LinearLayout.LayoutParams(-1, px(44)));
        organizador.setAlpha(0f);
        organizador.setTranslationY(px(60));
        organizador.animate().alpha(1f).translationY(0).setDuration(240)
            .setInterpolator(new DecelerateInterpolator());
        return todo;
    }

    private void modos() {
        LinearLayout todo = cubrir("Modos", false);
        SharedPreferences d = Ajustador.datos(teclado);
        int actual = d.getInt("modoTeclado", 0);
        String[] nombres = {"Completo",
            actual == 1 ? "Cambiar mano" : "Una mano", "Con el pulgar"};
        LinearLayout linea = new LinearLayout(teclado);
        for (int i = 0; i < nombres.length; i++) {
            int n = i;
            TextView t = texto(nombres[i], 13);
            t.setBackground(redondo(n == actual ? 0xFF00875C : 0xFF2A2C33));
            pulsable(t);
            t.setOnClickListener(v -> {
                SharedPreferences.Editor e = d.edit();
                // tocar otra vez "Una mano" la pasa al otro lado
                if (n == 1 && actual == 1) {
                    e.putBoolean("manoIzq", !d.getBoolean("manoIzq", false));
                }
                e.putInt("modoTeclado", n).apply();
                cerrarOrganizador();
                teclado.repintar();
            });
            linea.addView(t, margen());
        }
        todo.addView(linea, new LinearLayout.LayoutParams(-1, -2));
    }

    private void disposiciones() {
        LinearLayout todo = cubrir("Disposiciones", true);
        SharedPreferences d = Ajustador.datos(teclado);
        int actual = d.getInt("disposicion", 0);
        android.widget.HorizontalScrollView rollo =
            new android.widget.HorizontalScrollView(teclado);
        LinearLayout carrusel = new LinearLayout(teclado);
        rollo.addView(carrusel);
        for (int i = 0; i < Diseno.NOMBRES.length; i++) {
            int n = i;
            LinearLayout c = new LinearLayout(teclado);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(px(6), px(8), px(6), px(8));
            GradientDrawable borde = redondo(0xFF2A2C33);
            if (n == actual) borde.setStroke(px(2), 0xFF00B57A);
            c.setBackground(borde);
            for (String fila : Diseno.LETRAS_DE[n]) {
                LinearLayout l = new LinearLayout(teclado);
                for (String k : fila.split(" ")) {
                    TextView t = texto(k, 12);
                    l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                }
                c.addView(l, new LinearLayout.LayoutParams(-1, px(24)));
            }
            TextView nombre = texto(
                (n == actual ? "✓ " : "") + Diseno.NOMBRES[n], 13);
            c.addView(nombre);
            pulsable(c);
            c.setOnClickListener(v -> {
                d.edit().putInt("disposicion", n).apply();
                cerrarOrganizador();
                teclado.repintar();
            });
            LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(px(210), -2);
            p.setMargins(px(8), px(10), px(4), 0);
            carrusel.addView(c, p);
        }
        todo.addView(rollo, new LinearLayout.LayoutParams(-1, -2));
        rollo.post(() -> rollo.scrollTo(Math.max(0, actual * px(222) - px(70)), 0));
    }

    // ---------- organizar arrastrando ----------

    private void organizar() {
        cerrar();
        teclado.cerrarPaneles();
        FrameLayout capa = (FrameLayout) menu.getParent();
        LinearLayout caja = (LinearLayout) teclado.base();
        int abajo = caja.getChildAt(1).getPaddingBottom();
        organizador = new FrameLayout(teclado);
        organizador.setBackgroundColor(0xFF1B1D22);
        organizador.setClickable(true);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
            -1, caja.getHeight() - abajo, Gravity.BOTTOM);
        p.bottomMargin = abajo;
        capa.addView(organizador, p);
        pintarOrganizador();
        organizador.setAlpha(0f);
        organizador.setTranslationY(px(60));
        organizador.animate().alpha(1f).translationY(0).setDuration(240)
            .setInterpolator(new DecelerateInterpolator());
    }

    private void cerrarOrganizador() {
        if (organizador == null) return;
        FrameLayout viejo = organizador;
        organizador = null;
        viejo.animate().alpha(0f).translationY(px(60)).setDuration(160)
            .withEndAction(() ->
                ((FrameLayout) viejo.getParent()).removeView(viejo));
    }

    private void pintarOrganizador() {
        organizador.removeAllViews();
        LinearLayout todo = new LinearLayout(teclado);
        todo.setOrientation(LinearLayout.VERTICAL);
        organizador.addView(todo, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout titulo = new LinearLayout(teclado);
        titulo.setGravity(Gravity.CENTER_VERTICAL);
        titulo.setPadding(px(12), 0, px(12), 0);
        TextView atras = texto("‹  Personalizar barra", 16);
        atras.setGravity(Gravity.CENTER_VERTICAL);
        atras.setOnClickListener(v -> cerrarOrganizador());
        titulo.addView(atras, new LinearLayout.LayoutParams(0, -1, 1));
        TextView listo = texto("Listo", 16);
        listo.setTextColor(0xFF00B57A);
        listo.setPadding(px(12), 0, 0, 0);
        listo.setOnClickListener(v -> cerrarOrganizador());
        titulo.addView(listo, -2, -1);
        todo.addView(titulo, new LinearLayout.LayoutParams(-1, px(44)));

        ArrayList<String> barra = enBarra();
        arribaOrg = new LinearLayout(teclado);
        arribaOrg.setWeightSum(MAXIMO);
        arribaOrg.setBackground(redondo(0xFF222329));
        arribaOrg.setMinimumHeight(px(86));
        for (String id : barra) arrastrable(arribaOrg, id, margen());
        todo.addView(arribaOrg, new LinearLayout.LayoutParams(-1, -2));

        TextView ayuda = texto("Arrastra para organizar o agregar", 13);
        ayuda.setPadding(0, px(8), 0, 0);
        todo.addView(ayuda);

        LinearLayout linea = null;
        int n = 0;
        for (String id : TODOS) {
            if (barra.contains(id)) continue;
            if (n++ % 4 == 0) {
                linea = new LinearLayout(teclado);
                linea.setWeightSum(4);
                todo.addView(linea, new LinearLayout.LayoutParams(-1, -2));
            }
            arrastrable(linea, id, margen());
        }
    }

    private void arrastrable(LinearLayout padre, String id,
            LinearLayout.LayoutParams lugar) {
        View carta = carta(id);
        padre.addView(carta, lugar);
        carta.setOnTouchListener(new View.OnTouchListener() {
            private float x0, y0;
            private boolean movido;
            private View copia;
            private int destino = -1;

            public boolean onTouch(View v, MotionEvent e) {
                if (organizador == null) return false;
                int accion = e.getActionMasked();
                float dx = e.getRawX() - x0;
                float dy = e.getRawY() - y0;
                if (accion == MotionEvent.ACTION_DOWN) {
                    x0 = e.getRawX();
                    y0 = e.getRawY();
                    movido = false;
                    destino = -1;
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80);
                } else if (accion == MotionEvent.ACTION_MOVE) {
                    if (!movido && Math.hypot(dx, dy) > px(8)) {
                        movido = true;
                        copia = carta(id);
                        int[] a = new int[2];
                        int[] b = new int[2];
                        v.getLocationInWindow(a);
                        organizador.getLocationInWindow(b);
                        FrameLayout.LayoutParams p =
                            new FrameLayout.LayoutParams(
                                v.getWidth(), v.getHeight());
                        p.leftMargin = a[0] - b[0];
                        p.topMargin = a[1] - b[1];
                        organizador.addView(copia, p);
                        copia.animate().scaleX(1.15f).scaleY(1.15f)
                            .setDuration(120);
                        copia.setElevation(px(8));
                        v.setAlpha(0.25f);
                    }
                    if (movido) {
                        copia.setTranslationX(dx);
                        copia.setTranslationY(dy);
                        abrirHueco(e.getRawX(), e.getRawY(), v);
                    }
                } else if (accion == MotionEvent.ACTION_UP) {
                    ArrayList<String> ids = enBarra();
                    boolean estaba = ids.contains(id);
                    if (!movido) {
                        // un toque también la sube o la baja
                        if (estaba) ids.remove(id);
                        else if (ids.size() < MAXIMO) ids.add(id);
                    } else if (destino >= 0) {
                        ids.remove(id);
                        if (ids.size() < MAXIMO) {
                            ids.add(Math.min(destino, ids.size()), id);
                        } else {
                            avisar("La barra admite " + MAXIMO);
                            return terminar();
                        }
                    } else {
                        ids.remove(id);
                    }
                    guardarBarra(ids);
                    return terminar();
                } else if (accion == MotionEvent.ACTION_CANCEL) {
                    terminar();
                }
                return true;
            }

            // los vecinos se apartan para mostrar dónde va a caer
            private void abrirHueco(float x, float y, View propia) {
                int[] a = new int[2];
                arribaOrg.getLocationOnScreen(a);
                boolean encima = y < a[1] + arribaOrg.getHeight() + px(20);
                float ancho = arribaOrg.getWidth() / (float) MAXIMO;
                int nuevo = -1;
                if (encima) {
                    int otros = arribaOrg.getChildCount()
                        - (propia.getParent() == arribaOrg ? 1 : 0);
                    nuevo = Math.max(0,
                        Math.min(otros, (int) ((x - a[0]) / ancho)));
                }
                if (nuevo == destino) return;
                destino = nuevo;
                int orden = 0;
                for (int i = 0; i < arribaOrg.getChildCount(); i++) {
                    View h = arribaOrg.getChildAt(i);
                    if (h == propia) continue;
                    int lugar = destino >= 0 && orden >= destino
                        ? orden + 1 : orden;
                    h.animate().translationX((lugar - i) * ancho)
                        .setDuration(160);
                    orden++;
                }
            }

            private boolean terminar() {
                organizador.post(() -> {
                    if (organizador == null) return;
                    llenarFila();
                    pintarOrganizador();
                });
                return true;
            }
        });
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
        cerrarOrganizador();
        if (menu == null || menu.getVisibility() != View.VISIBLE) return;
        puntos.setText("⋯");
        menu.animate().alpha(0f).translationY(px(60)).setDuration(160)
            .withEndAction(() -> menu.setVisibility(View.GONE));
    }

    void mostrarFila() {
        fila.setVisibility(View.VISIBLE);
    }

    boolean abierto() {
        return organizador != null
            || menu != null && menu.getVisibility() == View.VISIBLE;
    }
}
