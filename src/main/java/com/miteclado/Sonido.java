package com.miteclado;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

public class Sonido {

    static final String[] PERFILES = {"Moderno", "Burbuja",
        "Máquina de escribir", "Android"};

    private static SoundPool pool;
    private static final int[] ids = new int[3];

    private static SharedPreferences datos(Context c) {
        return c.getSharedPreferences("diseno", 0);
    }

    static void vibrar(View v) {
        Context c = v.getContext();
        SharedPreferences d = datos(c);
        if (!d.getBoolean("vibrar", true)) return;
        if (d.getBoolean("vibSistema", false)) {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            return;
        }
        Vibrator motor =
            (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        VibrationEffect pulso = VibrationEffect.createOneShot(
            Math.max(1, d.getInt("vibMs", 30)),
            VibrationEffect.DEFAULT_AMPLITUDE);
        if (Build.VERSION.SDK_INT >= 33) {
            motor.vibrate(pulso, VibrationAttributes.createForUsage(
                VibrationAttributes.USAGE_MEDIA));
        } else {
            motor.vibrate(pulso);
        }
    }

    static void tocar(Context c) {
        SharedPreferences d = datos(c);
        if (!d.getBoolean("sonido", false)) return;
        AudioManager audio =
            (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        float volumen = d.getInt("volumen", 50) / 100f;
        int perfil = d.getInt("perfil", 0);
        if (perfil == 3) {
            audio.playSoundEffect(
                AudioManager.FX_KEYPRESS_STANDARD, volumen);
            return;
        }
        preparar(c);
        pool.play(ids[perfil], volumen, volumen, 1, 0, 1f);
    }

    private static void preparar(Context c) {
        if (pool != null) return;
        pool = new SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            .build();
        for (int i = 0; i < ids.length; i++) {
            try {
                File f = new File(c.getCacheDir(), "tecla" + i + ".wav");
                crear(f, i);
                ids[i] = pool.load(f.getPath(), 1);
            } catch (Exception e) {
                ids[i] = 0;
            }
        }
    }

    private static void crear(File f, int tipo) throws Exception {
        int hz = 22050;
        int n = hz * 30 / 1000;
        ByteBuffer b = ByteBuffer.allocate(44 + n * 2)
            .order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + n * 2);
        b.put("WAVEfmt ".getBytes()).putInt(16);
        b.putShort((short) 1).putShort((short) 1);
        b.putInt(hz).putInt(hz * 2);
        b.putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(n * 2);
        Random azar = new Random(1);
        double fase = 0;
        for (int i = 0; i < n; i++) {
            double avance = (double) i / n;
            double caida = Math.exp(-5 * avance);
            double frecuencia = tipo == 0 ? 1400 : 400 + 900 * avance;
            fase += 2 * Math.PI * frecuencia / hz;
            double onda = tipo == 2
                ? azar.nextDouble() * 2 - 1 : Math.sin(fase);
            b.putShort((short) (onda * caida * 20000));
        }
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(b.array());
        }
    }
}
