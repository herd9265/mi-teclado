package com.miteclado;

import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;

public class TecladoCorrector extends TecladoService {

    private volatile HashMap<String, Integer> cuentas = new HashMap<>();
    private volatile HashMap<String, String> acentos = new HashMap<>();
    private volatile ArrayList<String> palabras = new ArrayList<>();
    private volatile ArrayList<String> planas = new ArrayList<>();
    private String cargado = "";
    private String paisCargado = "";
    private TextView idioma;
    private SharedPreferences.OnSharedPreferenceChangeListener alIdioma;
    private volatile boolean listo = false;
    private final TextView[] huecos = new TextView[3];
    private String original, corregida;
    private String copiado; // se ofrece un minuto, o hasta que escribas
    private long copiadoHora;

    void sugerirCopiado(String t) {
        copiado = t;
        copiadoHora = System.currentTimeMillis();
        sugerir();
    }

    private void mostrarCopiado() {
        boolean si = copiado != null && !privado()
            && System.currentTimeMillis() - copiadoHora < 60_000;
        for (int i = 0; i < huecos.length; i++) {
            huecos[i].setTag(null);
            huecos[i].setBackground(null);
            huecos[i].setCompoundDrawables(null, null, null, null);
            if (si) huecos[i].setText("");
        }
        if (!si) return;
        TextView h = huecos[1];
        float dp = getResources().getDisplayMetrics().density;
        String corto = copiado.trim().replace('\n', ' ');
        h.setText(corto.length() > 14 ? corto.substring(0, 14) + "…" : corto);
        h.setTag("copiado");
        GradientDrawable pastilla = new GradientDrawable();
        pastilla.setColor(0xFF34363F);
        pastilla.setCornerRadius(16 * dp);
        h.setBackground(pastilla);
        h.setPadding(Math.round(10 * dp), 0, Math.round(10 * dp), 0);
        h.setCompoundDrawables(Temas.dibujo(this, R.drawable.ic_portapapeles,
            0xFFFFFFFF, 16), null, null, null);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        cargar();
        alIdioma = (d, clave) -> {
            if ("idioma".equals(clave) || "idiomas".equals(clave)
                    || "pais".equals(clave)) {
                cargar();
                marcarIdioma();
                sugerir();
            }
        };
        getSharedPreferences("diseno", 0)
            .registerOnSharedPreferenceChangeListener(alIdioma);
    }

    private void cargar() {
        String codigo = Idiomas.actual(this);
        String pais = codigo.equals("es_419") ? Idiomas.pais(this) : "";
        if (codigo.equals(cargado) && pais.equals(paisCargado)) return;
        cargado = codigo;
        paisCargado = pais;
        String[] propias = pais.isEmpty()
            ? new String[0] : Idiomas.palabrasDelPais(this);
        String archivo = codigo.startsWith("es") ? "es" : codigo;
        listo = false;
        new Thread(() -> {
            HashMap<String, Integer> c = new HashMap<>();
            HashMap<String, String> a = new HashMap<>();
            ArrayList<String> pal = new ArrayList<>();
            ArrayList<String> pla = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(
                        getAssets().open(archivo + ".txt"), "UTF-8"))) {
                String linea;
                while ((linea = r.readLine()) != null) {
                    String[] p = linea.split(" ");
                    if (p.length < 2) continue;
                    String plana = plano(p[0]);
                    c.put(p[0], Integer.parseInt(p[1]));
                    pal.add(p[0]);
                    pla.add(plana);
                    if (!plana.equals(p[0])) a.putIfAbsent(plana, p[0]);
                }
            } catch (Exception e) {
                return;
            }
            for (String w : propias) {
                if (c.containsKey(w) && c.get(w) >= 800) continue;
                String plana = plano(w);
                if (!c.containsKey(w)) {
                    pal.add(w);
                    pla.add(plana);
                }
                c.put(w, 800);
                if (!plana.equals(w)) a.putIfAbsent(plana, w);
            }
            if (!codigo.equals(cargado) || !pais.equals(paisCargado)) return;
            cuentas = c;
            acentos = a;
            palabras = pal;
            planas = pla;
            listo = true;
        }).start();
    }

    private void marcarIdioma() {
        if (idioma == null) return;
        idioma.setText(Idiomas.actual(this).substring(0, 2).toUpperCase());
        idioma.setVisibility(Idiomas.activos(this).size() > 1
            ? View.VISIBLE : View.GONE);
    }

    private static String plano(String s) {
        boolean ascii = true;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) > 127) ascii = false;
        }
        if (ascii) return s;
        String d = Normalizer.normalize(
            s.replace('ñ', '\u0001'), Normalizer.Form.NFD);
        return d.replaceAll("\\p{M}", "").replace('\u0001', 'ñ');
    }

    private SharedPreferences memoria() {
        String c = Idiomas.actual(this);
        return getSharedPreferences(
            c.startsWith("es") ? "palabras" : "palabras_" + c, 0);
    }

    private int tipo() {
        EditorInfo i = getCurrentInputEditorInfo();
        return i == null ? 0 : i.inputType;
    }

    private boolean privado() {
        int v = tipo() & InputType.TYPE_MASK_VARIATION;
        return (tipo() & InputType.TYPE_MASK_CLASS)
                != InputType.TYPE_CLASS_TEXT
            || v == InputType.TYPE_TEXT_VARIATION_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    private boolean sinCorregir() {
        int v = tipo() & InputType.TYPE_MASK_VARIATION;
        return privado() || v == InputType.TYPE_TEXT_VARIATION_URI
            || v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
    }

    private static String ultima(CharSequence s) {
        if (s == null) return "";
        int i = s.length();
        while (i > 0 && Character.isLetter(s.charAt(i - 1))) i--;
        return s.subSequence(i, s.length()).toString();
    }

    private static String comoEscribio(String modelo, String p) {
        if (modelo.isEmpty() || !Character.isUpperCase(modelo.charAt(0))) {
            return p;
        }
        return Character.toUpperCase(p.charAt(0)) + p.substring(1);
    }

    // la palabra que corresponde al recorrido del dedo, o null
    String deFlujo(java.util.Map<Character, float[]> teclas, float ancho,
            java.util.List<float[]> dedo) {
        return listo ? Flujo.mejor(palabras, planas, cuentas, teclas,
            ancho, dedo) : null;
    }

    private int cuenta(String p) {
        return cuentas.getOrDefault(p, 0);
    }

    // sin tilde no son palabras en español: se corrigen siempre
    private static final String SIEMPRE = " aca mia jesus oir paris maria "
        + "america lider eramos angel angeles futbol frances ibamos estomago "
        + "vamonos dejenme muevanse manten cuidate apurate disculpame traeme "
        + "subtitulos africa via leon dragon reir beisbol berlin dolar jose "
        + "tambien ";
    private static final String PREGUNTAS =
        " que como donde cuando cual quien cuanto cuantos ";

    private boolean pregunta(CharSequence antes, String palabra) {
        String s = antes.toString();
        return s.substring(0, s.length() - palabra.length()).endsWith("¿");
    }

    // teclas pegadas en el teclado: el error más común al escribir rápido
    private boolean vecinas(char a, char b) {
        String[] filas = Diseno.LETRAS_DE[Math.max(0, Math.min(
            Diseno.LETRAS_DE.length - 1, Ajustador.datos(this)
                .getInt("disposicion", 0)))];
        float[] corre = {0f, 0.3f, 1.3f};
        float ax = -9, bx = -9;
        int ay = -9, by = -9;
        for (int f = 0; f < filas.length; f++) {
            String[] k = filas[f].split(" ");
            for (int i = 0; i < k.length; i++) {
                if (k[i].charAt(0) == a) { ax = i + corre[f]; ay = f; }
                if (k[i].charAt(0) == b) { bx = i + corre[f]; by = f; }
            }
        }
        return Math.abs(ay - by) <= 1 && Math.abs(ax - bx) <= 1.3f;
    }

    private String corregir(String escrita, boolean enPregunta) {
        String p = escrita.toLowerCase();
        // "=" marca las palabras que tú decidiste dejar así
        if (!listo || p.isEmpty() || memoria().contains("=" + p)) return p;
        boolean es = cargado.startsWith("es");
        String conAcento = acentos.get(plano(p));
        if (conAcento != null && !conAcento.equals(p)) {
            if (es && (SIEMPRE.contains(" " + p + " ")
                    || enPregunta && PREGUNTAS.contains(" " + p + " "))) {
                return conAcento;
            }
            if (cuenta(conAcento) > 10L * cuenta(p)) return conAcento;
        }
        if (es && cuenta(p) == 0 && p.length() > 4
                && (p.endsWith("cion") || p.endsWith("sion"))) {
            return p.substring(0, p.length() - 2) + "ón";
        }
        if (memoria().contains(p) || p.length() < 3 || cuenta(p) >= 20) {
            return p;
        }
        String abc = "abcdefghijklmnopqrstuvwxyz";
        for (char c : "ñáéíóúàèìòùâêîôûäëïöüãõçåøæßąćęłńśżźčěřšžășțğış"
                .toCharArray()) {
            if (cargado.startsWith("es") ? "ñáéíóú".indexOf(c) >= 0
                    : Idiomas.especial(this, String.valueOf(plano(
                        String.valueOf(c)).charAt(0))) != null) abc += c;
        }
        String mejor = p;
        long max = 0;
        for (int i = 0; i <= p.length(); i++) {
            String a = p.substring(0, i), b = p.substring(i);
            ArrayList<String> ideas = new ArrayList<>();
            if (!b.isEmpty()) ideas.add(a + b.substring(1));
            if (b.length() > 1) {
                ideas.add(a + b.charAt(1) + b.charAt(0) + b.substring(2));
            }
            for (char c : abc.toCharArray()) {
                ideas.add(a + c + b);
                if (!b.isEmpty()) ideas.add(a + c + b.substring(1));
            }
            for (String idea : ideas) {
                int n = cuenta(idea);
                if (n <= 50) continue;
                long puntos = n;
                if (i < p.length() && idea.length() == p.length()) {
                    char puesta = plano(idea.substring(i, i + 1)).charAt(0);
                    if (puesta == p.charAt(i)) puntos *= 10; // solo tilde
                    else if (vecinas(p.charAt(i), puesta)) puntos *= 5;
                }
                if (puntos > max) {
                    max = puntos;
                    mejor = idea;
                }
            }
        }
        return mejor;
    }

    private void aprender(String antes, String palabra) {
        if (Barra.incognito(this)) return;
        String p = palabra.toLowerCase();
        SharedPreferences m = memoria();
        SharedPreferences.Editor e = m.edit();
        if (cuenta(p) >= 20 || m.contains(p)) {
            e.putInt(p, m.getInt(p, 0) + 1);
        }
        String previa = ultima(antes.trim()).toLowerCase();
        if (!previa.isEmpty()) {
            String lista = p;
            for (String s : m.getString(">" + previa, "").split(" ")) {
                if (!s.isEmpty() && !s.equals(p)
                        && lista.split(" ").length < 3) lista += " " + s;
            }
            e.putString(">" + previa, lista);
        }
        e.apply();
    }

    @Override
    public InputConnection getCurrentInputConnection() {
        InputConnection base = super.getCurrentInputConnection();
        if (base == null) return null;
        return new InputConnectionWrapper(base, true) {
            private void cerrarPalabra() {
                if (sinCorregir() || !opcion("auto", true)) return;
                CharSequence antes = super.getTextBeforeCursor(60, 0);
                String palabra = ultima(antes);
                if (palabra.isEmpty()) return;
                String nueva = comoEscribio(palabra,
                    corregir(palabra, pregunta(antes, palabra)));
                if (!nueva.equalsIgnoreCase(palabra)) {
                    super.deleteSurroundingText(palabra.length(), 0);
                    super.commitText(nueva, 1);
                }
                original = null;
            }

            @Override
            public boolean performEditorAction(int accion) {
                cerrarPalabra();
                return super.performEditorAction(accion);
            }

            @Override
            public boolean sendKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && e.getAction() == KeyEvent.ACTION_DOWN) {
                    cerrarPalabra();
                }
                if (e.getKeyCode() == KeyEvent.KEYCODE_DEL
                        && e.getAction() == KeyEvent.ACTION_DOWN
                        && original != null && opcion("deshacer", true)) {
                    CharSequence antes = super.getTextBeforeCursor(60, 0);
                    if (antes != null
                            && antes.toString().endsWith(corregida)) {
                        String vieja = original;
                        original = null;
                        memoria().edit()
                            .putInt(vieja.toLowerCase(), 1)
                            .putInt("=" + vieja.toLowerCase(), 1).apply();
                        super.deleteSurroundingText(corregida.length(), 0);
                        super.commitText(vieja + corregida.substring(
                            corregida.length() - 1), 1);
                        return true;
                    }
                }
                return super.sendKeyEvent(e);
            }

            @Override
            public boolean commitText(CharSequence texto, int pos) {
                copiado = null; // al escribir se quita lo copiado
                String s = texto.toString();
                original = null;
                if (!s.isEmpty() && " .,;:!?\n".indexOf(s.charAt(0)) >= 0
                        && !sinCorregir()) {
                    CharSequence antes = super.getTextBeforeCursor(60, 0);
                    String palabra = ultima(antes);
                    if (!palabra.isEmpty()) {
                        String nueva = opcion("auto", true)
                            ? comoEscribio(palabra, corregir(
                                palabra, pregunta(antes, palabra)))
                            : palabra;
                        String escrita = palabra.toLowerCase();
                        if (s.equals(" ") && opcion("prediccion", false)
                                && cuenta(escrita) < 5000
                                && memoria().getInt(escrita, 0) < 3) {
                            for (TextView hueco : huecos) {
                                if (hueco == null || hueco.getTag() != null) continue;
                                String idea = hueco.getText().toString();
                                if (!idea.isEmpty() && !idea.startsWith("↶")
                                        && !idea.equalsIgnoreCase(palabra)) {
                                    nueva = idea;
                                    break;
                                }
                            }
                        }
                        if (!nueva.equalsIgnoreCase(palabra)) {
                            super.deleteSurroundingText(palabra.length(), 0);
                            super.commitText(nueva, 1);
                            original = palabra;
                            corregida = nueva + s;
                        }
                        aprender(antes.subSequence(0, antes.length()
                            - palabra.length()).toString(), nueva);
                    }
                }
                return super.commitText(texto, pos);
            }
        };
    }

    @Override
    public View onCreateInputView() {
        View teclado = super.onCreateInputView();
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        LinearLayout barra = new LinearLayout(this);
        barra.setBackgroundColor(0xFF1B1D22);
        int alto = Math.round(
            42 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < 3; i++) {
            huecos[i] = new TextView(this);
            huecos[i].setTextColor(0xFFFFFFFF);
            huecos[i].setTextSize(17);
            huecos[i].setGravity(Gravity.CENTER);
            huecos[i].setSingleLine(true);
            huecos[i].setOnClickListener(v -> elegir((TextView) v));
            barra.addView(huecos[i],
                new LinearLayout.LayoutParams(0, -1, 1));
        }
        idioma = new TextView(this);
        idioma.setTextColor(0xFF00B57A);
        idioma.setTextSize(14);
        idioma.setGravity(Gravity.CENTER);
        idioma.setOnClickListener(v -> Idiomas.siguiente(this));
        barra.addView(idioma, 0,
            new LinearLayout.LayoutParams(alto, -1));
        marcarIdioma();
        caja.addView(barra, new LinearLayout.LayoutParams(-1, alto));
        caja.addView(teclado, new LinearLayout.LayoutParams(-1, -2));
        return caja;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        original = null;
        sugerir();
    }

    @Override
    public void onUpdateSelection(int a, int b, int c, int d,
            int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        sugerir();
    }

    private void sugerir() {
        InputConnection ic = super.getCurrentInputConnection();
        if (ic == null || huecos[0] == null) return;
        LinkedHashSet<String> ideas = new LinkedHashSet<>();
        CharSequence antes = ic.getTextBeforeCursor(60, 0);
        String palabra = ultima(antes);
        String verde = null;
        if (!privado() && antes != null) {
            if (original != null && antes.toString().endsWith(corregida)) {
                ideas.add("↶ " + original);
            }
            if (!palabra.isEmpty()) {
                String p = plano(palabra.toLowerCase());
                ideas.add(comoEscribio(palabra, palabra.toLowerCase()));
                if (listo) {
                    String fix = corregir(palabra,
                        pregunta(antes, palabra));
                    if (!fix.equalsIgnoreCase(palabra)) {
                        ideas.add(comoEscribio(palabra, fix));
                        if (opcion("auto", true) && !sinCorregir()) {
                            verde = comoEscribio(palabra, fix);
                        }
                    }
                    // la versión con tilde queda a un toque
                    String tilde = acentos.get(p);
                    if (tilde != null) {
                        ideas.add(comoEscribio(palabra, tilde));
                    }
                }
                for (String s : memoria().getAll().keySet()) {
                    if (ideas.size() < 3 && !s.startsWith(">")
                            && plano(s).startsWith(p)) {
                        ideas.add(comoEscribio(palabra, s));
                    }
                }
                for (int i = 0; listo && i < planas.size()
                        && ideas.size() < 3; i++) {
                    if (planas.get(i).startsWith(p)) {
                        ideas.add(comoEscribio(palabra, palabras.get(i)));
                    }
                }
            } else {
                String previa = ultima(antes.toString().trim());
                String siguientes = memoria().getString(
                    ">" + previa.toLowerCase(), "");
                for (String s : (siguientes + (cargado.startsWith("es") ? " de que no" : "")).split(" ")) {
                    if (!s.isEmpty() && ideas.size() < 3) ideas.add(s);
                }
            }
        }
        Object[] lista = ideas.toArray();
        for (int i = 0; i < 3; i++) {
            huecos[i].setText(i < lista.length ? (String) lista[i] : "");
            huecos[i].setTextColor(i < lista.length && lista[i].equals(verde)
                ? 0xFF00D690 : 0xFFFFFFFF);
        }
        mostrarCopiado();
    }

    private void elegir(TextView v) {
        InputConnection ic = super.getCurrentInputConnection();
        String s = v.getText().toString();
        if (ic == null || s.isEmpty()) return;
        if (v.getTag() != null && copiado != null) {
            String pegar = copiado;
            copiado = null;
            ic.commitText(pegar, 1);
            sugerir();
            return;
        }
        if (s.startsWith("↶ ")) {
            String vieja = original;
            memoria().edit().putInt(vieja.toLowerCase(), 1)
                .putInt("=" + vieja.toLowerCase(), 1).apply();
            String fin = corregida.substring(corregida.length() - 1);
            ic.deleteSurroundingText(corregida.length(), 0);
            original = null;
            ic.commitText(vieja + fin, 1);
        } else {
            CharSequence antes = ic.getTextBeforeCursor(60, 0);
            String palabra = ultima(antes);
            if (s.equalsIgnoreCase(palabra) && !Barra.incognito(this)) {
                memoria().edit().putInt(s.toLowerCase(), 1)
                    .putInt("=" + s.toLowerCase(), 1).apply();
            }
            ic.deleteSurroundingText(palabra.length(), 0);
            ic.commitText(s + " ", 1);
        }
    }
}
