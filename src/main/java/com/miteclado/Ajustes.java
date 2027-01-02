package com.miteclado;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.widget.SeekBar;
import android.widget.Switch;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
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
        fondo = oscuro ? 0xFF141414 : 0xFFFFFFFF;
        getWindow().getDecorView().setBackgroundColor(fondo);
        barra = oscuro ? 0xFF222222 : 0xFFEEEEEE;
        gris = oscuro ? 0xFFBBBBBB : 0xFF666666;
        if (estado != null) pagina = estado.getInt("pagina");
        else {
            Temas.nuevo = false;
            // abierta desde el menú ⋯ del teclado
            pagina = getIntent().getIntExtra("pagina", 0);
            Temas.reiniciar(this);
        }
        Temas.recuperar(this);
        Temas.edicionLibre = () -> ajustar("tema");
        if (pagina == 6) pagina = Temas.nuevo ? 3 : 4;
        Ajustador.datos(this)
            .registerOnSharedPreferenceChangeListener(alAceptar);
        mostrar(pagina);
        // solo al abrir la app desde su icono, no al volver ni desde el menú
        if (estado == null
                && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && !getIntent().hasExtra("pagina")) {
            Entrada.mostrar(this, fondo, letra);
        }
    }

    private boolean pidioActivar, pidioElegir, enAjustes;

    @Override
    public void onWindowFocusChanged(boolean enfocada) {
        super.onWindowFocusChanged(enfocada);
        if (!enfocada) return;
        enAjustes = false;
        InputMethodManager imm =
            (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        boolean activado = false;
        for (android.view.inputmethod.InputMethodInfo m
                : imm.getEnabledInputMethodList()) {
            if (m.getPackageName().equals(getPackageName())) activado = true;
        }
        if (!activado) {
            if (pidioActivar) return;
            pidioActivar = true;
            enAjustes = true;
            Toast.makeText(this, "Activa Press key",
                Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            esperarActivacion(600);
            return;
        }
        String elegido = Settings.Secure.getString(getContentResolver(),
            Settings.Secure.DEFAULT_INPUT_METHOD);
        if (!pidioElegir && (elegido == null
                || !elegido.startsWith(getPackageName() + "/"))) {
            pidioElegir = true;
            getWindow().getDecorView()
                .postDelayed(imm::showInputMethodPicker, 300);
        }
    }

    // vuelve sola a la app en cuanto se activa el teclado en ajustes
    private void esperarActivacion(int intentos) {
        if (intentos <= 0 || isFinishing()) return;
        getWindow().getDecorView().postDelayed(() -> {
            InputMethodManager imm =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo m
                    : imm.getEnabledInputMethodList()) {
                if (m.getPackageName().equals(getPackageName())) {
                    if (enAjustes) {
                        startActivity(new Intent(this, Ajustes.class)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                    }
                    return;
                }
            }
            esperarActivacion(intentos - 1);
        }, 300);
    }

    @Override
    protected void onStop() {
        super.onStop();
        Ajustador.datos(this).edit().remove("ajustando").apply();
        if (pagina == 6) pagina = Temas.nuevo ? 3 : 4;
        // salir sin guardar descarta lo que se estaba editando
        if (Temas.nuevo && !eligiendoImagen && !isChangingConfigurations()) {
            Temas.nuevo = false;
            Temas.cancelar(this);
        }
        if (!enAjustes) {
            pidioActivar = false;
            pidioElegir = false;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putInt("pagina", pagina);
    }

    @Override
    public void onBackPressed() {
        if (pagina == 6) {
            terminarAjuste();
        } else if (pagina == 1 && Idiomas.anadiendo) {
            Idiomas.anadiendo = false;
            mostrar(1);
        } else if (pagina == 3 && Temas.nuevo) {
            preguntarSalida();
        } else if (pagina != 0) mostrar(0);
        else super.onBackPressed();
    }

    private float inicioX, inicioY;
    private boolean deslizando;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        int accion = e.getActionMasked();
        if (accion == android.view.MotionEvent.ACTION_DOWN) {
            inicioX = e.getRawX();
            inicioY = e.getRawY();
            deslizando = false;
        } else if (deslizando) {
            return true;
        } else if (accion == android.view.MotionEvent.ACTION_MOVE
                && pagina == 3 && !Temas.nuevo) {
            float dx = e.getRawX() - inicioX;
            float dy = e.getRawY() - inicioY;
            if (Math.abs(dx) > dp(50) && Math.abs(dx) > 2 * Math.abs(dy)) {
                deslizando = true;
                // suelta lo que se estaba tocando para que no se active
                e.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(e);
                Temas.deslizar(dx > 0 ? 1 : -1);
                return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (pagina == 3 && !eligiendoImagen) {
            Temas.reiniciar(this);
            mostrar(3);
        }
    }

    // cierra el teclado de prueba para que no se vea cambiar el diseño
    private void cerrarTeclado() {
        View foco = getCurrentFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(
                getWindow().getDecorView().getWindowToken(), 0);
        if (foco instanceof EditText) foco.setVisibility(View.GONE);
    }

    private boolean eligiendoImagen;

    // onResume llega siempre después de volver de la galería
    @Override
    protected void onResume() {
        super.onResume();
        eligiendoImagen = false;
    }

    // al tocar Aceptar en el teclado se vuelve a la pantalla anterior
    private final SharedPreferences.OnSharedPreferenceChangeListener
        alAceptar = (d, clave) -> {
            if ("ajustando".equals(clave) && !d.contains(clave)
                    && pagina == 6) {
                terminarAjuste();
            }
        };

    private int volverA = 4;

    private void ajustar(String modo) {
        volverA = "tema".equals(modo) ? 3 : 4;
        Ajustador.datos(this).edit().putString("ajustando", modo).apply();
        mostrar(6);
    }

    private void terminarAjuste() {
        pagina = volverA;
        Ajustador.datos(this).edit().remove("ajustando").apply();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(
                getWindow().getDecorView().getWindowToken(), 0);
        mostrar(volverA);
    }

    private void elegirTamano() {
        String[] nombres = {"Edición libre", "Pequeño", "Normal", "Grande",
            "Muy grande"};
        new AlertDialog.Builder(this)
            .setTitle("Tamaño del teclado")
            .setItems(nombres, (d, i) -> {
                if (i == 0) {
                    // ajuste general: manda sobre el tamaño del tema
                    SharedPreferences.Editor e =
                        Ajustador.datos(this).edit();
                    Ajustador.borrar(e, "Tema");
                    e.apply();
                    ajustar("general");
                } else {
                    SharedPreferences.Editor e = Ajustador.datos(this)
                        .edit().putInt("alto", i - 1);
                    Ajustador.borrar(e, "");
                    Ajustador.borrar(e, "Tema");
                    e.apply();
                }
            })
            .show();
    }

    private void preguntarSalida() {
        cerrarTeclado();
        new AlertDialog.Builder(this)
            .setTitle("¿Guardar el tema?")
            .setMessage("Si lo descartas, vuelve el diseño que tenías.")
            .setPositiveButton("Guardar", (d, w) -> {
                Temas.guardar(this);
                Temas.nuevo = false;
                mostrar(3);
            })
            .setNegativeButton("Descartar", (d, w) ->
                // espera a que el teclado termine de bajar
                getWindow().getDecorView().postDelayed(() -> {
                    Temas.nuevo = false;
                    Temas.cancelar(this);
                    mostrar(3);
                }, 350))
            .setNeutralButton("Seguir editando", (d, w) -> mostrar(3))
            .setOnCancelListener(d -> mostrar(3))
            .show();
    }

    private String vista = "";
    private TextView flotante;
    private boolean tecladoAbierto;
    private Iconos icono;
    private android.animation.ValueAnimator giro;
    private int nivelAnterior = 0;

    private void transicion(View contenido, int n) {
        boolean dentro = (n == 1 && Idiomas.anadiendo)
            || (n == 3 && Temas.nuevo);
        int nivel = n == 0 ? 0 : dentro ? 2 : 1;
        String clave = n + " " + dentro + " " + (n == 3 ? Temas.pestana : 0);
        if (clave.equals(vista)) return;
        int lado = vista.isEmpty() ? 0
            : Integer.compare(nivel, nivelAnterior);
        vista = clave;
        nivelAnterior = nivel;
        contenido.setAlpha(0f);
        contenido.setTranslationX(lado * dp(48));
        contenido.animate().alpha(1f).translationX(0f).setDuration(240)
            .setInterpolator(
                new android.view.animation.DecelerateInterpolator());
    }

    // hace que todo lo que se puede tocar se encoja suavemente
    private void animar(View v) {
        if (v.hasOnClickListeners() && !"animado".equals(v.getTag())
                && !(v instanceof android.widget.CompoundButton)
                && !(v instanceof EditText)) {
            v.setTag("animado");
            float escala = v instanceof android.widget.ImageView
                || v.getLayoutParams() instanceof FrameLayout.LayoutParams
                ? 0.85f : 0.95f;
            android.animation.StateListAnimator estados =
                new android.animation.StateListAnimator();
            estados.addState(new int[] {android.R.attr.state_pressed},
                encoger(v, escala, 90));
            estados.addState(new int[0], encoger(v, 1f, 180));
            v.setStateListAnimator(estados);
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                animar(g.getChildAt(i));
            }
        }
    }

    private android.animation.ObjectAnimator encoger(
            View v, float escala, int tiempo) {
        return android.animation.ObjectAnimator.ofPropertyValuesHolder(v,
            android.animation.PropertyValuesHolder.ofFloat(
                View.SCALE_X, escala),
            android.animation.PropertyValuesHolder.ofFloat(
                View.SCALE_Y, escala)).setDuration(tiempo);
    }

    private void revisarTeclado(View raiz) {
        android.view.WindowInsets in = raiz.getRootWindowInsets();
        if (in == null) return;
        boolean abierto = android.os.Build.VERSION.SDK_INT >= 30
            ? in.isVisible(android.view.WindowInsets.Type.ime())
            : in.getSystemWindowInsetBottom() > dp(150);
        if (abierto != tecladoAbierto) {
            tecladoAbierto = abierto;
            ponerIcono();
        }
    }

    private void ponerIcono() {
        if (flotante == null || icono == null) return;
        if (giro != null) giro.cancel();
        Iconos actual = icono;
        giro = android.animation.ValueAnimator.ofFloat(
            actual.giro(), tecladoAbierto ? 1f : 0f);
        giro.setDuration(300);
        giro.setInterpolator(
            new android.view.animation.AccelerateDecelerateInterpolator());
        giro.addUpdateListener(a ->
            actual.girar((float) a.getAnimatedValue()));
        giro.start();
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
            "Disposición y teclado", "Sonido y vibración",
            "Selecciona tu tamaño"};

        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(fondo);
        LinearLayout columna = new LinearLayout(this);
        columna.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(columna);
        flotante = null;

        boolean anadir = n == 1 && Idiomas.anadiendo;
        TextView titulo = texto((anadir ? "Añadir idiomas"
                : n == 3 && Temas.nuevo
                    ? Temas.editando != null ? "Editar tema" : "Tema nuevo"
                    : titulos[n]),
            25, letra);
        titulo.setPadding(dp(8), 0, dp(8), 0);
        titulo.setSingleLine(true);
        LinearLayout cabecera = new LinearLayout(this);
        cabecera.setGravity(Gravity.CENTER_VERTICAL);
        cabecera.setBackgroundColor(barra);
        cabecera.setPadding(dp(10), 0, dp(20), 0);
        android.widget.ImageView flecha = new android.widget.ImageView(this);
        flecha.setImageDrawable(
            Temas.dibujo(this, R.drawable.ic_atras, letra, 30));
        flecha.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        flecha.setOnClickListener(v ->
            v.postDelayed(this::onBackPressed, 120));
        cabecera.addView(flecha, dp(50), dp(50));
        cabecera.addView(titulo);
        columna.addView(cabecera, new LinearLayout.LayoutParams(-1, dp(80)));
        raiz.setOnApplyWindowInsetsListener((v, in) -> {
            int arriba = in.getSystemWindowInsetTop();
            cabecera.setPadding(dp(10), arriba, dp(20), 0);
            cabecera.getLayoutParams().height = dp(80) + arriba;
            cabecera.requestLayout();
            raiz.setPadding(0, 0, 0, in.getSystemWindowInsetBottom());
            return in;
        });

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

        TextView boton = texto(n == 1 ? "＋" : "", 30, 0xFFFFFFFF);
        if (n != 1 && !(n == 3 && Temas.nuevo)) {
            flotante = boton;
            tecladoAbierto = false;
        }
        if (n != 1) {
            icono = new Iconos(5, 0xFFFFFFFF, dp(32));
            boton.setForeground(icono);
            boton.setForegroundGravity(Gravity.CENTER);
        }
        boton.setGravity(Gravity.CENTER);
        boton.setPadding(0, 0, 0, 0);
        GradientDrawable circulo = new GradientDrawable();
        circulo.setShape(GradientDrawable.OVAL);
        circulo.setColor(VERDE);
        boton.setBackground(circulo);
        boton.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
            if (!tecladoAbierto) {
                prueba.setVisibility(View.VISIBLE);
                prueba.requestFocus();
                prueba.post(() -> imm.showSoftInput(prueba, 0));
            } else {
                imm.hideSoftInputFromWindow(prueba.getWindowToken(), 0);
                prueba.setVisibility(View.GONE);
            }
            // revisa de nuevo cuando el teclado termina de moverse
            v.postDelayed(() -> revisarTeclado(v), 350);
            v.postDelayed(() -> revisarTeclado(v), 700);
        });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
            dp(60), dp(60), Gravity.BOTTOM | Gravity.END);
        p.setMargins(0, 0, dp(20), dp(70));
        if (n == 1) {
            boton.setOnClickListener(v -> {
                Idiomas.anadiendo = true;
                mostrar(1);
            });
        }
        if (n == 3 && Temas.nuevo) {
            boton.setText("");
            boton.setForeground(Temas.dibujo(
                this, R.drawable.ic_guardar, 0xFFFFFFFF, 32));
            boton.setForegroundGravity(Gravity.CENTER);
            boton.setOnClickListener(v -> {
                Temas.guardar(this);
                Temas.nuevo = false;
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(prueba.getWindowToken(), 0);
                mostrar(3);
            });
            prueba.setVisibility(View.VISIBLE);
            prueba.requestFocus();
            prueba.postDelayed(() ->
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(prueba, 0), 250);
        }
        if (n == 6) {
            prueba.setVisibility(View.VISIBLE);
            prueba.requestFocus();
            prueba.postDelayed(() ->
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(prueba, 0), 250);
        }
        if (!anadir && n != 6) raiz.addView(boton, p);
        setContentView(raiz);
        animar(raiz);
        raiz.getViewTreeObserver()
            .addOnGlobalLayoutListener(() -> {
                animar(raiz);
                revisarTeclado(raiz);
            });
        transicion(columna, n);
    }

    private void fila(int tipo, String nombre, View.OnClickListener accion) {
        TextView t = texto(nombre, 16, letra);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_VERTICAL);
        Drawable d = new Iconos(tipo, letra, dp(24));
        d.setBounds(0, 0, dp(24), dp(24));
        t.setCompoundDrawables(d, null, null, null);
        t.setCompoundDrawablePadding(dp(32));
        t.setPadding(dp(18), dp(16), dp(18), dp(16));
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
            fila(0, "Idioma", v -> mostrar(1));
            fila(1, "Escritura", v -> mostrar(2));
            fila(2, "Tema", v -> {
                Temas.reiniciar(this);
                mostrar(3);
            });
            fila(3, "Posición del teclado",
                v -> mostrar(4));
            fila(4, "Sonido y vibración",
                v -> mostrar(5));
        } else if (n == 1) {
            Idiomas.pantalla(this, lista, letra, () -> mostrar(1));
        } else if (n == 2) {
            interruptor("auto", true, "Autocorrección",
                "Corrige las palabras mientras escribes.");
            interruptor("deshacer", true, "Deshacer con el retroceso",
                "Recupera la palabra original al borrar.");
            interruptor("prediccion", false, "Inserción de predicción",
                "Al pulsar espacio inserta la palabra sugerida.");
            interruptor("mayus", true, "Mayúsculas automáticas",
                "Inicia las oraciones con mayúscula.");
            interruptor("espacio", true, "Espaciado automático",
                "Agrega un espacio después de coma y punto.");
            interruptor("punto", false, "Punto rápido",
                "Dos espacios seguidos escriben un punto.");
            interruptor("cursor", true, "Control del cursor",
                "Desliza sobre el espacio para mover el cursor.");
            escrituraConGestos();
            opcion("Borrar datos de escritura", v ->
                new AlertDialog.Builder(this)
                    .setTitle("¿Borrar las palabras aprendidas?")
                    .setPositiveButton("Borrar", (d, w) ->
{
                        for (String c : Idiomas.activos(this)) {
                            getSharedPreferences(c.startsWith("es")
                                ? "palabras" : "palabras_" + c, 0)
                                .edit().clear().apply();
                        }
                    })
                    .setNegativeButton("Cancelar", null)
                    .show());
        } else if (n == 3) {
            Temas.pantalla(this, lista, letra, () -> mostrar(3), () -> {
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.setType("*/*");
                in.putExtra(Intent.EXTRA_MIME_TYPES,
                    new String[] {"image/*", "video/*"});
                eligiendoImagen = true;
                startActivityForResult(in, 1);
            });
        } else if (n == 4) {
            opcion("Tamaño del teclado", v -> elegirTamano());
            pasar(temporal, 4);
            interruptor("numeros", false, "Fila de números",
                "Muestra los números sobre el teclado.");
            interruptor("largos", true, "Símbolos de presión larga",
                "Muestra símbolos al mantener pulsada una tecla.");
            interruptor("tildes", true, "Caracteres acentuados",
                "Desliza hacia arriba sobre una vocal.");
            interruptor("grande", false, "Texto de tecla grande",
                "Aumenta el tamaño de las letras.");
            deslizador();
        } else if (n == 6) {
            lista.addView(texto("Arrastra los bordes del marco verde para "
                + "cambiar el tamaño, o el centro para moverlo. Toca "
                + "Aceptar al terminar.", 16, gris));
        } else {
            interruptor("sonido", false, "Sonido de tecla",
                "Suena al pulsar (no en silencio).");
            barraDe("volumen", "Volumen", 50, 100, "%");
            opcion("Perfil de sonido: " + Sonido.PERFILES[
                    getSharedPreferences("diseno", 0).getInt("perfil", 0)],
                v -> new AlertDialog.Builder(this)
                    .setTitle("Perfil de sonido")
                    .setItems(Sonido.PERFILES, (d, w) -> {
                        getSharedPreferences("diseno", 0).edit()
                            .putInt("perfil", w).apply();
                        mostrar(5);
                    })
                    .show());
            interruptor("vibrar", true, "Vibración de pulsaciones",
                "Vibra al tocar una tecla.");
            interruptor("vibSistema", false, "Vibración de Android",
                "Usa la del celular. Si la apagas, eliges la duración.");
            barraDe("vibMs", "Duración de la vibración", 30, 100, " ms");
            // cada control depende de su interruptor
            String[] claves = {"sonido", "vibrar", "vibSistema"};
            int[] filas = {0, 4, 5};
            for (int i = 0; i < claves.length; i++) {
                String clave = claves[i];
                ((Switch) lista.getChildAt(filas[i]))
                    .setOnCheckedChangeListener((v, si) -> {
                        getSharedPreferences("diseno", 0).edit()
                            .putBoolean(clave, si).apply();
                        dependencias();
                    });
            }
            dependencias();
        }
    }

    private void dependencias() {
        SharedPreferences d = getSharedPreferences("diseno", 0);
        boolean sonido = d.getBoolean("sonido", false);
        boolean vibrar = d.getBoolean("vibrar", true);
        habilitar(sonido, 1, 2, 3);
        habilitar(vibrar, 5);
        habilitar(vibrar && !d.getBoolean("vibSistema", false), 6, 7);
    }

    private void habilitar(boolean si, int... filas) {
        for (int i : filas) {
            View v = lista.getChildAt(i);
            v.setEnabled(si);
            v.animate().alpha(si ? 1f : 0.35f).setDuration(200);
        }
    }

    private void barraDe(String clave, String nombre, int inicial,
            int maximo, String unidad) {
        SharedPreferences datos = getSharedPreferences("diseno", 0);
        int actual = datos.getInt(clave, inicial);
        TextView t = texto(nombre + ": " + actual + unidad, 16, letra);
        lista.addView(t);
        SeekBar control = new SeekBar(this);
        Temas.verde(control);
        control.setMax(maximo);
        control.setProgress(actual);
        control.setPadding(dp(30), dp(8), dp(30), dp(16));
        control.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                t.setText(nombre + ": " + p + unidad);
                datos.edit().putInt(clave, p).apply();
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        lista.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }

    private void escrituraConGestos() {
        SharedPreferences datos = getSharedPreferences("diseno", 0);
        String[] nombres = {"Desactivada", "Flujo", "Gestos"};
        String[] opciones = {"Desactivada",
            "Flujo\nDesliza de letra a letra para escribir palabras.",
            "Gestos\nDesliza a la izquierda para borrar una palabra, "
                + "o hacia abajo para ocultar el teclado."};
        TextView t = texto("Escritura con gestos\n"
            + nombres[datos.getInt("gesto", 0)], 16, letra);
        t.setPadding(dp(20), dp(12), dp(20), dp(12));
        t.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Escritura con gestos")
            .setSingleChoiceItems(opciones, datos.getInt("gesto", 0),
                (d, i) -> {
                    datos.edit().putInt("gesto", i).apply();
                    t.setText("Escritura con gestos\n" + nombres[i]);
                    d.dismiss();
                })
            .setNegativeButton("Cancelar", null)
            .show());
        lista.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    private void interruptor(String clave, boolean inicial,
            String nombre, String detalle) {
        SharedPreferences datos = getSharedPreferences("diseno", 0);
        Switch s = new Switch(this);
        s.setText(nombre + "\n" + detalle);
        s.setTextSize(16);
        s.setTextColor(letra);
        s.setPadding(dp(20), dp(12), dp(20), dp(12));
        s.setSwitchPadding(dp(12));
        s.setChecked(datos.getBoolean(clave, inicial));
        int[][] estados = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(estados,
            new int[] {VERDE, 0xFF999999}));
        s.setTrackTintList(new ColorStateList(estados,
            new int[] {0x8800B57A, 0x66999999}));
        s.setOnCheckedChangeListener((v, si) ->
            datos.edit().putBoolean(clave, si).apply());
        lista.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }

    private void deslizador() {
        SharedPreferences datos = getSharedPreferences("diseno", 0);
        int actual = datos.getInt("duracion", 300);
        TextView t = texto("Duración de la pulsación larga: "
            + actual + " ms", 16, letra);
        lista.addView(t);
        SeekBar barra = new SeekBar(this);
        Temas.verde(barra);
        barra.setMax(9);
        barra.setProgress((actual - 150) / 50);
        barra.setPadding(dp(30), dp(8), dp(30), dp(90));
        barra.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                int ms = 150 + p * 50;
                t.setText("Duración de la pulsación larga: " + ms + " ms");
                datos.edit().putInt("duracion", ms).apply();
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        lista.addView(barra, new LinearLayout.LayoutParams(-1, -2));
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
        // primero a un archivo aparte: si no sirve, no se pierde el actual
        File nuevo = new File(getFilesDir(), "fondo_nuevo");
        try (InputStream in = getContentResolver()
                 .openInputStream(datos.getData());
             OutputStream out = new FileOutputStream(nuevo)) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        } catch (Exception e) {
            nuevo.delete();
            Toast.makeText(this, "No se pudo cargar",
                Toast.LENGTH_SHORT).show();
            return;
        }
        if (FondoVideo.duracion(nuevo) > FondoVideo.MAXIMO) {
            nuevo.delete();
            Toast.makeText(this, "El video debe durar máximo 1 minuto",
                Toast.LENGTH_LONG).show();
            return;
        }
        if (!nuevo.renameTo(new File(getFilesDir(), "fondo"))) {
            Toast.makeText(this, "No se pudo guardar",
                Toast.LENGTH_SHORT).show();
            return;
        }
        getSharedPreferences("diseno", 0).edit()
            .putBoolean("imagen", true)
            .putLong("version", System.currentTimeMillis()).apply();
        mostrar(pagina);
        Toast.makeText(this, "Fondo guardado", Toast.LENGTH_SHORT).show();
    }
}
