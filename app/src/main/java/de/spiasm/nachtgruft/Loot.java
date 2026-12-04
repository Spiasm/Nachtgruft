package de.spiasm.nachtgruft;

import java.io.Serializable;

/** Etwas, das auf dem Boden liegt: Gold, Trank oder Gegenstand. */
public class Loot implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int GOLD = 0, HP = 1, MP = 2, ITEM = 3;
    public int kind, amount;
    public Item item;
    public float x, y, dropT;

    public Loot(int kind, float x, float y) {
        this.kind = kind;
        this.x = x;
        this.y = y;
    }

    public String label() {
        switch (kind) {
            case GOLD: return amount + " Gold";
            case HP: return "Heiltrank";
            case MP: return "Manatrank";
            default: return item.name;
        }
    }
}
