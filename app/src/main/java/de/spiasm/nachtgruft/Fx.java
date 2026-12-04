package de.spiasm.nachtgruft;

/** Kurze Effekte: Zahlen, Funken, Blut, Staub ... (werden nicht gespeichert). */
public class Fx {
    public static final int TEXT = 0, BLOOD = 1, SPARK = 2, BONE = 3, DUST = 4, RING = 5, FIRE = 6, HEAL = 7, LEVEL = 8, GOLD = 9, PORTAL = 10, SOUL = 11;
    public int kind, color;
    public float x, y, z, vx, vy, vz, t, life, size;
    public String text;
}
