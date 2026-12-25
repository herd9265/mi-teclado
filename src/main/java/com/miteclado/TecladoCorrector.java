package com.miteclado;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;

public class TecladoCorrector extends TecladoService {

    private final HashMap<String, Integer> cuentas = new HashMap<>();
    private final HashMap<String, String> acentos = new HashMap<>();
    private final ArrayList<String> palabras = new ArrayList<>();
    private final ArrayList<String> planas = new ArrayList<>();
    private volatile boolean listo = false;
    private final TextView[] huecos = new TextView[3];
    private String original, corregida;

    @Override
    public void onCreate() {
        super.onCreate();
        new Thread(() -> {
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(
                        getAssets().open("es.txt"), "UTF-8"))) {
                String linea;
                while ((linea = r.readLine()) != null) {
                    String[] p = linea.split(" ");
                    if (p.length < 2) continue;
                    int n = Integer.parseInt(p[1]);
                    String plana = plano(p[0]);
                    cuentas.put(p[0], n);
                    palabras.add(p[0]);
                    planas.add(plana);
                    if (!plana.equals(p[0])) acentos.putIfAbsent(plana, p[0]);
                }
                listo = true;
            } catch (Exception e) {
                listo = false;
            }
        }).start();
    }

    private static String plano(String s) {
        return s.replace('á', 'a').replace('é', 'e').replace('í', 'i')
            .replace('ó', 'o').replace('ú', 'u').replace('ü', 'u');
    }

    private SharedPreferences memoria() {
        return getSharedPreferences("palabras", 0);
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

    private int cuenta(String p) {
        return cuentas.getOrDefault(p, 0);
    }

    private String corregir(String escrita) {
        String p = escrita.toLowerCase();
        if (!listo || p.isEmpty() || memoria().contains(p)) return p;
        String conAcento = acentos.get(plano(p));
        if (conAcento != null && !conAcento.equals(p)
                && cuenta(conAcento) > 10L * cuenta(p)) return conAcento;
        if (p.length() < 3 || cuenta(p) >= 20) return p;
        String abc = "abcdefghijklmnñopqrstuvwxyzáéíóú";
        String mejor = p;
        int max = 50;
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
                if (cuenta(idea) > max) {
                    max = cuenta(idea);
                    mejor = idea;
                }
            }
        }
        return mejor;
    }

    private void aprender(String antes, String palabra) {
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
            @Override
            public boolean sendKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_DEL
                        && e.getAction() == KeyEvent.ACTION_DOWN
                        && original != null && opcion("deshacer", true)) {
                    CharSequence antes = super.getTextBeforeCursor(60, 0);
                    if (antes != null
                            && antes.toString().endsWith(corregida)) {
                        String vieja = original;
                        original = null;
                        memoria().edit()
                            .putInt(vieja.toLowerCase(), 1).apply();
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
                String s = texto.toString();
                original = null;
                if (!s.isEmpty() && " .,;:!?\n".indexOf(s.charAt(0)) >= 0
                        && !sinCorregir()) {
                    CharSequence antes = super.getTextBeforeCursor(60, 0);
                    String palabra = ultima(antes);
                    if (!palabra.isEmpty()) {
                        String nueva = opcion("auto", true)
                            ? comoEscribio(palabra, corregir(palabra))
                            : palabra;
                        String escrita = palabra.toLowerCase();
                        if (s.equals(" ") && opcion("prediccion", false)
                                && cuenta(escrita) < 5000
                                && memoria().getInt(escrita, 0) < 3) {
                            for (TextView hueco : huecos) {
                                if (hueco == null) continue;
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
            huecos[i].setOnClickListener(v -> elegir((TextView) v));
            barra.addView(huecos[i],
                new LinearLayout.LayoutParams(0, -1, 1));
        }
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
        if (!privado() && antes != null) {
            if (original != null && antes.toString().endsWith(corregida)) {
                ideas.add("↶ " + original);
            }
            if (!palabra.isEmpty()) {
                String p = plano(palabra.toLowerCase());
                ideas.add(comoEscribio(palabra, palabra.toLowerCase()));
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
                for (String s : (siguientes + " de que no").split(" ")) {
                    if (!s.isEmpty() && ideas.size() < 3) ideas.add(s);
                }
            }
        }
        Object[] lista = ideas.toArray();
        for (int i = 0; i < 3; i++) {
            huecos[i].setText(i < lista.length ? (String) lista[i] : "");
        }
    }

    private void elegir(TextView v) {
        InputConnection ic = super.getCurrentInputConnection();
        String s = v.getText().toString();
        if (ic == null || s.isEmpty()) return;
        if (s.startsWith("↶ ")) {
            String vieja = original;
            memoria().edit().putInt(vieja.toLowerCase(), 1).apply();
            String fin = corregida.substring(corregida.length() - 1);
            ic.deleteSurroundingText(corregida.length(), 0);
            original = null;
            ic.commitText(vieja + fin, 1);
        } else {
            CharSequence antes = ic.getTextBeforeCursor(60, 0);
            String palabra = ultima(antes);
            if (s.equalsIgnoreCase(palabra)) {
                memoria().edit().putInt(s.toLowerCase(), 1).apply();
            }
            ic.deleteSurroundingText(palabra.length(), 0);
            ic.commitText(s + " ", 1);
        }
    }
}
