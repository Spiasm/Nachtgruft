package de.spiasm.nachtgruft;

import java.io.Serializable;

/** Gegenstände in der Welt: Fässer, Urnen, Truhen, Särge, Säulen, Knochen ... */
public class Prop implements Serializable {
    private static final long serialVersionUID = 1L;
    // zerbrechlich / zu öffnen
    public static final int BARREL = 0, URN = 1, CHEST = 2, SARCOPH = 3;
    // Hindernisse
    public static final int PILLAR = 10, TOMB = 11, STATUE = 12, CANDLES = 13;
    // Deko am Boden (begehbar)
    public static final int BONES = 20, SKULL = 21, BLOOD = 22, COBWEB = 23, RUBBLE = 24;
    // Stadt
    public static final int WELL = 30, STALL = 31, CAMPFIRE = 32, TREE = 33, CART = 34, GRAVE = 35, CRATE = 36, FENCE = 37, HOUSE = 38;

    public int kind, tx, ty, variant;
    public boolean open; // zerbrochen / geöffnet
    public float shakeT;

    public Prop(int kind, int tx, int ty, int variant) {
        this.kind = kind;
        this.tx = tx;
        this.ty = ty;
        this.variant = variant;
    }

    public boolean usable() {
        return !open && kind <= SARCOPH;
    }

    public boolean blocks() {
        if (kind >= BONES && kind < WELL) return false;
        if (kind == CAMPFIRE) return true;
        if (kind <= SARCOPH) return !open || kind == CHEST || kind == SARCOPH;
        return true;
    }

    public String label() {
        switch (kind) {
            case BARREL: return "Fass";
            case URN: return "Urne";
            case CHEST: return "Truhe";
            case SARCOPH: return "Sarkophag";
            default: return "";
        }
    }
}
