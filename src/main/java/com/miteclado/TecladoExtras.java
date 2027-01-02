package com.miteclado;

import android.widget.PopupWindow;
import android.widget.ImageView;
import android.widget.AbsListView;
import android.graphics.drawable.shapes.PathShape;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Path;
import java.util.List;
import java.util.HashMap;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Paint;
import android.widget.ArrayAdapter;
import android.widget.GridView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import org.json.JSONArray;

public class TecladoExtras extends TecladoCorrector {

    private FrameLayout panel;
    private Portapapeles porta;

    void mostrarHerramientas() {
        herramientas.mostrarFila();
    }

    @Override
    public InputConnection getCurrentInputConnection() {
        if (porta != null && porta.escribiendo != null) {
            return porta.escribiendo;
        }
        return super.getCurrentInputConnection();
    }
    private Ajustador ajustador;
    private Barra herramientas;

    View base() {
        return base;
    }

    void cerrarPaneles() {
        if (porta != null) porta.cerrar();
        if (globoTonos != null) globoTonos.dismiss();
        if (panelEmojis != null) panelEmojis.setVisibility(View.GONE);
    }
    private android.content.SharedPreferences.OnSharedPreferenceChangeListener
        alAjustar;
    private LinearLayout panelEmojis;
    private GridView rejilla;
    private View base;
    private final ArrayList<ArrayList<String>> grupos = new ArrayList<>();

    private void cargarEmojis() {
        if (!grupos.isEmpty()) return;
        Paint pincel = new Paint();
        ArrayList<String> grupo = null;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                getAssets().open("emojis.txt"), "UTF-8"))) {
            String linea;
            while ((linea = r.readLine()) != null) {
                if (linea.startsWith("# group:")) {
                    grupo = null;
                    if (!linea.contains("Component")) {
                        grupo = new ArrayList<>();
                        grupos.add(grupo);
                    }
                } else if (linea.contains("; fully-qualified")
                        && linea.contains("skin tone")) {
                    guardarTono(linea, pincel);
                } else if (grupo != null && !linea.startsWith("#")
                        && linea.contains("; fully-qualified")
                        && !linea.contains("skin tone")) {
                    StringBuilder e = new StringBuilder();
                    String codigos = linea.substring(0, linea.indexOf(';'));
                    for (String c : codigos.trim().split(" ")) {
                        e.appendCodePoint(Integer.parseInt(c, 16));
                    }
                    if (pincel.hasGlyph(e.toString())) grupo.add(e.toString());
                }
            }
        } catch (Exception e) {
            grupos.clear();
        }
    }

    private final HashMap<String, ArrayList<String>> tonos = new HashMap<>();

    private static String sinTono(String e) {
        return e.replaceAll("[\\x{1F3FB}-\\x{1F3FF}\\x{FE0F}]", "");
    }

    private void guardarTono(String linea, Paint pincel) {
        StringBuilder e = new StringBuilder();
        String unico = null;
        for (String c : linea.substring(0, linea.indexOf(';'))
                .trim().split(" ")) {
            int n = Integer.parseInt(c, 16);
            if (n >= 0x1F3FB && n <= 0x1F3FF) {
                if (unico != null && !unico.equals(c)) return;
                unico = c;
            }
            e.appendCodePoint(n);
        }
        if (!pincel.hasGlyph(e.toString())) return;
        tonos.computeIfAbsent(sinTono(e.toString()), k -> new ArrayList<>())
            .add(e.toString());
    }

    private List<String> buscarEmojis(String consulta) {
        List<String> r = new ArrayList<>();
        String[] pedidas = consulta.trim().split(" +");
        Paint pincel = new Paint();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                getAssets().open("emojis_es.txt"), "UTF-8"))) {
            String linea;
            while ((linea = in.readLine()) != null && r.size() < 40) {
                int corte = linea.indexOf('|');
                String palabras = " " + linea.substring(corte + 1);
                boolean va = true;
                for (String q : pedidas) va &= palabras.contains(" " + q);
                String emoji = linea.substring(0, corte);
                if (va && pincel.hasGlyph(emoji)) r.add(emoji);
            }
        } catch (Exception e) {
            android.util.Log.w("PressKey", "sin nombres de emojis", e);
        }
        return r;
    }

    private void abrirBusquedaEmojis() {
        panelEmojis.setVisibility(View.GONE);
        porta.abrirBuscador(
                q -> q.isEmpty() ? recientes() : buscarEmojis(q), 24,
                emoji -> {
            // va a la app y el buscador sigue abierto
            InputConnection buscador = porta.escribiendo;
            porta.escribiendo = null;
            usar(emoji);
            porta.escribiendo = buscador;
        }, this::abrirEmojis);
    }

    private ArrayList<String> recientes() {
        ArrayList<String> r = new ArrayList<>();
        for (String e : getSharedPreferences("emojis", 0)
                .getString("r", "").split(" ")) {
            if (!e.isEmpty()) r.add(e);
        }
        return r;
    }

    private void usar(String emoji) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(emoji, 1);
        ArrayList<String> r = recientes();
        r.remove(emoji);
        r.add(0, emoji);
        while (r.size() > 32) r.remove(32);
        getSharedPreferences("emojis", 0).edit()
            .putString("r", String.join(" ", r)).apply();
    }

    private static final int COLUMNAS = 9;
    private final ArrayList<String> todosEmojis = new ArrayList<>();
    private final int[] inicio = new int[9];
    private final IconoEmoji[] pestanas = new IconoEmoji[9];
    private final View[] rayas = new View[9];
    private PopupWindow globoTonos;
    private boolean soloRecientes;
    private int categoria;
    private float toqueX, toqueY;
    private long toqueHora;
    private boolean arrastrando, vertical, moviendoLista;

    // la lista sigue el dedo y, al soltar, pasa de categoría o regresa
    private boolean deslizar(View v, MotionEvent e) {
        // posiciones en la pantalla: las de la vista cambian al moverla
        float dx = e.getRawX() - toqueX, dy = e.getRawY() - toqueY;
        int accion = e.getActionMasked();
        if (accion == MotionEvent.ACTION_DOWN) {
            v.animate().cancel();
            v.setTranslationX(0);
            v.setAlpha(1f);
            toqueX = e.getRawX();
            toqueY = e.getRawY();
            toqueHora = e.getEventTime();
            arrastrando = false;
            vertical = false;
            return false;
        }
        if (accion == MotionEvent.ACTION_MOVE && !arrastrando && !vertical) {
            // se decide una sola vez si el gesto es de lado o de subir
            if (Math.abs(dx) > px(12) && Math.abs(dx) > Math.abs(dy)) {
                arrastrando = true;
                MotionEvent anular = MotionEvent.obtain(e);
                anular.setAction(MotionEvent.ACTION_CANCEL);
                v.onTouchEvent(anular); // ya no cuenta como toque
                anular.recycle();
            } else if (Math.abs(dy) > px(12)) {
                vertical = true;
            }
        }
        if (!arrastrando) return false;
        int paso = dx < 0 ? 1 : -1;
        int n = categoria + paso;
        boolean hay = n >= 0 && n <= 8
            && (n != 0 || !recientes().isEmpty());
        if (accion == MotionEvent.ACTION_MOVE) {
            v.setTranslationX(hay ? dx : dx / 4);
            return true;
        }
        if (accion != MotionEvent.ACTION_UP
                && accion != MotionEvent.ACTION_CANCEL) return true;
        arrastrando = false;
        boolean rapido = Math.abs(dx) > px(30)
            && e.getEventTime() - toqueHora < 250;
        if (accion == MotionEvent.ACTION_UP && hay
                && (rapido || Math.abs(dx) > v.getWidth() / 4f)) {
            v.animate().translationX(-paso * v.getWidth()).alpha(0.3f)
                .setDuration(110).withEndAction(() -> {
                    irA(n);
                    v.setTranslationX(paso * v.getWidth());
                    v.animate().translationX(0).alpha(1f).setDuration(160);
                });
        } else {
            v.animate().translationX(0).setDuration(160);
        }
        return true;
    }

    // una sola lista para deslizar; cada categoría empieza en fila nueva
    private void llenarRejilla(boolean solo) {
        soloRecientes = solo;
        todosEmojis.clear();
        for (int n = 0; n < 9; n++) {
            inicio[n] = todosEmojis.size();
            if (solo) {
                if (n == 0) todosEmojis.addAll(recientes());
            } else if (n == 0) {
                continue;
            } else if (n == 1) { // caras y personas juntas
                for (int g = 0; g < 2 && g < grupos.size(); g++) {
                    todosEmojis.addAll(grupos.get(g));
                }
            } else if (n < grupos.size()) {
                todosEmojis.addAll(grupos.get(n));
            }
            while (todosEmojis.size() % COLUMNAS != 0) todosEmojis.add("");
        }
        ((ArrayAdapter<?>) rejilla.getAdapter()).notifyDataSetChanged();
    }

    private void marcar(int n) {
        categoria = n;
        for (int i = 0; i < 9; i++) {
            pestanas[i].elegir(i == n);
            rayas[i].setVisibility(i == n ? View.VISIBLE : View.INVISIBLE);
        }
    }

    // el reloj muestra solo los recientes; los demás, la lista completa
    private void irA(int n) {
        moviendoLista = false;
        llenarRejilla(n == 0);
        // sin reiniciar el adaptador, la rejilla ignora el salto y
        // se queda donde estaba
        rejilla.setAdapter(rejilla.getAdapter());
        rejilla.setSelection(inicio[n]);
        marcar(n);
    }

    private static String sinColor(String e) {
        return e.replaceAll("[\\x{1F3FB}-\\x{1F3FF}]", "");
    }

    // el emoji con el último tono que elegiste
    private String preferido(String e) {
        return e.isEmpty() ? e : getSharedPreferences("emojis", 0)
            .getString("t" + sinTono(e), e);
    }

    // triangulito de la esquina: este emoji tiene tonos
    private Drawable esquina() {
        Path f = new Path();
        f.moveTo(px(8), 0);
        f.lineTo(px(8), px(8));
        f.lineTo(0, px(8));
        f.close();
        ShapeDrawable d = new ShapeDrawable(new PathShape(f, px(8), px(8)));
        d.getPaint().setColor(0xFF777A82);
        d.setIntrinsicWidth(px(6));
        d.setIntrinsicHeight(px(6));
        return d;
    }

    private void mostrarTonos(View celda, String e) {
        ArrayList<String> variantes = tonos.get(sinTono(e));
        if (variantes == null) return;
        ArrayList<String> lista = new ArrayList<>(variantes);
        lista.add(0, sinColor(e));
        LinearLayout fila = new LinearLayout(this);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(0xFF34363F);
        fondo.setCornerRadius(px(10));
        fila.setBackground(fondo);
        fila.setPadding(px(4), px(4), px(4), px(4));
        for (String v : lista) {
            TextView t = texto(v, 26);
            t.setPadding(px(4), 0, px(4), 0);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(x -> {
                getSharedPreferences("emojis", 0).edit()
                    .putString("t" + sinTono(e), v).apply();
                usar(v);
                globoTonos.dismiss();
                ((ArrayAdapter<?>) rejilla.getAdapter())
                    .notifyDataSetChanged();
            });
            fila.addView(t, new LinearLayout.LayoutParams(px(40), px(44)));
        }
        globoTonos = new PopupWindow(fila, -2, -2);
        globoTonos.setOutsideTouchable(true);
        globoTonos.setBackgroundDrawable(new ColorDrawable(0));
        int ancho = px(40) * lista.size() + px(8);
        globoTonos.showAsDropDown(celda, (celda.getWidth() - ancho) / 2,
            -celda.getHeight() - px(54));
    }

    private void abrirEmojis() {
        cargarEmojis();
        panelEmojis.getLayoutParams().height = base.getHeight()
            - ((ViewGroup) base).getChildAt(1).getPaddingBottom();
        panelEmojis.setVisibility(View.VISIBLE);
        panelEmojis.requestLayout();
        irA(recientes().isEmpty() ? 1 : 0);
    }

    private LinearLayout crearPanelEmojis() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundColor(0xFF1B1D22);
        // que ningún toque pase a las teclas que están debajo
        p.setClickable(true);

        LinearLayout arriba = new LinearLayout(this);
        arriba.setGravity(Gravity.CENTER_VERTICAL);
        TextView atras = texto("", 16);
        atras.setCompoundDrawables(
            Temas.dibujo(this, R.drawable.ic_atras, 0xFFFFFFFF, 22),
            null, null, null);
        atras.setPadding(px(12), px(6), px(12), px(6));
        atras.setOnClickListener(v -> p.setVisibility(View.GONE));
        arriba.addView(atras);
        TextView titulo = texto("Emoji", 15);
        IconoEmoji cara = new IconoEmoji(1, px(20));
        cara.elegir(true);
        titulo.setCompoundDrawables(cara, null, null, null);
        titulo.setCompoundDrawablePadding(px(6));
        GradientDrawable verde = new GradientDrawable();
        verde.setColor(0xFF00B57A);
        LayerDrawable subrayado =
            new LayerDrawable(new Drawable[] {verde});
        subrayado.setLayerGravity(0, Gravity.BOTTOM);
        subrayado.setLayerHeight(0, px(2));
        titulo.setBackground(subrayado);
        arriba.addView(titulo);
        p.addView(arriba, new LinearLayout.LayoutParams(-1, px(38)));

        TextView buscar = texto("Buscar emojis", 14);
        buscar.setTextColor(0xFF9A9CA3);
        buscar.setGravity(Gravity.CENTER_VERTICAL);
        buscar.setPadding(px(12), 0, px(12), 0);
        buscar.setCompoundDrawables(
            Temas.dibujo(this, R.drawable.ic_buscar, 0xFF9A9CA3, 16),
            null, null, null);
        buscar.setCompoundDrawablePadding(px(8));
        GradientDrawable pastilla = new GradientDrawable();
        pastilla.setColor(0xFF2A2C33);
        pastilla.setCornerRadius(px(17));
        buscar.setBackground(pastilla);
        buscar.setOnClickListener(v -> abrirBusquedaEmojis());
        LinearLayout.LayoutParams lb =
            new LinearLayout.LayoutParams(-1, px(32));
        lb.setMargins(px(8), px(2), px(8), px(4));
        p.addView(buscar, lb);

        rejilla = new GridView(this);
        rejilla.setNumColumns(COLUMNAS);
        rejilla.setAdapter(
                new ArrayAdapter<String>(this, 0, todosEmojis) {
            @Override
            public View getView(int i, View vieja, ViewGroup padre) {
                TextView t = vieja == null ? texto("", 25) : (TextView) vieja;
                t.setPadding(0, px(5), 0, px(5));
                t.setGravity(Gravity.CENTER);
                t.setHeight(px(44));
                String e = getItem(i);
                t.setText(preferido(e));
                boolean conTonos =
                    !e.isEmpty() && tonos.containsKey(sinTono(e));
                t.setForeground(conTonos ? esquina() : null);
                t.setForegroundGravity(Gravity.BOTTOM | Gravity.RIGHT);
                return t;
            }
        });
        rejilla.setOnItemClickListener((a, v, i, id) -> {
            String e = ((TextView) v).getText().toString();
            if (!e.isEmpty()) usar(e);
        });
        rejilla.setOnItemLongClickListener((a, v, i, id) -> {
            mostrarTonos(v, todosEmojis.get(i));
            return true;
        });
        rejilla.setOnTouchListener(this::deslizar);
        rejilla.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView v, int estado) {
                moviendoLista = estado != SCROLL_STATE_IDLE;
            }

            @Override
            public void onScroll(AbsListView v, int primero, int visibles,
                    int total) {
                if (!moviendoLista || soloRecientes || total == 0 || rayas[8] == null) return;
                int n = 0;
                for (int i = 1; i < 9; i++) {
                    if (inicio[i] <= primero) n = i;
                }
                marcar(n);
            }
        });
        p.addView(rejilla, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout abajo = new LinearLayout(this);
        abajo.setGravity(Gravity.CENTER_VERTICAL);
        TextView abc = texto("abc", 14);
        abc.setPadding(0, 0, 0, 0);
        abc.setGravity(Gravity.CENTER);
        abc.setOnClickListener(v -> p.setVisibility(View.GONE));
        abajo.addView(abc, new LinearLayout.LayoutParams(0, -1, 1.4f));
        for (int i = 0; i < 9; i++) {
            int n = i;
            FrameLayout boton = new FrameLayout(this);
            pestanas[i] = new IconoEmoji(i, px(20));
            ImageView icono = new ImageView(this);
            icono.setImageDrawable(pestanas[i]);
            icono.setScaleType(ImageView.ScaleType.CENTER);
            boton.addView(icono, new FrameLayout.LayoutParams(-1, -1));
            rayas[i] = new View(this);
            rayas[i].setBackgroundColor(0xFF00B57A);
            rayas[i].setVisibility(View.INVISIBLE);
            boton.addView(rayas[i], new FrameLayout.LayoutParams(px(20),
                px(2), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            boton.setOnClickListener(v -> {
                irA(n);
            });
            abajo.addView(boton, new LinearLayout.LayoutParams(0, -1, 1));
        }
        TextView borrarUno = texto("", 18);
        borrarUno.setPadding(0, 0, 0, 0);
        borrarUno.setForeground(
            Temas.dibujo(this, R.drawable.ic_borrar, 0xFFFFFFFF, 22));
        borrarUno.setForegroundGravity(Gravity.CENTER);
        borrarUno.setOnClickListener(
            v -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL));
        abajo.addView(borrarUno,
            new LinearLayout.LayoutParams(0, -1, 1.4f));
        p.addView(abajo, new LinearLayout.LayoutParams(-1, px(42)));
        p.setVisibility(View.GONE);
        return p;
    }

    private int px(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void iconos(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            String nombre = null;
            switch (t.getText().toString()) {
                case "⇧": nombre = fijo ? "ic_mayus_fijo"
                    : mayus ? "ic_mayus_normal" : "ic_mayus"; break;
                case "⌫": nombre = "ic_borrar"; break;
                case "↵": nombre = "ic_enter"; break;
                case "☺": nombre = "ic_voz"; break;
                case "📋": nombre = "ic_portapapeles"; break;
                case "🎤": nombre = "ic_emoji"; break;
            }
            if (nombre == null) return;
            if (t.getText().toString().equals("☺")) t.setTag("emoji");
            int id = getResources().getIdentifier(
                nombre, "drawable", getPackageName());
            if (id == 0) return;
            Drawable d = getDrawable(id).mutate();
            d.setTint(t.getCurrentTextColor());
            t.setText("");
            t.setForeground(d);
            t.setForegroundGravity(Gravity.CENTER);
            if (esTeclaEmoji(t)) {
                t.setOnTouchListener((w, e) -> {
                    if (e.getAction() == MotionEvent.ACTION_UP) abrirEmojis();
                    return true;
                });
            }
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                iconos(g.getChildAt(i));
            }
        }
    }

    private boolean esTeclaEmoji(View t) {
        return "emoji".equals(t.getTag());
    }

    private void revisarAjuste() {
        if (ajustador == null) return;
        ajustador.setVisibility(Ajustador.datos(this).contains("ajustando")
            ? View.VISIBLE : View.GONE);
        // reserva de una vez el alto máximo para no redimensionar
        // la ventana mientras se arrastra
        View capa = (View) ajustador.getParent();
        if (capa != null) {
            int abajo = areaTeclas().getRootView() == null ? 0
                : ((View) areaTeclas().getParent()).getPaddingBottom();
            capa.setMinimumHeight(
                ajustador.getVisibility() == View.VISIBLE
                    ? px(42 + Barra.ALTO + Ajustador.MAXIMO) + abajo : 0);
            capa.requestLayout();
        }
        ajustador.invalidate();
        ajustador.post(ajustador::invalidate);
    }

    private ClipboardManager portapapeles() {
        return (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        portapapeles().addPrimaryClipChangedListener(this::capturar);
    }

    private static boolean esClave(int tipo) {
        int clase = tipo & android.text.InputType.TYPE_MASK_CLASS;
        int v = tipo & android.text.InputType.TYPE_MASK_VARIATION;
        if (clase == android.text.InputType.TYPE_CLASS_NUMBER) {
            return v == android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        }
        return clase == android.text.InputType.TYPE_CLASS_TEXT
            && (v == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            || v == android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || v == android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
    }

    private void capturar() {
        if (Barra.incognito(this)) return;
        // lo copiado desde un campo de contraseña no se guarda
        android.view.inputmethod.EditorInfo campo = getCurrentInputEditorInfo();
        if (campo != null && esClave(campo.inputType)) return;
        ClipData c = portapapeles().getPrimaryClip();
        if (c == null || c.getItemCount() == 0) return;
        if (c.getDescription().getExtras() != null
                && c.getDescription().getExtras().getBoolean(
                    "android.content.extra.IS_SENSITIVE")) return;
        CharSequence t = c.getItemAt(0).getText();
        if (t == null || t.toString().trim().isEmpty()) return;
        Portapapeles.capturar(this, t.toString());
        sugerirCopiado(t.toString());
    }

    private TextView texto(String s, int tamano) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamano);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(px(14), px(10), px(14), px(10));
        return t;
    }

    private void dictar() {
        InputMethodManager imm =
            (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        for (InputMethodInfo m : imm.getEnabledInputMethodList()) {
            for (InputMethodSubtype s :
                    imm.getEnabledInputMethodSubtypeList(m, true)) {
                if ("voice".equals(s.getMode())) {
                    switchInputMethod(m.getId(), s);
                    return;
                }
            }
        }
        Toast.makeText(this, "Activa el dictado por voz de Google",
            Toast.LENGTH_LONG).show();
    }

    private boolean sobreEspacio(View v, float x, float y) {
        if (v instanceof TextView
                && "espacio".contentEquals(((TextView) v).getText())) {
            int[] p = new int[2];
            v.getLocationOnScreen(p);
            return x >= p[0] && x <= p[0] + v.getWidth()
                && y >= p[1] && y <= p[1] + v.getHeight();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (sobreEspacio(g.getChildAt(i), x, y)) return true;
            }
        }
        return false;
    }

    @Override
    public View onCreateInputView() {
        LinearLayout caja = (LinearLayout) super.onCreateInputView();
        porta = new Portapapeles(this);
        herramientas = new Barra(this);
        herramientas.montar(caja, () -> {
            cerrarPaneles();
            porta.pintar();
            panel.getLayoutParams().height = caja.getHeight()
                - caja.getChildAt(1).getPaddingBottom();
            panel.setVisibility(View.VISIBLE);
            panel.requestLayout();
            panel.setAlpha(0f);
            panel.setTranslationY(px(60));
            panel.animate().alpha(1f).translationY(0).setDuration(220);
        }, this::dictar);

        FrameLayout capa = new FrameLayout(this) {
            private float inicio;
            private boolean enEspacio, moviendo;
            private final Gestos gestos = new Gestos(TecladoExtras.this,
                    new Gestos.Accion() {
                @Override
                public void palabra(java.util.Map<Character, float[]> t,
                        float ancho, List<float[]> dedo) {
                    String p = deFlujo(t, ancho, dedo);
                    if (p != null) escribirDeslizada(p);
                }

                @Override
                public void borrarPalabra() {
                    TecladoExtras.this.borrarPalabra();
                }

                @Override
                public void ocultar() {
                    requestHideSelf(0);
                }
            });

            // solo sobre el teclado normal, sin paneles encima
            private boolean libre() {
                return ajustador.getVisibility() != View.VISIBLE
                    && panel.getVisibility() != View.VISIBLE
                    && !herramientas.abierto()
                    && panelEmojis.getVisibility() != View.VISIBLE;
            }

            @Override
            protected void dispatchDraw(android.graphics.Canvas c) {
                super.dispatchDraw(c);
                gestos.dibujar(c, this);
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    inicio = e.getX();
                    moviendo = false;
                    enEspacio = opcion("cursor", true)
                        && ajustador.getVisibility() != View.VISIBLE
                        && panel.getVisibility() != View.VISIBLE
                        && !herramientas.abierto()
                        && panelEmojis.getVisibility() != View.VISIBLE
                        && sobreEspacio(this, e.getRawX(), e.getRawY());
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                        && enEspacio && Math.abs(e.getX() - inicio) > px(16)) {
                    moviendo = true;
                    inicio = e.getX();
                }
                int modo = libre() ? getSharedPreferences("diseno", 0)
                    .getInt("gesto", 0) : 0;
                return gestos.mirar(e, modo, filasDeTeclas()) || moviendo;
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                if (gestos.activo()) {
                    gestos.seguir(e, this);
                    return true;
                }
                if (moviendo
                        && e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    while (Math.abs(e.getX() - inicio) >= px(12)) {
                        boolean derecha = e.getX() > inicio;
                        sendDownUpKeyEvents(derecha
                            ? KeyEvent.KEYCODE_DPAD_RIGHT
                            : KeyEvent.KEYCODE_DPAD_LEFT);
                        inicio += derecha ? px(12) : -px(12);
                    }
                }
                return true;
            }
        };
        panel = porta.vista();
        capa.addView(caja, new FrameLayout.LayoutParams(-1, -2,
            Gravity.BOTTOM));
        capa.addView(panel, new FrameLayout.LayoutParams(-1, 0));
        base = caja;
        panelEmojis = crearPanelEmojis();
        capa.addView(panelEmojis, new FrameLayout.LayoutParams(-1, 0));
        capa.getViewTreeObserver().addOnPreDrawListener(() -> {
            iconos(capa);
            return true;
        });
        herramientas.crearMenu(capa);
        ajustador = new Ajustador(this);
        capa.addView(ajustador, new FrameLayout.LayoutParams(-1, -1));
        alAjustar = (d, clave) -> revisarAjuste();
        Ajustador.datos(this)
            .registerOnSharedPreferenceChangeListener(alAjustar);
        revisarAjuste();
        return capa;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        // el marco de ajuste nunca aparece en otras aplicaciones
        if (!getPackageName().equals(info.packageName)) {
            Ajustador.datos(this).edit().remove("ajustando").apply();
        }
        revisarAjuste();
        if (porta != null) porta.cerrar();
        if (panelEmojis != null) panelEmojis.setVisibility(View.GONE);
        if (herramientas != null) herramientas.cerrar();
    }
}
