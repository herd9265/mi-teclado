package com.miteclado;

import android.content.SharedPreferences;
import android.text.InputType;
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
            public boolean commitText(CharSequence texto, int pos) {
                String s = texto.toString();
                original = null;
                if (!s.isEmpty() && " .,;:!?\n".indexOf(s.charAt(0)) >= 0
                        && !sinCorregir()) {
                    CharSequence antes = super.g
