package com.mk.rotatelock;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Tiny synthesized UI blips (no sound files needed). Generated once into the cache folder. */
final class UiSound {

    static final int MOVE = 0, SELECT = 1, BACK = 2, TAB = 3, ON = 4, OFF = 5;

    private static SoundPool pool;
    private static final int[] ids = new int[6];
    private static boolean ready;

    private UiSound() {}

    static boolean enabled(Context c) {
        return c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).getBoolean("ui_sounds", true);
    }

    static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("rotatelock", Context.MODE_PRIVATE).edit().putBoolean("ui_sounds", on).apply();
    }

    static void init(Context c) {
        if (pool != null) return;
        pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener((p, id, status) -> ready = true);
        try {
            ids[MOVE] = load(c, "move", new float[][]{{1180, 1320}}, 0.030f, 0.16f);
            ids[SELECT] = load(c, "select", new float[][]{{784, 784}, {1175, 1175}}, 0.055f, 0.22f);
            ids[BACK] = load(c, "back", new float[][]{{1175, 1175}, {784, 784}}, 0.050f, 0.18f);
            ids[TAB] = load(c, "tab", new float[][]{{1568, 1400}}, 0.040f, 0.16f);
            ids[ON] = load(c, "on", new float[][]{{660, 660}, {990, 990}, {1320, 1320}}, 0.040f, 0.20f);
            ids[OFF] = load(c, "off", new float[][]{{990, 990}, {660, 660}}, 0.045f, 0.18f);
        } catch (Exception ignored) {
        }
    }

    static void play(Context c, int which) {
        if (pool == null || !ready || !enabled(c)) return;
        pool.play(ids[which], 1f, 1f, 1, 0, 1f);
    }

    /** Writes a little "boop" made of notes (start→end Hz each) with a soft attack and quick decay. */
    private static int load(Context c, String name, float[][] notes, float noteSec, float volume) throws Exception {
        int rate = 44100;
        int perNote = Math.round(rate * noteSec);
        int n = perNote * notes.length;
        short[] pcm = new short[n];
        double phase = 0;
        for (int k = 0; k < notes.length; k++) {
            for (int i = 0; i < perNote; i++) {
                float t = i / (float) perNote;
                double f = notes[k][0] + (notes[k][1] - notes[k][0]) * t;
                phase += 2 * Math.PI * f / rate;
                double env = Math.min(1, i / (rate * 0.003)) * Math.pow(1 - t, 2.2);
                // sine + a touch of the octave for a rounder "pop"
                double s = Math.sin(phase) * 0.8 + Math.sin(phase * 2) * 0.2;
                pcm[k * perNote + i] = (short) (s * env * volume * 32767);
            }
        }
        File f = new File(c.getCacheDir(), "ui_" + name + ".wav");
        ByteBuffer b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2)
                .putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(n * 2);
        for (short s : pcm) b.putShort(s);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(b.array());
        }
        return pool.load(f.getAbsolutePath(), 1);
    }
}
