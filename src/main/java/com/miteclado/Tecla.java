package com.miteclado;

import android.content.Context;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.TypedValue;
import android.widget.TextView;

// tecla que achica su texto hasta que quepa entero, sea cual sea la
// tipografía, el tamaño del teclado o el modo elegido
class Tecla extends TextView {

    float deseado; // tamaño que pidió el usuario, en píxeles
    int lineas = 1;

    Tecla(Context c) {
        super(c);
    }

    @Override
    protected void onMeasure(int anchoSpec, int altoSpec) {
        ajustar(MeasureSpec.getSize(anchoSpec),
            MeasureSpec.getSize(altoSpec));
        super.onMeasure(anchoSpec, altoSpec);
    }

    private void ajustar(int ancho, int alto) {
        int w = ancho - getPaddingLeft() - getPaddingRight();
        // margen de holgura para letras con rabitos o trazos altos
        int h = (int) ((alto - getPaddingTop() - getPaddingBottom()) * 0.9f);
        CharSequence texto = getText();
        if (w <= 0 || h <= 0 || deseado <= 0 || texto.length() == 0) return;
        TextPaint p = new TextPaint(getPaint());
        float s = deseado;
        while (s > 6) {
            p.setTextSize(s);
            StaticLayout l = new StaticLayout(texto, p, w,
                Layout.Alignment.ALIGN_CENTER, 1f, 0f, false);
            if (l.getHeight() <= h && l.getLineCount() <= lineas) break;
            s -= Math.max(1f, s * 0.05f);
        }
        if (Math.abs(getTextSize() - s) > 0.5f) {
            setTextSize(TypedValue.COMPLEX_UNIT_PX, s);
        }
    }
}
