package com.miteclado;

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
        if (panelEmojis != null) panelEmojis.setVisibility(View.GONE);
    }
    private android.content.SharedPreferences.OnSharedPreferenceChangeListener
        alAjustar;
    private LinearLayout panelEmojis;
    private GridView rejilla;
    private View base;
    private final ArrayList<ArrayList<String>> grupos = new ArrayList<>();
    private static final String[] PESTANAS = {
        "🕘", "😀", "👋", "🐶", "🍔", "🚗", "⚽", "💡", "🔣", "🏁"};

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
        porta.abrirBuscador(this::buscarEmojis, 24, emoji -> {
            porta.cerrar();
            usar(emoji);
            abrirEmojis();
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

    private void mostrarGrupo(int n) {
        ArrayList<String> datos = n == 0 ? recientes()
            : n <= grupos.size() ? grupos.get(n - 1) : new ArrayList<>();
        mostrarEmojis(datos);
    }

    private void mostrarEmojis(ArrayList<String> datos) {
        rejilla.setAdapter(new ArrayAdapter<String>(this, 0, datos) {
            @Override
            public View getView(int i, View vieja, ViewGroup padre) {
                TextView t = vieja == null ? texto("", 26) : (TextView) vieja;
                t.setPadding(0, px(6), 0, px(6));
                t.setGravity(Gravity.CENTER);
                t.setText(getItem(i));
                return t;
            }
        });
    }

    private void abrirEmojis() {
        cargarEmojis();
        panelEmojis.getLayoutParams().height = base.getHeight()
            - ((ViewGroup) base).getChildAt(1).getPaddingBottom();
        panelEmojis.setVisibility(View.VISIBLE);
        panelEmojis.requestLayout();
        mostrarGrupo(recientes().isEmpty() ? 1 : 0);
    }

    private LinearLayout crearPanelEmojis() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundColor(0xFF1B1D22);
        rejilla = new GridView(this);
        rejilla.setNumColumns(8);
        rejilla.setOnItemClickListener((a, v, i, id) ->
            usar(((TextView) v).getText().toString()));
        // dejar presionado muestra los tonos de piel
        rejilla.setOnItemLongClickListener((a, v, i, id) -> {
            String e = ((TextView) v).getText().toString();
            ArrayList<String> variantes = tonos.get(sinTono(e));
            if (variantes == null) return false;
            ArrayList<String> todos = new ArrayList<>(variantes);
            todos.add(0, e.replaceAll("[\\x{1F3FB}-\\x{1F3FF}]", ""));
            mostrarEmojis(todos);
            return true;
        });
        p.addView(rejilla, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout abajo = new LinearLayout(this);
        for (int i = -1; i <= PESTANAS.length; i++) {
            int n = i;
            String s = i < 0 ? "ABC"
                : i == PESTANAS.length ? "⌫" : PESTANAS[i];
            TextView t = texto(s, i < 0 ? 13 : 18);
            t.setPadding(0, 0, 0, 0);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> {
                if (n < 0) p.setVisibility(View.GONE);
                else if (n == PESTANAS.length) {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                } else mostrarGrupo(n);
            });
            abajo.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
        TextView lupa = texto("🔍", 18);
        lupa.setPadding(0, 0, 0, 0);
        lupa.setGravity(Gravity.CENTER);
        lupa.setOnClickListener(v -> abrirBusquedaEmojis());
        abajo.addView(lupa, 1, new LinearLayout.LayoutParams(0, -1, 1));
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

    private void capturar() {
        if (Barra.incognito(this)) return;
        ClipData c = portapapeles().getPrimaryClip();
        if (c == null || c.getItemCount() == 0) return;
        if (c.getDescription().getExtras() != null
                && c.getDescription().getExtras().getBoolean(
                    "android.content.extra.IS_SENSITIVE")) return;
        CharSequence t = c.getItemAt(0).getText();
        if (t == null || t.toString().trim().isEmpty()) return;
        Portapapeles.capturar(this, t.toString());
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
                return moviendo;
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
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
