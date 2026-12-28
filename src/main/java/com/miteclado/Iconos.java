package com.miteclado;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

public class Iconos extends Drawable {

    private final int tipo, tamano;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float giro = 0;

    // 0 = flecha hacia abajo, 1 = flecha hacia arriba
    float giro() { return giro; }

    void girar(float valor) {
        giro = valor;
        invalidateSelf();
    }

    Iconos(int tipo, int color, int tamano) {
        this.tipo = tipo;
        this.tamano = tamano;
        p.setColor(color);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        p.setStyle(Paint.Style.STROKE);
        if (tipo == 0) {
            c.drawCircle(12, 12, 10, p);
            c.drawOval(7.5f, 2, 16.5f, 22, p);
            c.drawLine(2, 12, 22, 12, p);
        } else if (tipo == 1) {
            c.drawCircle(12, 12, 10, p);
            Path lapiz = new Path();
            lapiz.moveTo(8, 16);
            lapiz.lineTo(9, 13);
            lapiz.lineTo(14.5f, 7.5f);
            lapiz.lineTo(16.5f, 9.5f);
            lapiz.lineTo(11, 15);
            lapiz.close();
            c.drawPath(lapiz, p);
        } else if (tipo == 2) {
            Path paleta = new Path();
            paleta.moveTo(12, 2);
            paleta.cubicTo(-1, 2, -1, 22, 12, 22);
            paleta.cubicTo(17, 22, 11, 15, 16, 15);
            paleta.cubicTo(25, 16, 24, 2, 12, 2);
            c.drawPath(paleta, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(7, 11, 1.4f, p);
            c.drawCircle(11, 7, 1.4f, p);
            c.drawCircle(16, 8, 1.4f, p);
        } else if (tipo == 3 || tipo == 5) {
            float y = tipo == 5 ? -3 : 0;
            c.drawRoundRect(2, 5 + y, 22, 19 + y, 2, 2, p);
            for (int x = 6; x <= 18; x += 3) {
                c.drawPoint(x, 9 + y, p);
                c.drawPoint(x, 12 + y, p);
            }
            c.drawLine(8, 15.5f + y, 16, 15.5f + y, p);
            if (tipo == 5) {
                float lados = 19 + 3 * giro;
                float punta = 22 - 3 * giro;
                c.drawLine(9, lados, 12, punta, p);
                c.drawLine(12, punta, 15, lados, p);
            }
        } else if (tipo == 6) {
            // descargar: flecha hacia abajo sobre una bandeja
            c.drawLine(12, 3, 12, 15, p);
            c.drawLine(7, 10, 12, 15, p);
            c.drawLine(17, 10, 12, 15, p);
            c.drawLine(4, 17, 4, 21, p);
            c.drawLine(4, 21, 20, 21, p);
            c.drawLine(20, 21, 20, 17, p);
        } else {
            Path bocina = new Path();
            bocina.moveTo(3, 9);
            bocina.lineTo(7, 9);
            bocina.lineTo(12, 4);
            bocina.lineTo(12, 20);
            bocina.lineTo(7, 15);
            bocina.lineTo(3, 15);
            bocina.close();
            c.drawPath(bocina, p);
            c.drawArc(10, 8, 18, 16, -55, 110, false, p);
            c.drawArc(8, 4, 22, 20, -50, 100, false, p);
        }
        c.restore();
    }

    @Override public int getIntrinsicWidth() { return tamano; }
    @Override public int getIntrinsicHeight() { return tamano; }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
