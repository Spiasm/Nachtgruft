package de.spiasm.nachtgruft;

import java.util.Random;

/** Erzeugt alle Töne rechnerisch (keine Tondateien nötig). 22050 Hz, mono, 16 Bit. */
public final class Synth {
    public static final int RATE = 22050;
    public static final int AMB_CRYPT = 28, AMB_TOWN = 29, COUNT = 31;

    private Synth() {
    }

    private static float[] buf(float sec) {
        return new float[(int) (sec * RATE)];
    }

    private static void lowpass(float[] a, float k) {
        float y = 0;
        for (int i = 0; i < a.length; i++) {
            y += (a[i] - y) * k;
            a[i] = y;
        }
    }

    private static void highpass(float[] a, float k) {
        float y = 0;
        for (int i = 0; i < a.length; i++) {
            y += (a[i] - y) * k;
            a[i] = a[i] - y;
        }
    }

    private static float env(float t, float attack, float decay) {
        if (t < attack) return t / attack;
        return (float) Math.exp(-(t - attack) / decay);
    }

    private static void add(float[] out, float[] src, int at, float g) {
        for (int i = 0; i < src.length && at + i < out.length; i++) if (at + i >= 0) out[at + i] += src[i] * g;
    }

    private static float[] noise(float sec, Random r) {
        float[] a = buf(sec);
        for (int i = 0; i < a.length; i++) a[i] = r.nextFloat() * 2 - 1;
        return a;
    }

    private static float saw(double ph) {
        double x = ph - Math.floor(ph);
        return (float) (x * 2 - 1);
    }

    /** Schlag/Klack mit Resonanz. */
    private static float[] click(float freq, float decay, float len, Random r) {
        float[] a = buf(len);
        for (int i = 0; i < a.length; i++) {
            float t = i / (float) RATE;
            a[i] = (float) Math.sin(2 * Math.PI * freq * t) * env(t, 0.001f, decay) + (r.nextFloat() * 2 - 1) * env(t, 0.0005f, decay * 0.3f) * 0.6f;
        }
        return a;
    }

    private static float[] bell(float freq, float len, float decay) {
        float[] a = buf(len);
        float[] parts = {1f, 2.01f, 2.76f, 4.07f};
        float[] amps = {1f, 0.5f, 0.3f, 0.15f};
        for (int i = 0; i < a.length; i++) {
            float t = i / (float) RATE;
            float v = 0;
            for (int k = 0; k < parts.length; k++) v += (float) Math.sin(2 * Math.PI * freq * parts[k] * t) * amps[k] * env(t, 0.002f, decay / (1 + k * 0.6f));
            a[i] = v * 0.5f;
        }
        return a;
    }

    public static float[] make(int id) {
        Random r = new Random(id * 1234L);
        float[] a;
        switch (id) {
            case Game.SND_SWING: {
                a = noise(0.22f, r);
                float y1 = 0, y2 = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) a.length;
                    float k = 0.05f + 0.35f * (float) Math.sin(t * Math.PI);
                    y1 += (a[i] - y1) * k;
                    y2 += (y1 - y2) * k;
                    a[i] = (y1 - y2) * (float) Math.sin(t * Math.PI) * 2.2f;
                }
                break;
            }
            case Game.SND_HIT: {
                a = buf(0.2f);
                float[] n = noise(0.2f, r);
                lowpass(n, 0.15f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    a[i] = (float) Math.sin(2 * Math.PI * (140 - t * 300) * t) * env(t, 0.002f, 0.06f) * 0.9f + n[i] * env(t, 0.001f, 0.04f) * 1.6f;
                }
                break;
            }
            case Game.SND_BONE: {
                a = buf(0.18f);
                add(a, click(1700, 0.03f, 0.1f, r), 0, 0.6f);
                add(a, click(2300, 0.02f, 0.08f, r), (int) (0.04f * RATE), 0.4f);
                float[] n = noise(0.15f, r);
                lowpass(n, 0.2f);
                for (int i = 0; i < n.length; i++) n[i] *= env(i / (float) RATE, 0.001f, 0.03f);
                add(a, n, 0, 1f);
                break;
            }
            case Game.SND_DIE_UNDEAD: {
                a = buf(0.7f);
                for (int k = 0; k < 9; k++) {
                    float f = 2200 - k * 120 + r.nextInt(300);
                    add(a, click(f, 0.025f, 0.08f, r), (int) ((k * 0.06f + r.nextFloat() * 0.03f) * RATE), 0.5f - k * 0.03f);
                }
                break;
            }
            case Game.SND_DIE_FLESH: {
                a = buf(0.6f);
                float[] n = noise(0.6f, r);
                lowpass(n, 0.08f);
                double ph = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    float f = 180 - t * 170;
                    ph += f / RATE;
                    float s = saw(ph) * 0.5f;
                    a[i] = s * env(t, 0.02f, 0.25f) * 0.6f + n[i] * env(t, 0.005f, 0.12f) * 1.5f;
                }
                lowpass(a, 0.25f);
                break;
            }
            case Game.SND_HURT:
            case Game.SND_HURT_F: {
                a = buf(0.25f);
                double ph = 0;
                float base = id == Game.SND_HURT_F ? 300 : 150;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    ph += (base - t * base * 0.8f) / RATE;
                    a[i] = saw(ph) * env(t, 0.01f, 0.08f);
                }
                lowpass(a, id == Game.SND_HURT_F ? 0.3f : 0.18f);
                lowpass(a, 0.3f);
                for (int i = 0; i < a.length; i++) a[i] *= 2.2f;
                break;
            }
            case Game.SND_GOLD:
            case Game.SND_BUY: {
                a = buf(0.45f);
                for (int k = 0; k < 6; k++) add(a, bell(2600 + r.nextInt(1800), 0.25f, 0.06f), (int) ((k * 0.045f + r.nextFloat() * 0.02f) * RATE), 0.35f);
                if (id == Game.SND_BUY) add(a, click(900, 0.02f, 0.06f, r), 0, 0.3f);
                break;
            }
            case Game.SND_ITEM: {
                a = buf(0.2f);
                add(a, click(320, 0.05f, 0.18f, r), 0, 0.8f);
                add(a, click(700, 0.02f, 0.1f, r), (int) (0.03f * RATE), 0.3f);
                break;
            }
            case Game.SND_POTION: {
                a = buf(0.5f);
                for (int k = 0; k < 3; k++) {
                    float[] b = buf(0.12f);
                    for (int i = 0; i < b.length; i++) {
                        float t = i / (float) RATE;
                        b[i] = (float) Math.sin(2 * Math.PI * (300 + t * 2500 + k * 80) * t) * env(t, 0.005f, 0.04f);
                    }
                    add(a, b, (int) (k * 0.13f * RATE), 0.6f);
                }
                break;
            }
            case Game.SND_LEVELUP: {
                a = buf(1.8f);
                float[] notes = {261.6f, 329.6f, 392f, 523.3f, 659.3f};
                for (int k = 0; k < notes.length; k++) add(a, bell(notes[k], 1.4f, 0.6f), (int) (k * 0.1f * RATE), 0.35f);
                float[] n = noise(1.8f, r);
                highpass(n, 0.3f);
                for (int i = 0; i < n.length; i++) n[i] *= env(i / (float) RATE, 0.4f, 0.4f) * 0.08f;
                add(a, n, 0, 1);
                break;
            }
            case Game.SND_WHIRL: {
                a = noise(0.6f, r);
                float y1 = 0, y2 = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) a.length;
                    float k = 0.08f + 0.25f * (0.5f + 0.5f * (float) Math.sin(t * 6.28f * 4));
                    y1 += (a[i] - y1) * k;
                    y2 += (y1 - y2) * k;
                    a[i] = (y1 - y2) * (float) Math.sin(t * Math.PI) * 2.5f;
                }
                break;
            }
            case Game.SND_SHOUT: {
                a = buf(0.8f);
                double ph = 0;
                float[] n = noise(0.8f, r);
                lowpass(n, 0.1f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    ph += (95 + Math.sin(t * 30) * 6 - t * 20) / RATE;
                    a[i] = (saw(ph) * 0.8f + n[i] * 0.6f) * env(t, 0.03f, 0.35f);
                }
                lowpass(a, 0.2f);
                for (int i = 0; i < a.length; i++) a[i] *= 2f;
                break;
            }
            case Game.SND_ARROW: {
                a = noise(0.16f, r);
                highpass(a, 0.2f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) a.length;
                    a[i] *= (float) Math.sin(t * Math.PI) * 0.6f;
                }
                add(a, click(900, 0.01f, 0.04f, r), 0, 0.3f);
                break;
            }
            case Game.SND_FIREBALL: {
                a = noise(0.5f, r);
                float y = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) a.length;
                    y += (a[i] - y) * (0.03f + t * 0.15f);
                    a[i] = y * env(t * 0.5f, 0.05f, 0.2f) * 3f;
                }
                break;
            }
            case Game.SND_BREAK: {
                a = buf(0.4f);
                for (int k = 0; k < 5; k++) {
                    float[] n = noise(0.1f, r);
                    lowpass(n, 0.3f + r.nextFloat() * 0.3f);
                    for (int i = 0; i < n.length; i++) n[i] *= env(i / (float) RATE, 0.001f, 0.02f);
                    add(a, n, (int) ((k * 0.04f + r.nextFloat() * 0.03f) * RATE), 1.2f - k * 0.15f);
                }
                add(a, click(160, 0.06f, 0.2f, r), 0, 0.5f);
                break;
            }
            case Game.SND_CHEST: {
                a = buf(0.7f);
                double ph = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    float f = 220 + (float) Math.sin(t * 40) * 40 + t * 80;
                    ph += f / RATE;
                    a[i] = saw(ph) * env(t, 0.05f, 0.25f) * 0.4f * (0.6f + 0.4f * (float) Math.sin(t * 90));
                }
                lowpass(a, 0.3f);
                add(a, click(250, 0.05f, 0.2f, r), (int) (0.45f * RATE), 0.6f);
                break;
            }
            case Game.SND_STAIRS: {
                a = buf(1.0f);
                for (int k = 0; k < 5; k++) add(a, click(110 - k * 6, 0.05f, 0.2f, r), (int) (k * 0.18f * RATE), 0.7f);
                break;
            }
            case Game.SND_PORTAL: {
                a = buf(1.1f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    float v = 0;
                    for (int k = 0; k < 4; k++) v += (float) Math.sin(2 * Math.PI * (300 + k * 151 + t * 400) * t + Math.sin(t * 20 + k)) * 0.25f;
                    a[i] = v * env(t, 0.2f, 0.35f) * 0.6f;
                }
                break;
            }
            case Game.SND_CLICK: {
                a = click(1200, 0.01f, 0.05f, r);
                for (int i = 0; i < a.length; i++) a[i] *= 0.5f;
                break;
            }
            case Game.SND_BOSS: {
                a = buf(1.6f);
                double ph = 0, ph2 = 0;
                float[] n = noise(1.6f, r);
                lowpass(n, 0.06f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    ph += (58 + Math.sin(t * 22) * 5) / RATE;
                    ph2 += (87 + Math.sin(t * 17) * 4) / RATE;
                    a[i] = (saw(ph) * 0.6f + saw(ph2) * 0.4f + n[i] * 1.2f) * env(t, 0.15f, 0.6f);
                }
                lowpass(a, 0.15f);
                for (int i = 0; i < a.length; i++) a[i] *= 2.2f;
                break;
            }
            case Game.SND_BLOCK: {
                a = buf(0.5f);
                float[] fr = {520, 1240, 1890, 2770, 3510};
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    float v = 0;
                    for (int k = 0; k < fr.length; k++) v += (float) Math.sin(2 * Math.PI * fr[k] * t) * env(t, 0.001f, 0.12f / (1 + k * 0.4f)) / (k + 1);
                    a[i] = v * 0.6f;
                }
                break;
            }
            case Game.SND_GROAN: {
                a = buf(1.0f);
                double ph = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    ph += (105 + Math.sin(t * 5) * 15 - t * 20) / RATE;
                    a[i] = saw(ph) * env(t, 0.15f, 0.4f);
                }
                lowpass(a, 0.07f);
                lowpass(a, 0.15f);
                for (int i = 0; i < a.length; i++) a[i] *= 3.5f;
                break;
            }
            case Game.SND_EXPLODE: {
                a = noise(0.6f, r);
                lowpass(a, 0.06f);
                for (int i = 0; i < a.length; i++) a[i] *= env(i / (float) RATE, 0.005f, 0.18f) * 4f;
                break;
            }
            case Game.SND_DEATH: {
                a = buf(2.4f);
                add(a, bell(98, 2.4f, 1.2f), 0, 0.6f);
                add(a, bell(73.4f, 2.0f, 1.0f), (int) (0.4f * RATE), 0.6f);
                add(a, bell(55, 1.6f, 0.9f), (int) (0.8f * RATE), 0.7f);
                break;
            }
            case Game.SND_ERROR: {
                a = buf(0.2f);
                double ph = 0;
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    ph += 120.0 / RATE;
                    a[i] = saw(ph) * env(t, 0.005f, 0.08f) * 0.35f;
                }
                lowpass(a, 0.3f);
                break;
            }
            case Game.SND_LEGEND: {
                a = buf(1.6f);
                float[] notes = {523.3f, 784f, 1046.5f, 1568f};
                for (int k = 0; k < notes.length; k++) add(a, bell(notes[k], 1.2f, 0.5f), (int) (k * 0.08f * RATE), 0.3f);
                break;
            }
            case AMB_CRYPT: {
                // 8 s Brummen und Wind, nahtlos wiederholbar
                float len = 8f;
                a = buf(len);
                float[] n = noise(len, r);
                lowpass(n, 0.02f);
                lowpass(n, 0.05f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    float lfo = 0.6f + 0.4f * (float) Math.sin(2 * Math.PI * t / len * 2);
                    a[i] = n[i] * 6f * lfo + (float) Math.sin(2 * Math.PI * 55 * t) * 0.08f + (float) Math.sin(2 * Math.PI * 82.5 * t) * 0.04f * (float) Math.sin(2 * Math.PI * t / len);
                }
                // Tropfen
                for (int k = 0; k < 3; k++) add(a, bell(1400 + r.nextInt(900), 0.3f, 0.05f), (int) ((1 + k * 2.6f) * RATE), 0.12f);
                a = crossfade(a);
                break;
            }
            case AMB_TOWN: {
                float len = 8f;
                a = buf(len);
                float[] n = noise(len, r);
                lowpass(n, 0.03f);
                for (int i = 0; i < a.length; i++) {
                    float t = i / (float) RATE;
                    a[i] = n[i] * 3f * (0.6f + 0.4f * (float) Math.sin(2 * Math.PI * t / len * 3));
                }
                // Grillen
                for (int k = 0; k < 10; k++) {
                    int at = (int) ((0.3f + k * 0.75f + r.nextFloat() * 0.2f) * RATE);
                    float[] c = buf(0.25f);
                    for (int i = 0; i < c.length; i++) {
                        float t = i / (float) RATE;
                        c[i] = (float) Math.sin(2 * Math.PI * 4300 * t) * (0.5f + 0.5f * (float) Math.sin(2 * Math.PI * 30 * t)) * env(t, 0.02f, 0.08f);
                    }
                    add(a, c, at, 0.04f);
                }
                a = crossfade(a);
                break;
            }
            default:
                a = buf(0.05f);
        }
        return a;
    }

    /** Nahtlos wiederholbar: Ende wird in den Anfang geblendet, Ende abgeschnitten. */
    private static float[] crossfade(float[] a) {
        int n = RATE / 2;
        float[] b = new float[a.length - n];
        System.arraycopy(a, 0, b, 0, b.length);
        for (int i = 0; i < n; i++) {
            float f = i / (float) n;
            b[i] = a[i] * f + a[b.length + i] * (1 - f);
        }
        return b;
    }

    public static short[] pcm(float[] a) {
        float peak = 0;
        for (float v : a) peak = Math.max(peak, Math.abs(v));
        float g = peak > 0.95f ? 0.95f / peak : 1f;
        short[] s = new short[a.length];
        for (int i = 0; i < a.length; i++) s[i] = (short) Math.max(-32767, Math.min(32767, a[i] * g * 32767));
        return s;
    }

    public static byte[] wav(short[] pcm) {
        int dataLen = pcm.length * 2;
        byte[] b = new byte[44 + dataLen];
        java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        bb.put(new byte[]{'R', 'I', 'F', 'F'}).putInt(36 + dataLen).put(new byte[]{'W', 'A', 'V', 'E'});
        bb.put(new byte[]{'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2)
                .putShort((short) 2).putShort((short) 16);
        bb.put(new byte[]{'d', 'a', 't', 'a'}).putInt(dataLen);
        for (short s : pcm) bb.putShort(s);
        return b;
    }
}
