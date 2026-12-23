package com.miteclado;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class Ajustes extends Activity {

    private LinearLayout pantalla;

    @Override
    protected void onCreate(Bundle estado) {
        setTheme(android.R.style.Theme_DeviceDefault_NoActionBar);
        super.onCreate(estado);

        pantalla = new LinearLayout(this);
        pantalla.setOrientation(LinearLayout.VERTICAL);
        pantalla.setFitsSystemWindows(true);

        boton("1. Activar el teclado", v -> startActivity(
            new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));

        boton("2. Seleccionar Mi Teclado", v ->
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .showInputMethodPicker());

        boton("3. Elegir fondo (imagen o GIF)", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, 1);
        });

        EditText prueba = new EditText(this);
        prueba.setHint("Escribe aquí para probar");
        pantalla.addView(prueba);

        Diseno.botones(this, pantalla);

        setContentView(pantalla);
    }

    private void boton(String texto, View.OnClickListener accion) {
        Button b = new Button(this);
        b.setText(texto);
        b.setOnClickListener(accion);
        pantalla.addView(b);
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
