package com.miteclado;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

// marco con tiradores para cambiar el tamaño del teclado con el dedo
public class Ajustador extends View {

    // alto máximo (teclado más espacio de abajo), en dp
    static final int MAXIMO = 420;

    private static final String[] CLAVES =
        {"altoLibre", "margenIzq", "margenDer", "margenAbajo"};

    private final TecladoService teclado;
    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF marco = new RectF();
    private final RectF restablecer = new RectF();
    private final RectF aceptar = new RectF();
    private int zona;
    private float x0, y0;
    private int[] inicio;
    private int[] ultimo = new int[4];

    Ajustador(TecladoService teclado) {
        super(teclado);
        this.teclado = teclado;
        dp = getResources().getDisplayMetrics().density;
    }

    static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    // alto (0 = normal), margen izquierdo, derecho y de abajo, en dp
    static int[] medidas(Context c) {
        SharedPreferences d = datos(c);
        String s = d.contains("altoLibreTema") ? "Tema" : "";
        int[] m = new int[4];
        for (int i = 0; i < 4; i++) m[i] = d.getInt(CLAVES[i] + s, 0);
        return m;
    }

    static void borrar(SharedPreferences.Editor e, String sufijo) {
        for (String k : CLAVES) e.remove(k + sufijo);
    }

    private String sufijo() {
        return "tema".equals(datos(getContext()).getString("ajustando", ""))
            ? "Tema" : "";
    }

    @Override
    protected void onMeasure(int ancho, int alto) {
        // no agranda el teclado: toma el alto que ya tiene
        setMeasuredDimension(MeasureSpec.getSize(ancho),
            MeasureSpec.getMode(alto) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(alto) : 0);
    }

    private void ubicar() {
        View area = teclado.areaTeclas();
        int[] a = new int[2];
        int[] yo = new int[2];
        area.getLocationInWindow(a);
        getLocationInWindow(yo);
        float x = a[0] - yo[0];
        float y = a[1] - yo[1];
        marco.set(x, y, x + area.getWidth(), y + area.getHeight());
        float by = marco.bottom - 62 * dp;
        float medio = marco.centerX();
        restablecer.set(medio - 138 * dp, by, medio - 14 * dp,
            by + 40 * dp);
        aceptar.set(medio + 14 * dp, by, medio + 138 * dp, by + 40 * dp);
    }

    private void pastilla(Canvas c, float x, float y, boolean acostada) {
        float largo = 22 * dp;
        float grueso = 9 * dp;
        float w = acostada ? largo : grueso;
        float h = acostada ? grueso : largo;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF00B57A);
        c.drawRoundRect(x - w, y - h, x + w, y + h, 8 * dp, 8 * dp, p);
    }

    private void boton(Canvas c, RectF r, String texto) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(r, 20 * dp, 20 * dp, p);
        p.setColor(0xFF111111);
        p.setTextSize(15 * dp);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(texto, r.centerX(), r.centerY() + 5 * dp, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        ubicar();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x88000000);
        c.drawRect(marco, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * dp);
        p.setColor(0xFF00B57A);
        c.drawRect(marco, p);
        pastilla(c, marco.centerX(), marco.top, true);
        pastilla(c, marco.centerX(), marco.bottom - 5 * dp, true);
        pastilla(c, marco.left + 5 * dp, marco.centerY(), false);
        pastilla(c, marco.right - 5 * dp, marco.centerY(), false);
        float cx = marco.centerX();
        float cy = marco.centerY() - 20 * dp;
        c.drawCircle(cx, cy, 22 * dp, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * dp);
        p.setColor(0xFFFFFFFF);
        c.drawLine(cx - 11 * dp, cy, cx + 11 * dp, cy, p);
        c.drawLine(cx, cy - 11 * dp, cx, cy + 11 * dp, p);
        boton(c, restablecer, "Restablecer");
        boton(c, aceptar, "Aceptar");
    }

    private static int limite(float v, int min, int max) {
        return Math.round(Math.max(min, Math.min(max, v)));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        int accion = e.getAction();
        if (accion == MotionEvent.ACTION_DOWN) {
            ubicar();
            float cerca = 36 * dp;
            if (restablecer.contains(x, y)) zona = 6;
            else if (aceptar.contains(x, y)) zona = 7;
            else if (Math.abs(y - marco.top) < cerca) zona = 1;
            else if (Math.abs(y - marco.bottom) < 20 * dp) zona = 2;
            else if (x - marco.left < cerca) zona = 3;
            else if (marco.right - x < cerca) zona = 4;
            else zona = 5;
            x0 = e.getRawX();
            y0 = e.getRawY();
            inicio = medidas(getContext());
            if (inicio[0] == 0) {
                inicio[0] = Math.round(marco.height() / dp);
            }
            ultimo = inicio.clone();
            return true;
        }
        if (zona >= 6) {
            if (accion == MotionEvent.ACTION_UP) {
                SharedPreferences.Editor ed = datos(getContext()).edit();
                if (zona == 6 && restablecer.contains(x, y)) {
                    borrar(ed, sufijo());
                    ed.apply();
                } else if (zona == 7 && aceptar.contains(x, y)) {
                    ed.remove("ajustando").apply();
                }
            }
            return true;
        }
        float dx = (e.getRawX() - x0) / dp;
        float arriba = (y0 - e.getRawY()) / dp;
        int alto = inicio[0];
        int izq = inicio[1];
        int der = inicio[2];
        int abajo = inicio[3];
        if (zona == 1) {
            alto = limite(inicio[0] + arriba, 180, MAXIMO - inicio[3]);
        } else if (zona == 2) {
            abajo = limite(inicio[3] + arriba, 0, Math.min(
                Math.min(120, MAXIMO - 180),
                inicio[3] + inicio[0] - 180));
            alto = inicio[0] - (abajo - inicio[3]);
        } else if (zona == 3) {
            izq = limite(inicio[1] + dx, 0, 110);
        } else if (zona == 4) {
            der = limite(inicio[2] - dx, 0, 110);
        } else {
            int mover = limite(dx, -inicio[1], inicio[2]);
            izq = inicio[1] + mover;
            der = inicio[2] - mover;
            abajo = limite(inicio[3] + arriba, 0,
                Math.max(0, Math.min(120, MAXIMO - alto)));
        }
        // solo se rehace el diseño si de verdad cambió algo
        if (alto != ultimo[0] || izq != ultimo[1] || der != ultimo[2]
                || abajo != ultimo[3]) {
            ultimo = new int[] {alto, izq, der, abajo};
            teclado.medir(alto, izq, der, abajo);
            invalidate();
        }
        // solo se guarda al soltar: así el arrastre va fluido
        if (accion == MotionEvent.ACTION_UP) {
            String s = sufijo();
            datos(getContext()).edit()
                .putInt("altoLibre" + s, alto)
                .putInt("margenIzq" + s, izq)
                .putInt("margenDer" + s, der)
                .putInt("margenAbajo" + s, abajo)
                .apply();
        }
        return true;
    }
}
