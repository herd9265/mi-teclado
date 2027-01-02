package com.miteclado;

import android.view.ViewGroup;
import android.text.TextUtils;
import android.content.SharedPreferences;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.io.File;

public class TecladoService extends InputMethodService {

    private static final String LETRAS = "qwertyuiopasdfghjklñzxcvbnm,.";
    private static final String ATAJOS = "1234567890@#&*-+=()%_$\"':;/!?";
    private static final String[] SIGNOS = {"!", "¿", "¡", ",", ".", "?"};

    private ImageView fondo;
    private View video;

    // efecto RGB: una ola de colores que recorre las teclas
    private final Runnable rgb = new Runnable() {
        public void run() {
            handler.removeCallbacks(this);
            SharedPreferences d = getSharedPreferences("diseno", 0);
            // el interruptor "Agregar bordes" manda también sobre el RGB
            boolean borde = d.getBoolean("rgbBorde", false)
                && d.getBoolean("bordes", false);
            boolean tecla = d.getBoolean("rgbTecla", false);
            boolean letra = d.getBoolean("rgbTexto", false);
            if (teclas == null || !borde && !tecla && !letra) return;
            float giro = (System.currentTimeMillis() % 3600) / 10f;
            float[] hsv = {0, 0.9f, 1};
            for (int i = 0; i < teclas.getChildCount(); i++) {
                LinearLayout linea = (LinearLayout) teclas.getChildAt(i);
                for (int j = 0; j < linea.getChildCount(); j++) {
                    View t = linea.getChildAt(j);
                    if (!(t.getBackground() instanceof InsetDrawable)) continue;
                    GradientDrawable forma = (GradientDrawable)
                        ((InsetDrawable) t.getBackground()).getDrawable();
                    hsv[0] = (giro + j * 26 + i * 14) % 360;
                    int color = android.graphics.Color.HSVToColor(hsv);
                    if (tecla) forma.setColor((color & 0xFFFFFF) | 0xAA000000);
                    if (borde) forma.setStroke(dp(2), color);
                    if (letra) {
                        // tono opuesto al de la tecla, para que se lea
                        float[] otro = {tecla ? (hsv[0] + 180) % 360 : hsv[0],
                            0.9f, 1};
                        int c = android.graphics.Color.HSVToColor(otro);
                        TextView texto = (TextView) t;
                        texto.setTextColor(c);
                        if (texto.getForeground() != null) {
                            texto.getForeground().setTint(c);
                        }
                    }
                }
            }
            handler.postDelayed(this, 60);
        }
    };

    @Override
    public void onFinishInputView(boolean terminando) {
        super.onFinishInputView(terminando);
        handler.removeCallbacks(rgb);
        quitarVideo(); // no gasta batería con el teclado oculto
    }

    private void quitarVideo() {
        if (video != null) {
            ((ViewGroup) video.getParent()).removeView(video);
            video = null;
        }
    }
    private LinearLayout teclas;
    boolean mayus = false;
    boolean fijo = false; // mayúsculas fijas
    private long ultimoMayus = 0;
    private boolean simbolos = false;
    private boolean simbolos2 = false;
    private boolean emojis = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences.OnSharedPreferenceChangeListener alCambiar;

    private int repetidos = 0;
    private final Runnable borrar = new Runnable() {
        public void run() {
            // si se sigue presionando, borra palabra por palabra
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) return;
            CharSequence antes = ic.getTextBeforeCursor(40, 0);
            // sin texto que borrar se detiene: si se siguen enviando
            // teclas de borrar, algunas apps retroceden o se cierran
            if (antes != null && antes.length() == 0
                    && TextUtils.isEmpty(ic.getSelectedText(0))) return;
            if (++repetidos > 20 && antes != null && antes.length() > 0) {
                int i = antes.length();
                while (i > 0 && antes.charAt(i - 1) == ' ') i--;
                while (i > 0 && antes.charAt(i - 1) != ' ') i--;
                ic.deleteSurroundingText(antes.length() - i, 0);
                handler.postDelayed(this, 180);
            } else {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                handler.postDelayed(this, 50);
            }
        }
    };

    // al escribir rápido: la letra anterior entra al tocar la siguiente
    private Runnable pendiente;
    private int pulsadas = 0;
    private boolean porPintar = false;

    // no rehace las teclas mientras haya un dedo sobre alguna
    private void refrescar() {
        if (pulsadas > 0) porPintar = true;
        else pintar();
    }

    private String conCaja(String k) {
        return mayus && k.length() == 1 ? k.toUpperCase() : k;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Temas.recuperar(this);
        alCambiar = (datos, clave) -> {
            if (teclas == null) return;
            if ("opacidadImagen".equals(clave)) {
                fondo.setImageAlpha(datos.getInt(clave, 100) * 255 / 100);
                if (video != null) {
                    video.setAlpha(datos.getInt(clave, 100) / 100f);
                }
                return;
            }
            boolean soloColor = "colorBorde".equals(clave)
                || ("colorTecla".equals(clave)
                    || "colorTexto".equals(clave)) && datos.contains(clave);
            if ("opacidad".equals(clave) || soloColor) {
                repasarTeclas();
                return;
            }
            if ("version".equals(clave) || "imagen".equals(clave)) {
                cargarFondo();
            }
            pintar();
            rgb.run();
        };
        getSharedPreferences("diseno", 0)
            .registerOnSharedPreferenceChangeListener(alCambiar);
    }

    @Override
    public View onCreateInputView() {
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF202124);

        fondo = new ImageView(this);
        fondo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        raiz.addView(fondo, new FrameLayout.LayoutParams(-1, dp(260)));

        teclas = new LinearLayout(this);
        teclas.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(teclas, new FrameLayout.LayoutParams(-1, dp(260)));

        raiz.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, 0, 0, in.getSystemWindowInsetBottom());
            return in;
        });

        pintar();
        return raiz;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        mayus = false;
        fijo = false;
        cargarFondo();
        pintar();
        autoMayus();
        rgb.run();
    }

    @Override
    public void onUpdateSelection(int a, int b, int c, int d,
            int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        autoMayus();
    }

    private boolean especial() {
        EditorInfo info = getCurrentInputEditorInfo();
        if (info == null) return true;
        int tipo = info.inputType;
        if ((tipo & InputType.TYPE_MASK_CLASS)
                != InputType.TYPE_CLASS_TEXT) return true;
        int v = tipo & InputType.TYPE_MASK_VARIATION;
        return v == InputType.TYPE_TEXT_VARIATION_URI
            || v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            || v == InputType.TYPE_TEXT_VARIATION_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    boolean opcion(String clave, boolean inicial) {
        return getSharedPreferences("diseno", 0).getBoolean(clave, inicial);
    }

    private long ultimoEspacio = 0;
    private int altoFila = 0;

    private void autoMayus() {
        if (fijo || !opcion("mayus", true)) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || teclas == null || especial()) return;
        CharSequence antes = ic.getTextBeforeCursor(3, 0);
        if (antes == null) return;
        String s = antes.toString();
        boolean toca = s.isEmpty() || s.endsWith("\n")
            || s.matches("(?s).*[.!?] +");
        if (toca != mayus) {
            mayus = toca;
            refrescar();
        }
    }

    View areaTeclas() {
        return teclas;
    }

    // tamaño y posición del teclado, en dp
    void medir(int alto, int izq, int der, int abajo) {
        for (View v : new View[] {fondo, video, teclas}) {
            if (v == null) continue;
            FrameLayout.LayoutParams p =
                (FrameLayout.LayoutParams) v.getLayoutParams();
            p.height = dp(alto);
            p.leftMargin = dp(izq);
            p.rightMargin = dp(der);
            p.bottomMargin = dp(abajo);
            v.setLayoutParams(p);
        }
    }

    private void repasarTeclas() {
        for (int i = 0; i < teclas.getChildCount(); i++) {
            LinearLayout linea = (LinearLayout) teclas.getChildAt(i);
            for (int j = 0; j < linea.getChildCount(); j++) {
                TextView t = (TextView) linea.getChildAt(j);
                if (!(t.getBackground() instanceof InsetDrawable)) continue;
                GradientDrawable forma = (GradientDrawable)
                    ((InsetDrawable) t.getBackground()).getDrawable();
                Diseno.aplicar(this, t, forma);
                Temas.retocar(this, t, forma);
                // los iconos siguen el color del texto
                if (t.getForeground() != null) {
                    t.getForeground().setTint(t.getCurrentTextColor());
                }
            }
        }
        rgb.run();
    }

    private void cargarFondo() {
        quitarVideo();
        if (!opcion("imagen", true)) {
            fondo.setImageDrawable(null);
            return;
        }
        try {
            File f = new File(getFilesDir(), "fondo");
            if (FondoVideo.duracion(f) >= 0) {
                fondo.setImageDrawable(null);
                video = new FondoVideo(this, f);
                video.setAlpha(getSharedPreferences("diseno", 0)
                    .getInt("opacidadImagen", 100) / 100f);
                ViewGroup padre = (ViewGroup) fondo.getParent();
                padre.addView(video, padre.indexOfChild(fondo) + 1,
                    new FrameLayout.LayoutParams(
                        (FrameLayout.LayoutParams) fondo.getLayoutParams()));
                return;
            }
            Drawable d = ImageDecoder.decodeDrawable(
                ImageDecoder.createSource(f),
                (decoder, info, source) -> decoder.setTargetSampleSize(
                    Math.max(1, info.getSize().getWidth() / 1080)));
            fondo.setImageDrawable(d);
            if (d instanceof AnimatedImageDrawable) {
                ((AnimatedImageDrawable) d).start();
            }
        } catch (Exception e) {
            fondo.setImageDrawable(null);
        }
    }

    private String[] filas() {
        if (emojis) {
            return new String[] {
                "😀 😂 🤣 😊 😍 🥰 😘 😎",
                "😭 😢 😡 🤔 😴 🙄 😅 😉",
                "👍 👎 👏 🙏 💪 🔥 💯 🎉",
                "💔 💀 👀 🤝 🕷 🎮 ⚽ ⌫",
                "ABC espacio ↵" };
        }
        String[] f = simbolos && simbolos2
            ? Diseno.SIMBOLOS2.clone() : Diseno.filas(this, simbolos);
        if (!Idiomas.actual(this).startsWith("es")) {
            for (int i = 0; i < f.length; i++) {
                f[i] = f[i].replace(" ñ", "");
            }
        }
        f[f.length - 1] = f[f.length - 1].replaceFirst(",", "☺ ,");
        return f;
    }

    void repintar() {
        pintar();
    }

    // escribe la palabra deslizada, con su espacio y mayúscula
    void escribirDeslizada(String palabra) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (fijo) palabra = palabra.toUpperCase();
        else if (mayus) {
            palabra = Character.toUpperCase(palabra.charAt(0))
                + palabra.substring(1);
        }
        CharSequence antes = ic.getTextBeforeCursor(1, 0);
        if (antes != null && antes.length() > 0
                && !Character.isWhitespace(antes.charAt(0))
                && "¿¡(\"".indexOf(antes.charAt(0)) < 0) {
            ic.commitText(" ", 1);
        }
        ic.commitText(palabra, 1);
        if (mayus && !fijo) {
            mayus = false;
            refrescar();
        }
    }

    View filasDeTeclas() {
        return teclas;
    }

    void borrarPalabra() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (!TextUtils.isEmpty(ic.getSelectedText(0))) {
            ic.commitText("", 1);
            return;
        }
        CharSequence antes = ic.getTextBeforeCursor(40, 0);
        if (antes == null || antes.length() == 0) return;
        int i = antes.length();
        while (i > 0 && Character.isWhitespace(antes.charAt(i - 1))) i--;
        while (i > 0 && !Character.isWhitespace(antes.charAt(i - 1))) i--;
        ic.deleteSurroundingText(antes.length() - i, 0);
    }

    private void pintar() {
        // con texto muy grande el teclado nunca baja de "Grande"
        int base = Math.max(Diseno.alto(this),
            Temas.escalaTexto(this) >= 1.3f ? 300 : 0);
        int[] libre = Ajustador.medidas(this);
        int alto = dp(libre[0] > 0 ? libre[0]
            : base + (opcion("grande", false) ? 40 : 0));
        // límites: ninguna combinación deja filas aplastadas, un teclado
        // que tape la pantalla (en horizontal) ni uno demasiado angosto
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int filas = filas().length;
        alto = Math.max(filas * dp(34),
            Math.min(alto, Math.round(m.heightPixels * 0.55f)));
        altoFila = alto / filas;
        int modo = Ajustador.datos(this).getInt("modoTeclado", 0);
        if (modo == 1) {
            boolean izquierda =
                Ajustador.datos(this).getBoolean("manoIzq", false);
            libre[1] = izquierda ? 0 : 80;
            libre[2] = izquierda ? 80 : 0;
        }
        int sobra = Math.max(0, Math.round(m.widthPixels / m.density) - 260);
        if (libre[1] + libre[2] > sobra) {
            int total = libre[1] + libre[2];
            libre[1] = libre[1] * sobra / total;
            libre[2] = libre[2] * sobra / total;
        }
        medir(Math.round(alto / getResources().getDisplayMetrics().density),
            libre[1], libre[2], libre[3]);
        fondo.getLayoutParams().height = alto;
        teclas.getLayoutParams().height = alto;
        fondo.requestLayout();
        teclas.requestLayout();
        teclas.removeAllViews();
        pulsadas = 0;
        porPintar = false;
        pendiente = null;
        fondo.setImageAlpha(getSharedPreferences("diseno", 0)
            .getInt("opacidadImagen", 100) * 255 / 100);
        ((View) teclas.getParent()).setBackgroundColor(
            getSharedPreferences("diseno", 0).getInt("base", 0xFF202124));
        for (String fila : filas()) {
            LinearLayout linea = new LinearLayout(this);
            teclas.addView(linea, new LinearLayout.LayoutParams(-1, 0, 1));
            String[] claves = fila.trim().split("\\s+");
            boolean partido = modo == 2;
            boolean conEspacio = fila.contains("espacio");
            for (int i = 0; i < claves.length; i++) {
                String k = claves[i];
                if (k.isEmpty()) continue;
                if (partido && !conEspacio && i == (claves.length + 1) / 2) {
                    hueco(linea, 3);
                }
                if (partido && k.equals("espacio")) {
                    // una barra espaciadora para cada pulgar
                    linea.addView(tecla(k),
                        new LinearLayout.LayoutParams(0, -1, 2));
                    hueco(linea, 3);
                    linea.addView(tecla(k),
                        new LinearLayout.LayoutParams(0, -1, 2));
                    continue;
                }
                linea.addView(tecla(k), new LinearLayout.LayoutParams(
                    0, -1, k.equals("espacio") ? 4 : 1));
            }
        }
        rgb.run();
    }

    private void hueco(LinearLayout linea, float peso) {
        linea.addView(new TextView(this),
            new LinearLayout.LayoutParams(0, -1, peso));
    }

    private String atajo(String k) {
        if (!opcion("largos", true)) return null;
        if (simbolos || emojis || k.length() != 1) return null;
        int i = LETRAS.indexOf(k);
        return i < 0 ? null : ATAJOS.substring(i, i + 1);
    }

    // el globo usa el color del borde o de la tecla; si es negro, blanco
    private int tonoPulsado; // color RGB de la tecla que se está tocando

    // el mismo tono que lleva esa tecla en la ola de colores
    private int tonoDe(View t) {
        View linea = (View) t.getParent();
        int j = ((ViewGroup) linea).indexOfChild(t);
        int i = teclas.indexOfChild(linea);
        float giro = (System.currentTimeMillis() % 3600) / 10f;
        return android.graphics.Color.HSVToColor(
            new float[] {(giro + j * 26 + i * 14) % 360, 0.9f, 1});
    }

    // relleno de la burbuja: el color de las teclas
    private int colorGlobo() {
        SharedPreferences d = getSharedPreferences("diseno", 0);
        if (d.getBoolean("rgbTecla", false)) return tonoPulsado;
        if (d.contains("colorTecla")) {
            return d.getInt("colorTecla", 0) | 0xFF000000;
        }
        return d.getInt("color", 0) == 5 ? 0xFFFFFFFF : 0xFF2A2C33;
    }

    // borde de la burbuja: el de las teclas, o 0 si no llevan
    private int bordeGlobo() {
        SharedPreferences d = getSharedPreferences("diseno", 0);
        if (d.getBoolean("rgbBorde", false) && d.getBoolean("bordes", false)) {
            return tonoPulsado;
        }
        if (d.getBoolean("bordes", false)) {
            return d.getInt("colorBorde", 0xFFFFFFFF);
        }
        int color = d.getInt("color", 0);
        return color == 3 ? 0xFFFF1744 : color == 4 ? 0xFF00B0FF : 0;
    }

    // la letra usa el color elegido para las letras
    private int letraGlobo() {
        SharedPreferences d = getSharedPreferences("diseno", 0);
        if (d.getBoolean("rgbTexto", false)) {
            return d.getBoolean("rgbTecla", false)
                ? sobre(colorGlobo()) : tonoPulsado;
        }
        return d.getInt("colorTexto", sobre(colorGlobo()));
    }

    private int sobre(int color) {
        return android.graphics.Color.luminance(color) > 0.35f
            ? 0xFF1E222B : 0xFFFFFFFF;
    }

    private TextView burbuja(String texto) {
        TextView b = new TextView(this);
        b.setText(texto);
        b.setTextSize(28);
        b.setTypeface(Temas.fuente(this));
        b.setTextColor(letraGlobo());
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(0, dp(8), 0, 0);
        GradientDrawable forma = new GradientDrawable();
        // misma forma que las teclas: la define Diseno.aplicar
        Diseno.aplicar(this, new TextView(this), forma);
        int borde = bordeGlobo();
        forma.setStroke(borde == 0 ? 0 : dp(2), borde);
        forma.setColor(colorGlobo());
        b.setBackground(forma);
        return b;
    }

    private PopupWindow globo(View tecla, View dentro, int ancho, int x) {
        int[] pos = new int[2];
        tecla.getLocationInWindow(pos);
        PopupWindow p = new PopupWindow(dentro, ancho,
            tecla.getHeight() * 2);
        p.setClippingEnabled(false);
        p.setTouchable(false);
        p.showAtLocation(tecla, Gravity.NO_GRAVITY,
            x, pos[1] - tecla.getHeight());
        return p;
    }

    private View tecla(String k) {
        Tecla t = new Tecla(this);
        String texto = mayus && k.length() == 1 ? k.toUpperCase() : k;
        String atajo = atajo(k);

        if (atajo == null) {
            t.setText(texto);
        } else {
            SpannableString s = new SpannableString(atajo + "\n" + texto);
            s.setSpan(new RelativeSizeSpan(0.55f), 0, atajo.length(), 0);
            t.setText(s);
        }
        t.setIncludeFontPadding(false);
        t.setTypeface(Temas.fuente(this));
        t.setTextColor(0xFFFFFFFF);
        float escala = getResources().getDisplayMetrics().scaledDensity;
        float deseado = escala * (k.codePointCount(0, k.length()) > 1 ? 14
            : opcion("grande", false) ? 27 : 22);
        deseado *= Temas.escalaTexto(this);
        // la tecla lo reduce sola si no le cabe
        t.deseado = deseado;
        t.lineas = atajo == null ? 1 : 2;
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, deseado);
        // sombra para leer las letras sobre fotos y videos claros
        if (opcion("imagen", true)) t.setShadowLayer(dp(3), 0, 0, 0xE6000000);
        t.setGravity(Gravity.CENTER);

        GradientDrawable forma = new GradientDrawable();
        t.setBackground(new InsetDrawable(forma, dp(2)));
        Diseno.aplicar(this, t, forma);
        Temas.retocar(this, t, forma);

        String otra = opcion("tildes", true) && !simbolos && !emojis
            ? Idiomas.especial(this, k) : null;
        String tilde = otra == null ? null
            : mayus && !otra.equals("ß") ? otra.toUpperCase() : otra;
        boolean conGlobo = k.codePointCount(0, k.length()) == 1
            && !"⇧⌫↵☺".contains(k);
        int anim = Diseno.animacion(this);

        t.setOnTouchListener(new View.OnTouchListener() {
            private float inicioY;
            private String larga;
            private PopupWindow ventana;
            private TextView[] opciones;
            private int elegida;
            private int izquierda;
            private boolean hecho;
            private Runnable mio;

            private void soltar(View v, boolean escribirLo, boolean arriba) {
                v.animate().scaleX(1f).scaleY(1f)
                    .alpha(1f).setDuration(90);
                handler.removeCallbacks(largo);
                cerrar();
                if (!escribirLo) return;
                if (opciones != null) {
                    pulsar(SIGNOS[elegida], SIGNOS[elegida]);
                } else if (larga != null) {
                    pulsar(larga, larga);
                } else if (tilde != null && arriba) {
                    pulsar(k, mayus && !otra.equals("ß")
                        ? otra.toUpperCase() : otra);
                } else {
                    pulsar(k, conCaja(k));
                }
            }

            private final Runnable largo = new Runnable() {
                public void run() {
                    vibrar(t);
                    if (k.equals(".")) {
                        fila();
                    } else {
                        larga = atajo;
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(atajo);
                        }
                    }
                }
            };

            private void cerrar() {
                if (ventana != null) ventana.dismiss();
                ventana = null;
            }

            private void fila() {
                cerrar();
                LinearLayout caja = new LinearLayout(TecladoService.this);
                opciones = new TextView[SIGNOS.length];
                for (int i = 0; i < SIGNOS.length; i++) {
                    opciones[i] = burbuja(SIGNOS[i]);
                    caja.addView(opciones[i],
                        new LinearLayout.LayoutParams(0, -1, 1));
                }
                int[] pos = new int[2];
                t.getLocationInWindow(pos);
                int ancho = t.getWidth() * SIGNOS.length;
                izquierda = Math.max(0, Math.min(
                    pos[0] - t.getWidth() * 4,
                    teclas.getWidth() - ancho));
                marcar(4);
                ventana = globo(t, caja, ancho, izquierda);
            }

            private void marcar(int n) {
                elegida = n;
                int base = colorGlobo();
                for (int i = 0; i < opciones.length; i++) {
                    opciones[i].getBackground().setTint(
                        i == n ? sobre(base) : base);
                    opciones[i].setTextColor(
                        i == n ? base : sobre(base));
                }
            }

            public boolean onTouch(View v, MotionEvent e) {
                int accion = e.getAction();
                if (accion == MotionEvent.ACTION_DOWN) {
                    pulsadas++;
                    if (pendiente != null) {
                        Runnable antes = pendiente;
                        pendiente = null;
                        antes.run();
                    }
                    hecho = false;
                    if (conGlobo || k.equals("espacio")) {
                        mio = () -> {
                            hecho = true;
                            soltar(v, true, false);
                        };
                        pendiente = mio;
                    }
                    larga = null;
                    opciones = null;
                    inicioY = e.getY();
                    tonoPulsado = tonoDe(v);
                    vibrar(v);
                    Sonido.tocar(TecladoService.this);
                    if (conGlobo && anim != 1) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        ventana = globo(v, burbuja(conCaja(k)),
                            v.getWidth(), pos[0]);
                    }
                    if (anim != 0 || !conGlobo) {
                        v.animate().scaleX(0.82f).scaleY(0.82f)
                            .alpha(0.6f).setDuration(50);
                    }
                    if (k.equals("⌫")) {
                        repetidos = 0;
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                        handler.postDelayed(borrar, 400);
                    } else if (atajo != null) {
                        handler.postDelayed(largo, getSharedPreferences("diseno", 0)
                            .getInt("duracion", 300));
                    }
                } else if (accion == MotionEvent.ACTION_MOVE) {
                    boolean arriba = inicioY - e.getY() > dp(20);
                    if (opciones != null) {
                        int[] pos = new int[2];
                        v.getLocationInWindow(pos);
                        int n = (int) ((pos[0] + e.getX() - izquierda)
                            / v.getWidth());
                        marcar(Math.max(0,
                            Math.min(SIGNOS.length - 1, n)));
                    } else if (tilde != null && larga == null) {
                        if (arriba) handler.removeCallbacks(largo);
                        if (ventana != null) {
                            ((TextView) ventana.getContentView())
                                .setText(arriba ? tilde : texto);
                        }
                    }
                } else if (accion == MotionEvent.ACTION_UP
                        || accion == MotionEvent.ACTION_CANCEL) {
                    pulsadas = Math.max(0, pulsadas - 1);
                    if (pendiente == mio) pendiente = null;
                    boolean arriba = inicioY - e.getY() > dp(20);
                    if (k.equals("⌫")) {
                        handler.removeCallbacks(borrar);
                        soltar(v, false, false);
                    } else if (!hecho) {
                        soltar(v, accion == MotionEvent.ACTION_UP, arriba);
                    }
                    if (porPintar && pulsadas == 0) {
                        // se rehace después del toque: hacerlo aquí mismo
                        // vuelve a entrar en este método y cierra la app
                        porPintar = false;
                        handler.post(() -> refrescar());
                    }
                }
                return true;
            }
        });
        return t;
    }

    private void vibrar(View v) {
        Sonido.vibrar(v);
    }

    private void escribir(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean signo = s.equals(".") || s.equals(",");
        long ahora = System.currentTimeMillis();
        if (s.equals(" ") && opcion("punto", false) && !especial()
                && ahora - ultimoEspacio < 600) {
            CharSequence previo = ic.getTextBeforeCursor(2, 0);
            if (previo != null && previo.toString()
                    .matches("[\\p{L}\\p{N}] ")) {
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                ultimoEspacio = 0;
                return;
            }
        }
        ultimoEspacio = s.equals(" ") ? ahora : 0;
        if (!especial() && opcion("espacio", true)) {
            CharSequence dos = ic.getTextBeforeCursor(2, 0);
            boolean trasSigno = dos != null
                && dos.toString().matches("[.,] ");
            if (trasSigno && s.equals(" ")) return;
            if (signo) {
                if (trasSigno) ic.deleteSurroundingText(1, 0);
                CharSequence uno = ic.getTextBeforeCursor(1, 0);
                boolean numero = uno != null && uno.length() == 1
                    && Character.isDigit(uno.charAt(0));
                if (!numero) s += " ";
            }
        }
        ic.commitText(s, 1);
    }

    private void pulsar(String k, String texto) {
        if (k.equals("⇧")) {
            long ahora = System.currentTimeMillis();
            if (fijo) {
                fijo = false;
                mayus = false;
                ultimoMayus = 0;
            } else if (ahora - ultimoMayus < 400) {
                fijo = true;
                mayus = true;
            } else {
                mayus = !mayus;
                ultimoMayus = ahora;
            }
            pintar();
        } else if (k.equals("☺")) {
            emojis = true;
            pintar();
        } else if (k.equals("{&=") || simbolos && k.equals("123")) {
            simbolos2 = k.equals("{&=");
            pintar();
        } else if (k.equals("⇥")) {
            escribir("\t");
        } else if (k.equals("123") || k.equals("ABC")) {
            simbolos2 = false;
            simbolos = !emojis && !simbolos;
            emojis = false;
            pintar();
        } else if (k.equals("↵")) {
            sendKeyChar('\n');
        } else {
            ultimoMayus = 0;
            if (mayus && !fijo) {
                mayus = false;
                refrescar();
            }
            escribir(k.equals("espacio") ? " " : texto);
        }
    }
}
