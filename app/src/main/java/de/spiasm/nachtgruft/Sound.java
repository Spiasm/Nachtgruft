package de.spiasm.nachtgruft;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashSet;

/** Spielt die erzeugten Töne ab, dazu ein leises Grundrauschen je nach Ort. */
public class Sound {
    private static final int VERSION = 2;
    private final SoundPool pool;
    private final int[] ids = new int[Synth.COUNT];
    private final HashSet<Integer> ready = new HashSet<>();
    private final float[] last = new float[Synth.COUNT];
    private float fx = 0.8f, amb = 0.5f, clock;
    private int ambStream, ambId = -1;
    private boolean paused;

    // Lautstärke je Ton
    private static final float[] VOL = new float[Synth.COUNT];

    static {
        java.util.Arrays.fill(VOL, 0.8f);
        VOL[Game.SND_SWING] = 0.45f;
        VOL[Game.SND_HIT] = 0.8f;
        VOL[Game.SND_BONE] = 0.6f;
        VOL[Game.SND_GOLD] = 0.5f;
        VOL[Game.SND_ITEM] = 0.6f;
        VOL[Game.SND_CLICK] = 0.4f;
        VOL[Game.SND_ARROW] = 0.5f;
        VOL[Game.SND_GROAN] = 0.55f;
        VOL[Game.SND_ERROR] = 0.5f;
        VOL[Game.SND_LEVELUP] = 0.9f;
        VOL[Game.SND_BOSS] = 1f;
        VOL[Game.SND_DEATH] = 1f;
    }

    public Sound(Context ctx) {
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        pool = new SoundPool.Builder().setMaxStreams(14).setAudioAttributes(aa).build();
        pool.setOnLoadCompleteListener((sp, sampleId, status) -> {
            if (status == 0) synchronized (ready) {
                ready.add(sampleId);
            }
        });
        final File dir = ctx.getCacheDir();
        new Thread(() -> {
            // zuerst die Umgebung, dann der Rest
            int[] orderIds = new int[Synth.COUNT - 1];
            orderIds[0] = Synth.AMB_CRYPT;
            orderIds[1] = Synth.AMB_TOWN;
            int k = 2;
            for (int i = 1; i < Synth.COUNT; i++) if (i != Synth.AMB_CRYPT && i != Synth.AMB_TOWN) orderIds[k++] = i;
            for (int i : orderIds) {
                try {
                    File f = new File(dir, "nton" + VERSION + "_" + i + ".wav");
                    if (!f.exists()) {
                        try (FileOutputStream out = new FileOutputStream(f)) {
                            out.write(Synth.wav(Synth.pcm(Synth.make(i))));
                        }
                    }
                    ids[i] = pool.load(f.getPath(), 1);
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private boolean ok(int id) {
        if (id <= 0 || id >= Synth.COUNT || ids[id] == 0) return false;
        synchronized (ready) {
            return ready.contains(ids[id]);
        }
    }

    public void setVolumes(int fxVol, int ambVol) {
        fx = fxVol / 10f;
        amb = ambVol / 10f;
        if (ambStream != 0) pool.setVolume(ambStream, amb * 0.5f, amb * 0.5f);
    }

    public void play(int id) {
        if (paused || fx <= 0 || !ok(id)) return;
        if (clock - last[id] < 0.05f) return;
        last[id] = clock;
        float v = fx * VOL[id];
        float rate = 0.92f + (float) Math.random() * 0.16f;
        if (id == Game.SND_LEVELUP || id == Game.SND_DEATH || id == Game.SND_LEGEND || id == Synth.AMB_CRYPT) rate = 1f;
        pool.play(ids[id], v, v, 1, 0, rate);
    }

    /** Pro Bild aufrufen: Töne des Spiels abspielen und Umgebung wechseln. */
    public void frame(Game g, float dt) {
        clock += dt;
        if (g.sounds != null) {
            for (int id : g.sounds) play(id);
            g.sounds.clear();
        }
        int want = g.depth == 0 ? Synth.AMB_TOWN : Synth.AMB_CRYPT;
        if (paused) want = -1;
        if (want != ambId) {
            if (want == -1 || ok(want)) {
                if (ambStream != 0) pool.stop(ambStream);
                ambStream = 0;
                ambId = want;
                if (want > 0) ambStream = pool.play(ids[want], amb * 0.5f, amb * 0.5f, 0, -1, 1f);
            }
        }
    }

    public void pause() {
        paused = true;
        if (ambStream != 0) pool.stop(ambStream);
        ambStream = 0;
        ambId = -1;
    }

    public void resume() {
        paused = false;
    }

    public void release() {
        pool.release();
    }
}
