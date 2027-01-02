package com.miteclado;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// reconoce el gesto sobre las letras sin estorbar a los toques normales.
// Modo 1: flujo (deslizar de letra a letra). Modo 2: izquierda borra una
// palabra y abajo oculta el teclado
class Gestos {

    interface Accion {
        void palabra(Map<Character, float[]> teclas, float ancho,
            List<float[]> dedo);
        void borrarPalabra();
        void ocultar();
    }

    private final Accion accion;
    private final List<float[]> dedo = new ArrayList<>();
    private final Map<Character, float[]> teclas = new HashMap<>();
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float ancho, dp;
    private long inicio;
    private int modo;
    private boolean posible, activo, salio;

    Gestos(Context c, Accion accion) {
        this.accion = accion;
        dp = c.getResources().getDisplayMetrics().density;
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeWidth(6 * dp);
        trazo.setStrokeCap(Paint.Cap.ROUND);
        trazo.setStrokeJoin(Paint.Join.ROUND);
        trazo.setColor(0xAA00B57A);
    }

    // devuelve true cuando el movimiento ya es un gesto y no un toque
    boolean mirar(MotionEvent e, int modoElegido, View filas) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            activo = false;
            salio = false;
            modo = modoElegido;
            posible = false;
            if (modo == 0 || filas == null) return false;
            String tocada = leer((ViewGroup) filas, e.getRawX(), e.getRawY());
            // en flujo se empieza en una letra; en gestos, en cualquier
            // tecla menos espacio (mueve el cursor), borrar y mayúsculas
            posible = tocada != null && (modo == 1 ? letra(tocada) != 0
                : !tocada.equals("espacio") && !tocada.equals("⌫")
                    && !tocada.equals("⇧"));
            inicio = e.getEventTime();
            dedo.clear();
            dedo.add(new float[] {e.getRawX(), e.getRawY()});
            return false;
        }
        if (a == MotionEvent.ACTION_POINTER_DOWN) posible = false;
        if (a != MotionEvent.ACTION_MOVE || !posible) return false;
        float x = e.getRawX(), y = e.getRawY();
        dedo.add(new float[] {x, y});
        float dx = x - dedo.get(0)[0], dy = y - dedo.get(0)[1];
        long paso = e.getEventTime() - inicio;
        if (modo == 2) {
            activo = paso < 450
                && (dx < -55 * dp && Math.abs(dx) > 2 * Math.abs(dy)
                    || dy > 65 * dp && dy > 2 * Math.abs(dx));
        } else {
            // quieto demasiado rato: es una pulsación larga
            if (paso <= 280 && Math.hypot(dx, dy) >= ancho * 0.6f) {
                salio = true; // salió pronto de la tecla
            }
            if (paso > 280 && !salio) {
                posible = false;
                return false;
            }
            // deslizar hacia arriba poco trecho sigue poniendo la tilde
            boolean tilde = dy < 0 && Math.abs(dx) < -dy * 0.4f
                && -dy < ancho * 2.2f;
            activo = !tilde && Math.hypot(dx, dy) > ancho * 1.1f;
        }
        return activo;
    }

    boolean activo() {
        return activo;
    }

    void seguir(MotionEvent e, View capa) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE) {
            dedo.add(new float[] {e.getRawX(), e.getRawY()});
        } else if (a == MotionEvent.ACTION_UP) {
            activo = false;
            if (modo == 1) {
                accion.palabra(teclas, ancho, dedo);
            } else {
                float dx = e.getRawX() - dedo.get(0)[0];
                float dy = e.getRawY() - dedo.get(0)[1];
                if (dy > Math.abs(dx)) accion.ocultar();
                else if (dx < 0) accion.borrarPalabra();
            }
        } else if (a == MotionEvent.ACTION_CANCEL) {
            activo = false;
        }
        capa.invalidate();
    }

    // estela del dedo mientras se escribe deslizando
    void dibujar(Canvas c, View capa) {
        if (!activo || modo != 1 || dedo.size() < 2) return;
        int[] o = new int[2];
        capa.getLocationOnScreen(o);
        Path p = new Path();
        int desde = Math.max(0, dedo.size() - 40);
        p.moveTo(dedo.get(desde)[0] - o[0], dedo.get(desde)[1] - o[1]);
        for (int i = desde + 1; i < dedo.size(); i++) {
            p.lineTo(dedo.get(i)[0] - o[0], dedo.get(i)[1] - o[1]);
        }
        c.drawPath(p, trazo);
    }

    // anota dónde está cada letra y devuelve la tecla tocada
    private String leer(ViewGroup filas, float x, float y) {
        teclas.clear();
        ancho = 0;
        String tocada = null;
        int[] p = new int[2];
        for (int i = 0; i < filas.getChildCount(); i++) {
            ViewGroup linea = (ViewGroup) filas.getChildAt(i);
            for (int j = 0; j < linea.getChildCount(); j++) {
                TextView t = (TextView) linea.getChildAt(j);
                String texto = t.getText().toString();
                texto = texto.substring(texto.lastIndexOf('\n') + 1);
                t.getLocationOnScreen(p);
                if (x >= p[0] && x < p[0] + t.getWidth()
                        && y >= p[1] && y < p[1] + t.getHeight()) {
                    tocada = texto;
                }
                char letra = letra(texto);
                if (letra != 0) {
                    teclas.put(letra, new float[] {
                        p[0] + t.getWidth() / 2f, p[1] + t.getHeight() / 2f});
                    ancho = t.getWidth();
                }
            }
        }
        return tocada;
    }

    private static char letra(String s) {
        return s.length() == 1 && Character.isLetter(s.charAt(0))
            ? Character.toLowerCase(s.charAt(0)) : 0;
    }
}
