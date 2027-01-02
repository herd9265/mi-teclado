package com.miteclado;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

// animación de entrada: las teclas llegan desde los bordes y arman el icono
class Entrada extends View {

    // teclas del icono, medidas sobre un cuadrado de 1019 de lado
    private static final float[][] TECLAS = {
        {148, 273, 298, 417}, {336, 273, 490, 417},
        {528, 273, 683, 417}, {721, 273, 870, 417},
        {147, 453, 300, 601}, {338, 453, 492, 601},
        {528, 453, 682, 601}, {719, 453, 872, 601},
        {258, 645, 760, 722}};
    // desde dónde llega cada una (en anchos y altos de pantalla) y su giro
    private static final float[][] ORIGEN = {
        {-.7f, -.5f, -160}, {-.2f, -.7f, 120}, {.2f, -.7f, -120},
        {.7f, -.5f, 160}, {-.8f, .1f, 140}, {-.3f, .7f, -140},
        {.3f, .7f, 140}, {.8f, .1f, -140}, {0, .8f, 25}};
    private static final float DURACION = 1900; // milisegundos

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fondo, letra;
    private float t;

    private Entrada(Activity a, int fondo, int letra) {
        super(a);
        this.fondo = fondo;
        this.letra = letra;
    }

    static void mostrar(Activity a, int fondo, int letra) {
        ViewGroup raiz = (ViewGroup) a.getWindow().getDecorView();
        Entrada e = new Entrada(a, fondo, letra);
        raiz.addView(e, new ViewGroup.LayoutParams(-1, -1));
        e.setElevation(100); // por encima de los botones de la pantalla
        ValueAnimator v = ValueAnimator.ofFloat(0, DURACION);
        v.setDuration((long) DURACION);
        v.setInterpolator(new LinearInterpolator());
        v.addUpdateListener(x -> {
            e.t = (float) x.getAnimatedValue();
            // al final todo se desvanece y queda la app
            e.setAlpha(Math.min(1, (DURACION - e.t) / 300));
            e.invalidate();
        });
        v.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator x) {
                raiz.removeView(e);
            }
        });
        e.setOnClickListener(x -> v.end()); // un toque la salta
        v.start();
    }

    private static float tramo(float t, float desde, float largo) {
        return Math.max(0, Math.min(1, (t - desde) / largo));
    }

    @Override
    protected void onDraw(Canvas c) {
        int ancho = getWidth(), alto = getHeight();
        float dp = getResources().getDisplayMetrics().density;
        c.drawColor(fondo);
        float lado = 146 * dp;
        float x = (ancho - lado) / 2, y = (alto - lado) / 2;
        // un pequeño latido cuando ya está armado
        float latido = 1 + 0.07f
            * (float) Math.sin(Math.PI * tramo(t, 1100, 300));
        c.save();
        c.scale(latido, latido, ancho / 2f, alto / 2f);
        p.setShader(new LinearGradient(x, y, x + lado, y + lado,
            new int[] {0xFF00E8F5, 0xFF55EBC4, 0xFFFFD2A6}, null,
            Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(x, y, x + lado, y + lado),
            lado * .25f, lado * .25f, p);
        p.setShader(null);
        float k = lado / 1019;
        for (int i = 0; i < TECLAS.length; i++) {
            float a = tramo(t, 80 + i * 65, 520);
            if (a == 0) continue;
            // frena pasándose un poco y vuelve a su sitio
            float u = a - 1;
            float llega = 1 + u * u * (2.4f * u + 1.4f);
            float falta = 1 - llega;
            float[] q = TECLAS[i], o = ORIGEN[i];
            RectF r = new RectF(x + q[0] * k, y + q[1] * k,
                x + q[2] * k, y + q[3] * k);
            c.save();
            c.translate(o[0] * ancho * falta, o[1] * alto * falta);
            c.rotate(o[2] * falta, r.centerX(), r.centerY());
            p.setColor(0xFFFFFFFF);
            p.setShadowLayer(8 * dp, 0, 4 * dp, 0x40005F4A);
            float radio = i == 8 ? r.height() / 2 : r.width() * .25f;
            c.drawRoundRect(r, radio, radio, p);
            p.clearShadowLayer();
            c.restore();
        }
        c.restore();
        p.setColor(letra);
        p.setAlpha((int) (255 * tramo(t, 950, 350)));
        p.setTextSize(28 * dp);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("Press key", ancho / 2f, y + lado + 56 * dp, p);
        p.setAlpha(255);
    }
}
