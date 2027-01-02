package com.miteclado;

import java.util.List;
import java.util.Map;

// escritura deslizando: busca la palabra cuyo recorrido por las teclas
// se parece más al que hizo el dedo. No depende de Android
final class Flujo {

    private static final int PASOS = 48;

    static String mejor(List<String> palabras, List<String> planas,
            Map<String, Integer> cuentas, Map<Character, float[]> teclas,
            float ancho, List<float[]> dedo) {
        if (dedo.size() < 2 || ancho <= 0) return null;
        float[][] trazo = repartir(dedo);
        float largo = largo(dedo);
        float[] a = dedo.get(0), b = dedo.get(dedo.size() - 1);
        String mejor = null;
        double menor = Double.MAX_VALUE;
        int total = Math.min(palabras.size(), planas.size());
        java.util.ArrayList<float[]> ruta = new java.util.ArrayList<>();
        for (int i = 0; i < total; i++) {
            String p = planas.get(i);
            if (p.length() < 2) continue;
            float[] primera = teclas.get(p.charAt(0));
            float[] ultima = teclas.get(p.charAt(p.length() - 1));
            if (primera == null || ultima == null
                    || lejos(a, primera) > ancho * 1.1f
                    || lejos(b, ultima) > ancho * 1.4f) continue;
            ruta.clear();
            float[] antes = null;
            for (int k = 0; k < p.length(); k++) {
                float[] t = teclas.get(p.charAt(k));
                if (t == null) {
                    ruta.clear();
                    break;
                }
                if (t != antes) ruta.add(t); // "ll" es una sola parada
                antes = t;
            }
            if (ruta.size() < 2) continue;
            float suyo = largo(ruta);
            if (suyo < largo * 0.65f || suyo > largo * 1.5f) continue;
            float[][] ideal = repartir(ruta);
            double d = 0;
            for (int k = 0; k < PASOS; k++) {
                d += Math.hypot(trazo[k][0] - ideal[k][0],
                    trazo[k][1] - ideal[k][1]);
            }
            d = d / PASOS / ancho;
            if (d > 1.1) continue;
            String palabra = palabras.get(i);
            // entre recorridos parecidos gana la palabra más usada
            double puntos = d - 0.045
                * Math.log(1 + cuentas.getOrDefault(palabra, 1));
            if (puntos < menor) {
                menor = puntos;
                mejor = palabra;
            }
        }
        return mejor;
    }

    private static float lejos(float[] a, float[] b) {
        return (float) Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static float largo(List<float[]> l) {
        float s = 0;
        for (int i = 1; i < l.size(); i++) s += lejos(l.get(i - 1), l.get(i));
        return s;
    }

    // el mismo número de puntos, igual de separados, para poder comparar
    private static float[][] repartir(List<float[]> l) {
        float[][] r = new float[PASOS][];
        float cada = largo(l) / (PASOS - 1), hecho = 0;
        int i = 1;
        for (int k = 0; k < PASOS; k++) {
            float meta = cada * k;
            while (i < l.size() - 1
                    && hecho + lejos(l.get(i - 1), l.get(i)) < meta) {
                hecho += lejos(l.get(i - 1), l.get(i));
                i++;
            }
            float[] a = l.get(i - 1), b = l.get(i);
            float d = lejos(a, b);
            float f = d == 0 ? 0 : Math.max(0, Math.min(1, (meta - hecho) / d));
            r[k] = new float[] {a[0] + (b[0] - a[0]) * f,
                a[1] + (b[1] - a[1]) * f};
        }
        return r;
    }
}
