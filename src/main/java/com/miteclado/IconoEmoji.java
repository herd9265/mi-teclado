package com.miteclado;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

// iconos de las categorías: en contorno, y rellenos en verde al elegirlos
class IconoEmoji extends Drawable {

    private static final int FONDO = 0xFF1B1D22;
    private final int tipo, lado;
    private boolean elegido;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas c;

    // 0 reloj, 1 cara, 2 huella, 3 nevera, 4 carro, 5 trofeo,
    // 6 bombillo, 7 símbolos, 8 bandera
    IconoEmoji(int tipo, int lado) {
        this.tipo = tipo;
        this.lado = lado;
        setBounds(0, 0, lado, lado);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    void elegir(boolean si) {
        elegido = si;
        invalidateSelf();
    }

    private void forma(Path f) {
        p.setStyle(elegido ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        p.setColor(elegido ? 0xFF00B57A : 0xFFB8BAC0);
        c.drawPath(f, p);
    }

    // detalle por dentro: se ve oscuro cuando la figura está rellena
    private void detalle(float... l) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(elegido ? FONDO : 0xFFB8BAC0);
        for (int i = 0; i + 3 < l.length; i += 4) {
            c.drawLine(l[i], l[i + 1], l[i + 2], l[i + 3], p);
        }
    }

    private void linea(float... l) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(elegido ? 0xFF00B57A : 0xFFB8BAC0);
        for (int i = 0; i + 3 < l.length; i += 4) {
            c.drawLine(l[i], l[i + 1], l[i + 2], l[i + 3], p);
        }
    }

    private static Path circulo(float x, float y, float r) {
        Path f = new Path();
        f.addCircle(x, y, r, Path.Direction.CW);
        return f;
    }

    private static Path caja(float a, float b, float d, float e, float r) {
        Path f = new Path();
        f.addRoundRect(new RectF(a, b, d, e), r, r, Path.Direction.CW);
        return f;
    }

    private static Path ovalo(float x, float y) {
        Path f = new Path();
        f.addOval(new RectF(x - 3.18f, y - 4.78f, x + 3.18f, y + 4.78f),
            Path.Direction.CW);
        return f;
    }

    @Override
    public void draw(Canvas lienzo) {
        c = lienzo;
        c.save();
        c.translate(getBounds().left, getBounds().top);
        float e = getBounds().width() / 24f;
        c.scale(e, e);
        p.setStrokeWidth(1.6f);
        Path f = new Path();
        switch (tipo) {
            case 0:
                forma(circulo(12, 12, 9));
                detalle(12, 7, 12, 12, 12, 12, 15, 14);
                break;
            case 1:
                forma(circulo(12, 12, 9));
                detalle(9, 9.5f, 9, 10, 15, 9.5f, 15, 10,
                    8.5f, 14.5f, 10.5f, 16, 10.5f, 16, 13.5f, 16,
                    13.5f, 16, 15.5f, 14.5f);
                break;
            case 2: // tu huella (dibujo de 44,57 de ancho)
                c.scale(24 / 48f, 24 / 48f);
                c.translate(1.7f, 1.7f);
                p.setStrokeWidth(3.2f);
                forma(ovalo(4.78f, 22.29f));
                forma(ovalo(15.12f, 9.55f));
                forma(ovalo(29.45f, 9.55f));
                forma(ovalo(39.79f, 22.29f));
                f.moveTo(33.43f, 32.85f);
                f.cubicTo(33.43f, 37.64f, 27.41f, 39.79f, 22.28f, 39.79f);
                f.cubicTo(17.16f, 39.79f, 11.14f, 37.64f, 11.14f, 32.85f);
                f.cubicTo(11.14f, 28.06f, 14.86f, 20.69f, 22.28f, 20.69f);
                f.cubicTo(29.71f, 20.69f, 33.43f, 28.06f, 33.43f, 32.85f);
                f.close();
                forma(f);
                break;
            case 3: // tu nevera
                forma(caja(5, 3, 19, 21, 2));
                detalle(5, 10, 19, 10, 9, 13, 9, 16, 9, 6, 9, 7);
                break;
            case 4:
                f.moveTo(4, 17);
                f.lineTo(4, 11);
                f.lineTo(6.5f, 5);
                f.lineTo(17.5f, 5);
                f.lineTo(20, 11);
                f.lineTo(20, 17);
                f.close();
                forma(f);
                detalle(4, 11, 20, 11, 7, 14, 8, 14, 16, 14, 17, 14);
                linea(6.5f, 18, 6.5f, 20, 17.5f, 18, 17.5f, 20);
                break;
            case 5:
                f.moveTo(7, 4);
                f.lineTo(17, 4);
                f.lineTo(17, 9);
                f.cubicTo(17, 16, 7, 16, 7, 9);
                f.close();
                forma(f);
                linea(7, 6, 4, 6, 4, 6, 4, 8, 4, 8, 7, 11,
                    17, 6, 20, 6, 20, 6, 20, 8, 20, 8, 17, 11,
                    12, 14, 12, 19, 8, 20, 16, 20);
                break;
            case 6:
                f.moveTo(9, 16);
                f.cubicTo(3, 11, 6, 3, 12, 3);
                f.cubicTo(18, 3, 21, 11, 15, 16);
                f.close();
                forma(f);
                linea(9.5f, 19, 14.5f, 19, 10.5f, 21.5f, 13.5f, 21.5f);
                break;
            case 7:
                linea(4, 7, 10, 7, 7, 4, 7, 10, 14, 7, 20, 7,
                    4, 15, 10, 20, 10, 15, 4, 20);
                f.moveTo(17, 21);
                f.cubicTo(10, 16, 15, 11, 17, 15);
                f.cubicTo(19, 11, 24, 16, 17, 21);
                forma(f);
                break;
            default:
                f.moveTo(5, 4);
                f.cubicTo(10, 2, 14, 7, 19, 5);
                f.lineTo(19, 14);
                f.cubicTo(14, 16, 10, 11, 5, 13);
                f.close();
                forma(f);
                linea(5, 4, 5, 21);
        }
        c.restore();
    }

    @Override public int getIntrinsicWidth() { return lado; }
    @Override public int getIntrinsicHeight() { return lado; }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
