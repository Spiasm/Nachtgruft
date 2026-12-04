package de.spiasm.nachtgruft;

import java.io.Serializable;

/** Geschoss: Pfeil, Feuerball, Knochenspeer. */
public class Shot implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int ARROW = 0, FIRE = 1, BONE = 2;
    public int kind, dmg, lvl;
    public float x, y, vx, vy, life;
    public boolean dead;
}
