package com.miteclado;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import java.io.File;

// video corto como fondo del teclado: sin sonido y repitiéndose
class FondoVideo extends TextureView
        implements TextureView.SurfaceTextureListener {

    static final long MAXIMO = 60_500; // un minuto, con margen
    private final File archivo;
    private MediaPlayer reproductor;

    FondoVideo(Context c, File archivo) {
        super(c);
        this.archivo = archivo;
        setSurfaceTextureListener(this);
    }

    // duración en milisegundos, o -1 si no es un video
    static long duracion(File f) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getPath());
            if (!"yes".equals(r.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO))) return -1;
            String d = r.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION);
            return d == null ? -1 : Long.parseLong(d);
        } catch (Exception e) {
            return -1; // es una imagen o un GIF
        } finally {
            soltar(r);
        }
    }

    // primer cuadro, para la miniatura del tema
    static Bitmap cuadro(File f) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getPath());
            return r.getFrameAtTime(0);
        } catch (Exception e) {
            return null;
        } finally {
            soltar(r);
        }
    }

    private static void soltar(MediaMetadataRetriever r) {
        try {
            r.release();
        } catch (Exception e) {
            android.util.Log.w("PressKey", "al cerrar el video", e);
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
        try {
            reproductor = new MediaPlayer();
            reproductor.setDataSource(archivo.getPath());
            reproductor.setSurface(new Surface(s));
            reproductor.setVolume(0, 0);
            reproductor.setLooping(true);
            reproductor.setOnVideoSizeChangedListener((p, a, b) -> recortar());
            reproductor.setOnPreparedListener(MediaPlayer::start);
            reproductor.prepareAsync();
        } catch (Exception e) {
            android.util.Log.w("PressKey", "no se pudo reproducir", e);
        }
    }

    // llena el teclado sin deformar, recortando lo que sobre
    private void recortar() {
        if (reproductor == null) return;
        float vw = reproductor.getVideoWidth();
        float vh = reproductor.getVideoHeight();
        float w = getWidth(), h = getHeight();
        if (vw == 0 || vh == 0 || w == 0 || h == 0) return;
        float e = Math.max(w / vw, h / vh);
        Matrix m = new Matrix();
        m.setScale(vw * e / w, vh * e / h, w / 2, h / 2);
        setTransform(m);
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {
        recortar();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        if (reproductor != null) reproductor.release();
        reproductor = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture s) { }
}
