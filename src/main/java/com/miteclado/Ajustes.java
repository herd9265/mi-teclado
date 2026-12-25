package com.miteclado;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class Ajustes extends Activity {

    private static final int VERDE = 0xFF00B57A;
    private int pagina = 0;
    private int letra, fondo, barra, gris;
    private LinearLayout lista;

    @Override
    protected void onCreate(Bundle estado) {
        boolean oscuro = (getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
        setTheme(oscuro
            ? android.R.style.Theme_DeviceDefault_NoActionBar
            : android.R.style.Theme_DeviceDefault_Light_NoActionBar);
        super.onCreate(estado);
        letra = oscuro ? 0xFFFFFFFF : 0xFF1B1B1B;
        fondo = oscuro ? 0xFF000000 : 0xFFFFFFFF;
        barra = oscuro ? 0xFF333333 : 0xFFEEEEEE;
        gris = oscuro ? 0xFFBBBBBB : 0xFF666666;
        if (estado != null) pagina = estado.getInt("pagina");
        mostrar(pagina);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putInt("pagina", pagina);
    }

    @Override
    public void onBackPressed() {
        if (pagina != 0) mostrar(0);
        else super.onBackPressed();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView texto(String s, int tamano, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamano);
        t.setTextColor(color);
        t.setPadding(dp(20), dp(14), dp(20), dp(14));
        return t;
    }

    private void mostrar(int n) {
        pagina = n;
        String[] titulos = {"Press key", "Idioma", "Escritura", "Temas",
            "Disposición y teclado", "Sonido y vibración"};

        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(fondo);
        raiz.setFitsSystemWindows(true);
        LinearLayout columna = new LinearLayout(this);
        columna.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(columna);

        TextView titulo = texto((n == 0 ? "" : "←  ") + titulos[n],
            22, letra);
        titulo.setBackgroundColor(barra);
        if (n != 0) titulo.setOnClickListener(v -> mostrar(0));
        columna.addView(titulo, new LinearLayout.LayoutParams(-1, -2));

        ScrollView rollo = new ScrollView(this);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        rollo.addView(lista);
        columna.addView(rollo, new LinearLayout.LayoutParams(-1, 0, 1));

        EditText prueba = new EditText(this);
        prueba.setHint("Escribe aquí para probar");
        prueba.setTextColor(letra);
        prueba.setHintTextColor(gris);
        prueba.setVisibility(View.GONE);
        columna.addView(prueba, new LinearLayout.LayoutParams(-1, -2));

        llenar(n);

        TextView boton = texto("⌨", 26, 0xFFFFFFFF);
        boton.setGravity(Gravity.CENTER);
        boton.setPadding(0, 0, 0, 0);
        GradientDrawable circulo = new GradientDrawable();
        circulo.setShape(GradientDrawable.OVAL);
        circulo.setColor(VERDE);
        boton.setBackground(circulo);
        boton.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
            if (prueba.getVisibility() == View.GONE) {
                prueba.setVisibility(View.VISIBLE);
                prueba.requestFocus();
                prueba.post(() -> imm.showSoftInput(prueba, 0));
            } else {
                imm.hideSoftInputFromWindow(prueba.getWindowToken(), 0);
                prueba.setVisibility(View.GONE);
            }
        });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
            dp(60), dp(60), Gravity.BOTTOM | Gravity.END);
        p.setMargins(0, 0, dp(20), dp(70));
        raiz.addView(boton, p);
        setContentView(raiz);
    }

    private void fila(String emoji, String icono, String nombre,
            View.OnClickListener accion) {
        TextView t = texto(nombre, 19, letra);
        t.setGravity(Gravity.CENTER_VERTICAL);
        int id = getResources().getIdentifier(
            icono, "drawable", getPackageName());
        if (id == 0) {
            t.setText(emoji + "   " + nombre);
        } else {
            Drawable d = getDrawable(id).mutate();
            d.setTint(letra);
            d.setBounds(0, 0, dp(28), dp(28));
            t.setCompoundDrawables(d, null, null, null);
            t.setCompoundDrawablePadding(dp(16));
        }
        t.setOnClickListener(accion);
        lista.addView(t);
    }

    private void opcion(String s, View.OnClickListener accion) {
        TextView t = texto(s, 18, letra);
        t.setOnClickListener(accion);
        lista.addView(t);
    }

    private void llenar(int n) {
        LinearLayout temporal = new LinearLayout(this);
        Diseno.botones(this, temporal);

        if (n == 0) {
            opcion("✅  Activar el teclado", v -> startActivity(
                new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
            opcion("🔁  Seleccionar Press key", v ->
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showInputMethodPicker());
            fila("🌐", "ic_idioma", "Idioma", v -> mostrar(1));
            fila("✏️", "ic_escritura", "Escritura", v -> mostrar(2));
            fila("🎨", "ic_tema", "Tema", v -> mostrar(3));
            fila("⌨️", "ic_teclado", "Posición del teclado",
                v -> mostrar(4));
            fila("🔊", "ic_sonido", "Sonido y vibración",
                v -> mostrar(5));
        } else if (n == 1) {
            opcion("◉  Español\n      Diseño: Press key", null);
        } else if (n == 2) {
            lista.addView(texto("Ya activos: autocorrección, mayúsculas "
                + "automáticas, espaciado automático y control del cursor."
                + "\n\nLos interruptores llegan en la etapa 2.", 16, gris));
        } else if (n == 3) {
            opcion("🖼  Agregar imagen o GIF de fondo", v -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                startActivityForResult(i, 1);
            });
            pasar(temporal, 0, 1, 2);
        } else if (n == 4) {
            pasar(temporal, 3, 4, 5);
        } else {
            lista.addView(texto("El teclado vibra al tocar según los "
                + "ajustes del celular.\n\nEl volumen y los controles "
                + "llegan en la etapa 4.", 16, gris));
        }
    }

    private void pasar(LinearLayout temporal, int... cuales) {
        Button[] botones = new Button[temporal.getChildCount()];
        for (int i = 0; i < botones.length; i++) {
            botones[i] = (Button) temporal.getChildAt(i);
        }
        temporal.removeAllViews();
        for (int i : cuales) {
            Button b = botones[i];
            b.setAllCaps(false);
            b.setTextSize(18);
            b.setTextColor(letra);
            b.setBackgroundColor(fondo);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setPadding(dp(20), dp(14), dp(20), dp(14));
            lista.addView(b);
        }
    }

    @Override
    protected void onActivityResult(int codigo, int resultado, Intent datos) {
        if (codigo != 1 || resultado != RESULT_OK || datos == null) return;
        try (InputStream in = getContentResolver()
                 .openInputStream(datos.getData());
             OutputStream out = new FileOutputStream(
                 new File(getFilesDir(), "fondo"))) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            Toast.makeText(this, "Fondo guardado",
                Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo cargar",
                Toast.LENGTH_SHORT).show();
        }
    }
}
